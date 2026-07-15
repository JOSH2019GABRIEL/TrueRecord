package com.recordiq.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.entity.*;
import com.recordiq.domain.enums.MatchingJobStatus;
import com.recordiq.domain.enums.RecordStatus;
import com.recordiq.repository.DuplicateCandidateRepository;
import com.recordiq.repository.ImportedRecordRepository;
import com.recordiq.repository.MatchingJobRepository;
import com.recordiq.service.matching.CompositeMatchScorer;
import com.recordiq.service.matching.FieldMatchRule;
import com.recordiq.tenant.TenantContext;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runs the actual pairwise matching pass off the request thread, same pattern
 * as ImportJobRunner: a separate bean so @Transactional isn't bypassed by
 * self-invocation, dispatched only after the triggering transaction commits
 * (see MatchingService.scheduleAfterCommit) so this doesn't race the
 * MatchingJob row's own INSERT under READ COMMITTED.
 * <p>
 * SCALABILITY NOTE: this compares every valid record against every other valid
 * record (O(n^2)). Fine for the volumes Phase 1/2 currently handle; needs a
 * blocking strategy (e.g. group by a cheap key like Soundex(last_name) or
 * facility before running expensive fuzzy comparisons, or push to
 * Elasticsearch per Spec 9.1) before this is safe at large-dataset scale.
 */
@Service
public class MatchingJobRunner {

    private static final Logger log = LoggerFactory.getLogger(MatchingJobRunner.class);

    private final MatchingJobRepository matchingJobRepository;
    private final ImportedRecordRepository importedRecordRepository;
    private final DuplicateCandidateRepository duplicateCandidateRepository;
    private final CompositeMatchScorer scorer;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MatchingJobRunner(MatchingJobRepository matchingJobRepository,
                             ImportedRecordRepository importedRecordRepository,
                             DuplicateCandidateRepository duplicateCandidateRepository,
                             CompositeMatchScorer scorer,
                             EntityManager entityManager) {
        this.matchingJobRepository = matchingJobRepository;
        this.importedRecordRepository = importedRecordRepository;
        this.duplicateCandidateRepository = duplicateCandidateRepository;
        this.scorer = scorer;
        this.entityManager = entityManager;
    }

    @Async("matchingTaskExecutor")
    public void runAsync(UUID matchingJobId, UUID organizationId) {
        TenantContext.setOrganizationId(organizationId);
        try {
            doRun(matchingJobId, organizationId);
        } catch (Exception e) {
            log.error("Matching job {} failed", matchingJobId, e);
            markFailed(matchingJobId, e.getMessage());
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional
    protected void doRun(UUID matchingJobId, UUID organizationId) throws Exception {
        Session session = entityManager.unwrap(Session.class);
        session.enableFilter("tenantFilter").setParameter("organizationId", organizationId);

        MatchingJob job = matchingJobRepository.findById(matchingJobId)
                .orElseThrow(() -> new IllegalStateException("Matching job vanished mid-processing: " + matchingJobId));

        job.setStatus(MatchingJobStatus.RUNNING);
        job.setStartedAt(Instant.now());
        matchingJobRepository.save(job);

        List<FieldMatchRule> fieldRules = objectMapper.readValue(
                job.getMatchingRule().getFieldRulesJson(), new TypeReference<List<FieldMatchRule>>() {});
        double threshold = job.getMatchingRule().getConfidenceThreshold();

        List<ImportedRecord> records = importedRecordRepository
                .findAllByOrganizationIdAndDatasetIdAndValidTrueAndRecordStatus(
                        organizationId, job.getDataset().getId(), RecordStatus.ACTIVE);

        List<Map<String, String>> parsedValues = new ArrayList<>(records.size());
        for (ImportedRecord record : records) {
            parsedValues.add(objectMapper.readValue(record.getRawValuesJson(), new TypeReference<Map<String, String>>() {}));
        }

        long comparisons = 0;
        long candidatesFound = 0;
        List<DuplicateCandidate> pendingSave = new ArrayList<>();

        for (int i = 0; i < records.size(); i++) {
            for (int j = i + 1; j < records.size(); j++) {
                comparisons++;
                CompositeMatchScorer.CompositeScoreResult result =
                        scorer.score(fieldRules, parsedValues.get(i), parsedValues.get(j));

                if (result.compositeScore() >= threshold) {
                    DuplicateCandidate candidate = new DuplicateCandidate();
                    candidate.setOrganizationId(organizationId);
                    candidate.setMatchingJob(job);
                    candidate.setRecordAId(records.get(i).getId());
                    candidate.setRecordBId(records.get(j).getId());
                    candidate.setCompositeScore(result.compositeScore());
                    candidate.setMatchDetailsJson(objectMapper.writeValueAsString(result.fieldDetails()));
                    pendingSave.add(candidate);
                    candidatesFound++;

                    if (pendingSave.size() >= 500) {
                        duplicateCandidateRepository.saveAll(pendingSave);
                        entityManager.flush();
                        pendingSave.clear();
                    }
                }
            }
        }
        if (!pendingSave.isEmpty()) {
            duplicateCandidateRepository.saveAll(pendingSave);
        }

        job.setRecordsCompared(comparisons);
        job.setCandidatesFound(candidatesFound);
        job.setStatus(MatchingJobStatus.COMPLETED);
        job.setCompletedAt(Instant.now());
        matchingJobRepository.save(job);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void markFailed(UUID matchingJobId, String errorMessage) {
        matchingJobRepository.findById(matchingJobId).ifPresent(job -> {
            job.setStatus(MatchingJobStatus.FAILED);
            job.setErrorMessage(errorMessage != null ? errorMessage : "Unknown error during matching");
            job.setCompletedAt(Instant.now());
            matchingJobRepository.save(job);
        });
    }
}