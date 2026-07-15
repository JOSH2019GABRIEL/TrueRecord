package com.recordiq.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.entity.*;
import com.recordiq.domain.enums.CandidateReviewStatus;
import com.recordiq.domain.enums.RecordStatus;
import com.recordiq.dto.DuplicateCandidateResponse;
import com.recordiq.dto.RecordSummary;
import com.recordiq.exception.MatchingException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.DuplicateCandidateRepository;
import com.recordiq.repository.ImportedRecordRepository;
import com.recordiq.repository.MatchingJobRepository;
import com.recordiq.repository.RecordLinkRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReviewQueueService {

    private final DuplicateCandidateRepository duplicateCandidateRepository;
    private final ImportedRecordRepository importedRecordRepository;
    private final MatchingJobRepository matchingJobRepository;

    private final RecordLinkRepository recordLinkRepository;
    private final LicenseService licenseService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ReviewQueueService(DuplicateCandidateRepository duplicateCandidateRepository,
                              ImportedRecordRepository importedRecordRepository,
                              MatchingJobRepository matchingJobRepository,
                              RecordLinkRepository recordLinkRepository, LicenseService licenseService,
                              AuditService auditService) {
        this.duplicateCandidateRepository = duplicateCandidateRepository;
        this.importedRecordRepository = importedRecordRepository;
        this.matchingJobRepository = matchingJobRepository;
        this.recordLinkRepository = recordLinkRepository;
        this.licenseService = licenseService;
        this.auditService = auditService;
    }

    public List<DuplicateCandidateResponse> listCandidates(UUID organizationId, UUID matchingJobId) {
        matchingJobRepository.findByIdAndOrganizationId(matchingJobId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Matching job not found"));

        List<DuplicateCandidate> candidates = duplicateCandidateRepository
                .findAllByOrganizationIdAndMatchingJobIdOrderByCompositeScoreDesc(organizationId, matchingJobId);

        List<UUID> recordIds = candidates.stream()
                .flatMap(c -> java.util.stream.Stream.of(c.getRecordAId(), c.getRecordBId()))
                .distinct().toList();
        Map<UUID, ImportedRecord> recordsById = importedRecordRepository
                .findAllByIdInAndOrganizationId(recordIds, organizationId).stream()
                .collect(Collectors.toMap(ImportedRecord::getId, r -> r));

        return candidates.stream().map(c -> toResponse(c, recordsById)).toList();
    }

    @Transactional
    public DuplicateCandidateResponse merge(UUID organizationId, UUID candidateId, UUID survivingRecordId, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        UUID duplicateId = otherRecordId(candidate, survivingRecordId);

        ImportedRecord duplicate = requireRecord(organizationId, duplicateId);
        duplicate.setRecordStatus(RecordStatus.MERGED);
        duplicate.setMergedIntoRecordId(survivingRecordId);
        importedRecordRepository.save(duplicate);

        candidate.setStatus(CandidateReviewStatus.MERGED);
        candidate = duplicateCandidateRepository.save(candidate);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_MERGED",
                "DuplicateCandidate", candidateId.toString(),
                "{\"survivingRecordId\":\"" + survivingRecordId + "\",\"mergedRecordId\":\"" + duplicateId + "\"}");

        return toResponse(candidate, loadRecords(organizationId, candidate));
    }

    @Transactional
    public DuplicateCandidateResponse archive(UUID organizationId, UUID candidateId, UUID targetRecordId, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        requireBelongsToCandidate(candidate, targetRecordId);

        ImportedRecord target = requireRecord(organizationId, targetRecordId);
        target.setRecordStatus(RecordStatus.ARCHIVED);
        importedRecordRepository.save(target);

        candidate.setStatus(CandidateReviewStatus.ARCHIVED);
        candidate = duplicateCandidateRepository.save(candidate);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_ARCHIVED",
                "DuplicateCandidate", candidateId.toString(), "{\"archivedRecordId\":\"" + targetRecordId + "\"}");

        return toResponse(candidate, loadRecords(organizationId, candidate));
    }

    @Transactional
    public void delete(UUID organizationId, UUID candidateId, UUID targetRecordId, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        requireBelongsToCandidate(candidate, targetRecordId);

        ImportedRecord target = requireRecord(organizationId, targetRecordId);
        importedRecordRepository.delete(target);

        candidate.setStatus(CandidateReviewStatus.DELETED);
        duplicateCandidateRepository.save(candidate);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_RECORD_DELETED",
                "DuplicateCandidate", candidateId.toString(), "{\"deletedRecordId\":\"" + targetRecordId + "\"}");
    }

    @Transactional
    public DuplicateCandidateResponse keepSeparate(UUID organizationId, UUID candidateId, UserPrincipal actor) {
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        candidate.setStatus(CandidateReviewStatus.KEPT_SEPARATE);
        candidate = duplicateCandidateRepository.save(candidate);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_KEPT_SEPARATE",
                "DuplicateCandidate", candidateId.toString(), "{}");

        return toResponse(candidate, loadRecords(organizationId, candidate));
    }

    // --- internals -----------------------------------------------------------

    private DuplicateCandidate requireCandidate(UUID organizationId, UUID candidateId) {
        return duplicateCandidateRepository.findByIdAndOrganizationId(candidateId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate candidate not found"));
    }

    private ImportedRecord requireRecord(UUID organizationId, UUID recordId) {
        return importedRecordRepository.findByIdAndOrganizationId(recordId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Record not found"));
    }

    /** Ensures targetRecordId is actually one of the two records this candidate pairs - not an arbitrary ID. */
    private void requireBelongsToCandidate(DuplicateCandidate candidate, UUID targetRecordId) {
        if (!candidate.getRecordAId().equals(targetRecordId) && !candidate.getRecordBId().equals(targetRecordId)) {
            throw new MatchingException("That record is not part of this duplicate candidate");
        }
    }

    private UUID otherRecordId(DuplicateCandidate candidate, UUID survivingRecordId) {
        requireBelongsToCandidate(candidate, survivingRecordId);
        return candidate.getRecordAId().equals(survivingRecordId) ? candidate.getRecordBId() : candidate.getRecordAId();
    }

    private Map<UUID, ImportedRecord> loadRecords(UUID organizationId, DuplicateCandidate candidate) {
        return importedRecordRepository
                .findAllByIdInAndOrganizationId(List.of(candidate.getRecordAId(), candidate.getRecordBId()), organizationId)
                .stream().collect(Collectors.toMap(ImportedRecord::getId, r -> r));
    }

    private DuplicateCandidateResponse toResponse(DuplicateCandidate candidate, Map<UUID, ImportedRecord> recordsById) {
        List<Map<String, Object>> matchDetails;
        try {
            matchDetails = objectMapper.readValue(candidate.getMatchDetailsJson(), new TypeReference<>() {});
        } catch (Exception e) {
            matchDetails = List.of();
        }
        return new DuplicateCandidateResponse(
                candidate.getId(),
                toSummary(recordsById.get(candidate.getRecordAId())),
                toSummary(recordsById.get(candidate.getRecordBId())),
                candidate.getCompositeScore(),
                matchDetails,
                candidate.getStatus().name()
        );
    }

    private RecordSummary toSummary(ImportedRecord record) {
        if (record == null) return null; // record may have been hard-deleted by a prior action
        Map<String, String> values;
        try {
            values = objectMapper.readValue(record.getRawValuesJson(), new TypeReference<>() {});
        } catch (Exception e) {
            values = Map.of();
        }
        return new RecordSummary(record.getId(), record.getSourceRowNumber(), values, record.getRecordStatus().name());
    }

    @Transactional
    public DuplicateCandidateResponse link(UUID organizationId, UUID candidateId, String note, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);

        RecordLink link = new RecordLink();
        link.setOrganizationId(organizationId);
        link.setDuplicateCandidateId(candidateId);
        link.setRecordAId(candidate.getRecordAId());
        link.setRecordBId(candidate.getRecordBId());
        link.setNote(note);
        link.setLinkedByUserId(actor.getUserId());
        recordLinkRepository.save(link);

        candidate.setStatus(CandidateReviewStatus.LINKED);
        candidate = duplicateCandidateRepository.save(candidate);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_LINKED",
                "DuplicateCandidate", candidateId.toString(), "{\"note\":\"" + (note != null ? note : "") + "\"}");

        return toResponse(candidate, loadRecords(organizationId, candidate));
    }

    @Transactional
    public DuplicateCandidateResponse saveForLater(UUID organizationId, UUID candidateId, UserPrincipal actor) {
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        candidate.setStatus(CandidateReviewStatus.SAVED_FOR_LATER);
        candidate = duplicateCandidateRepository.save(candidate);
        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_SAVED_FOR_LATER",
                "DuplicateCandidate", candidateId.toString(), "{}");
        return toResponse(candidate, loadRecords(organizationId, candidate));
    }

    /** Brings a saved-for-later candidate back into the active queue. */
    @Transactional
    public DuplicateCandidateResponse reopen(UUID organizationId, UUID candidateId, UserPrincipal actor) {
        DuplicateCandidate candidate = requireCandidate(organizationId, candidateId);
        candidate.setStatus(CandidateReviewStatus.PENDING_REVIEW);
        candidate = duplicateCandidateRepository.save(candidate);
        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "CANDIDATE_REOPENED",
                "DuplicateCandidate", candidateId.toString(), "{}");
        return toResponse(candidate, loadRecords(organizationId, candidate));
    }
}