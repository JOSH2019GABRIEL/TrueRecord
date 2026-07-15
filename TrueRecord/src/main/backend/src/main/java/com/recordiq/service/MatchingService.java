package com.recordiq.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.entity.*;
import com.recordiq.domain.enums.MatchingJobStatus;
import com.recordiq.dto.CreateMatchingRuleRequest;
import com.recordiq.dto.MatchingJobResponse;
import com.recordiq.dto.MatchingRuleResponse;
import com.recordiq.exception.MatchingException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.DatasetRepository;
import com.recordiq.repository.MatchingJobRepository;
import com.recordiq.repository.MatchingRuleRepository;
import com.recordiq.security.UserPrincipal;
import com.recordiq.service.matching.FieldMatchRule;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class MatchingService {

    private final MatchingRuleRepository matchingRuleRepository;
    private final MatchingJobRepository matchingJobRepository;
    private final DatasetRepository datasetRepository;
    private final MatchingJobRunner matchingJobRunner;
    private final LicenseService licenseService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public MatchingService(MatchingRuleRepository matchingRuleRepository,
                           MatchingJobRepository matchingJobRepository,
                           DatasetRepository datasetRepository,
                           MatchingJobRunner matchingJobRunner,
                           LicenseService licenseService,
                           AuditService auditService) {
        this.matchingRuleRepository = matchingRuleRepository;
        this.matchingJobRepository = matchingJobRepository;
        this.datasetRepository = datasetRepository;
        this.matchingJobRunner = matchingJobRunner;
        this.licenseService = licenseService;
        this.auditService = auditService;
    }

    @Transactional
    public MatchingRuleResponse createRule(UUID organizationId, UUID datasetId, CreateMatchingRuleRequest request,
                                           UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);

        Dataset dataset = datasetRepository.findById(datasetId)
                .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));

        if (request.fieldRules() == null || request.fieldRules().isEmpty()) {
            throw new MatchingException("At least one field rule is required");
        }

        MatchingRule rule = new MatchingRule();
        rule.setOrganizationId(organizationId);
        rule.setDataset(dataset);
        rule.setName(request.name());
        rule.setFieldRulesJson(toJson(request.fieldRules()));
        rule.setConfidenceThreshold(request.confidenceThreshold() != null ? request.confidenceThreshold() : 0.75);
        rule.setCreatedByUserId(actor.getUserId());
        rule = matchingRuleRepository.save(rule);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "MATCHING_RULE_CREATED",
                "MatchingRule", rule.getId().toString(), "{\"name\":\"" + rule.getName() + "\"}");

        return toRuleResponse(rule);
    }

    @Transactional
    public MatchingJobResponse startMatchingJob(UUID organizationId, UUID ruleId, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);

        MatchingRule rule = matchingRuleRepository.findByIdAndOrganizationId(ruleId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Matching rule not found"));

        MatchingJob job = new MatchingJob();
        job.setOrganizationId(organizationId);
        job.setDataset(rule.getDataset());
        job.setMatchingRule(rule);
        job.setStatus(MatchingJobStatus.PENDING);
        job.setTriggeredByUserId(actor.getUserId());
        job = matchingJobRepository.save(job);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "MATCHING_JOB_STARTED",
                "MatchingJob", job.getId().toString(), "{\"ruleId\":\"" + rule.getId() + "\"}");

        UUID jobId = job.getId();
        scheduleAfterCommit(() -> matchingJobRunner.runAsync(jobId, organizationId));

        return toJobResponse(job);
    }

    public MatchingJobResponse getJobStatus(UUID organizationId, UUID jobId) {
        MatchingJob job = matchingJobRepository.findByIdAndOrganizationId(jobId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Matching job not found"));
        return toJobResponse(job);
    }

    public List<MatchingRuleResponse> listRules(UUID organizationId, UUID datasetId) {
        return matchingRuleRepository.findAllByOrganizationIdAndDatasetIdOrderByCreatedAtDesc(organizationId, datasetId)
                .stream().map(this::toRuleResponse).toList();
    }

    private void scheduleAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    private String toJson(List<FieldMatchRule> rules) {
        try {
            return objectMapper.writeValueAsString(rules);
        } catch (Exception e) {
            throw new MatchingException("Invalid field rules payload: " + e.getMessage(), e);
        }
    }

    private MatchingRuleResponse toRuleResponse(MatchingRule rule) {
        return new MatchingRuleResponse(rule.getId(), rule.getName(), rule.getDataset().getId(),
                rule.getFieldRulesJson(), rule.getConfidenceThreshold(), rule.getCreatedAt());
    }

    private MatchingJobResponse toJobResponse(MatchingJob job) {
        return new MatchingJobResponse(job.getId(), job.getDataset().getId(), job.getMatchingRule().getId(),
                job.getStatus().name(), job.getRecordsCompared(), job.getCandidatesFound(),
                job.getStartedAt(), job.getCompletedAt(), job.getErrorMessage());
    }
}