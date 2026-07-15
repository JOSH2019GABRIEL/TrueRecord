package com.recordiq.controller;

import com.recordiq.domain.entity.*;
import com.recordiq.domain.enums.CandidateReviewStatus;
import com.recordiq.domain.enums.RecordStatus;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.DatasetRepository;
import com.recordiq.repository.DuplicateCandidateRepository;
import com.recordiq.repository.ImportedRecordRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/datasets")
public class DatasetController {

    private static final List<CandidateReviewStatus> UNRESOLVED =
            List.of(CandidateReviewStatus.PENDING_REVIEW, CandidateReviewStatus.SAVED_FOR_LATER);

    private final DatasetRepository datasetRepository;
    private final ImportedRecordRepository importedRecordRepository;
    private final DuplicateCandidateRepository duplicateCandidateRepository;

    public DatasetController(DatasetRepository datasetRepository, ImportedRecordRepository importedRecordRepository,
                             DuplicateCandidateRepository duplicateCandidateRepository) {
        this.datasetRepository = datasetRepository;
        this.importedRecordRepository = importedRecordRepository;
        this.duplicateCandidateRepository = duplicateCandidateRepository;
    }

    public record DatasetResponse(UUID id, String name, long recordCount, long activeRecordCount, String schemaJson) {}

    public record RecordResponse(
            UUID id, long sourceRowNumber, boolean valid, String rawValuesJson,
            String recordStatus,          // ACTIVE | ARCHIVED | MERGED
            UUID mergedIntoRecordId,      // set only when recordStatus == MERGED
            String deduplicatedId,        // set once a unique ID has been assigned
            String reviewDecision         // null | KEPT_SEPARATE | LINKED | FALSE_POSITIVE - a decision was
            // made about this record but neither record was changed
    ) {}

    @GetMapping
    public List<DatasetResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return datasetRepository.findAllByOrganizationId(principal.getOrganizationId()).stream()
                .map(d -> toDatasetResponse(principal.getOrganizationId(), d))
                .toList();
    }

    @GetMapping("/{datasetId}")
    public DatasetResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID datasetId) {
        return toDatasetResponse(principal.getOrganizationId(), requireDatasetInOrg(principal.getOrganizationId(), datasetId));
    }

    /**
     * Defaults to ACTIVE only - this is "the current real data", matching what
     * merge/archive/delete actually did. Pass status=ALL to see everything
     * (e.g. to audit what got archived/merged), or status=ARCHIVED/MERGED to
     * see just those.
     */
    @GetMapping("/{datasetId}/records")
    public List<RecordResponse> records(@AuthenticationPrincipal UserPrincipal principal,
                                        @PathVariable UUID datasetId,
                                        @RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "50") int size,
                                        @RequestParam(defaultValue = "ACTIVE") String status) {
        requireDatasetInOrg(principal.getOrganizationId(), datasetId);
        int cappedSize = Math.min(size, 200);

        List<RecordStatus> statuses = status.equalsIgnoreCase("ALL")
                ? List.of(RecordStatus.values())
                : List.of(RecordStatus.valueOf(status.toUpperCase()));

        Page<ImportedRecord> results = importedRecordRepository.findAllByOrganizationIdAndDatasetIdAndRecordStatusIn(
                principal.getOrganizationId(), datasetId, statuses, PageRequest.of(page, cappedSize));

        List<UUID> recordIds = results.getContent().stream().map(ImportedRecord::getId).toList();
        Map<UUID, String> decisionByRecordId = loadReviewDecisions(principal.getOrganizationId(), recordIds);

        return results.map(r -> new RecordResponse(
                r.getId(), r.getSourceRowNumber(), r.isValid(), r.getRawValuesJson(),
                r.getRecordStatus().name(), r.getMergedIntoRecordId(), r.getDeduplicatedId(),
                decisionByRecordId.get(r.getId())
        )).getContent();
    }

    /**
     * For records that were "Kept Both", "Linked", or "Ignore Match"-ed - the
     * record itself never changed, so the only place that decision is visible
     * is the DuplicateCandidate it was resolved on. Picks the most recent
     * resolved (non-pending) candidate touching each record, if any.
     */
    private Map<UUID, String> loadReviewDecisions(UUID organizationId, List<UUID> recordIds) {
        if (recordIds.isEmpty()) return Map.of();
        List<DuplicateCandidate> resolved = duplicateCandidateRepository
                .findAllByOrganizationIdAndRecordAIdInOrRecordBIdInAndStatusNotIn(organizationId, recordIds, recordIds, UNRESOLVED);

        Map<UUID, String> byRecord = new HashMap<>();
        for (DuplicateCandidate c : resolved) {
            // MERGED/ARCHIVED/DELETED already show up via recordStatus itself -
            // only surface the "nothing changed but a decision was made" statuses here.
            if (c.getStatus() == CandidateReviewStatus.KEPT_SEPARATE
                    || c.getStatus() == CandidateReviewStatus.LINKED
                    || c.getStatus() == CandidateReviewStatus.FALSE_POSITIVE) {
                byRecord.putIfAbsent(c.getRecordAId(), c.getStatus().name());
                byRecord.putIfAbsent(c.getRecordBId(), c.getStatus().name());
            }
        }
        return byRecord;
    }

    private DatasetResponse toDatasetResponse(UUID organizationId, Dataset dataset) {
        long active = importedRecordRepository.countByOrganizationIdAndDatasetIdAndRecordStatus(
                organizationId, dataset.getId(), RecordStatus.ACTIVE);
        return new DatasetResponse(dataset.getId(), dataset.getName(), dataset.getRecordCount(), active, dataset.getSchemaJson());
    }

    private Dataset requireDatasetInOrg(UUID organizationId, UUID datasetId) {
        Dataset dataset = datasetRepository.findById(datasetId)
                .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));
        if (!dataset.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("Dataset not found");
        }
        return dataset;
    }
}
//package com.recordiq.controller;
//
//import com.recordiq.domain.entity.Dataset;
//import com.recordiq.domain.entity.ImportedRecord;
//import com.recordiq.exception.ResourceNotFoundException;
//import com.recordiq.repository.DatasetRepository;
//import com.recordiq.repository.ImportedRecordRepository;
//import com.recordiq.security.UserPrincipal;
//import org.springframework.data.domain.Page;
//import org.springframework.data.domain.PageRequest;
//import org.springframework.security.core.annotation.AuthenticationPrincipal;
//import org.springframework.web.bind.annotation.*;
//
//import java.util.List;
//import java.util.UUID;
//
//@RestController
//@RequestMapping("/api/v1/datasets")
//public class DatasetController {
//
//    private final DatasetRepository datasetRepository;
//    private final ImportedRecordRepository importedRecordRepository;
//
//    public DatasetController(DatasetRepository datasetRepository, ImportedRecordRepository importedRecordRepository) {
//        this.datasetRepository = datasetRepository;
//        this.importedRecordRepository = importedRecordRepository;
//    }
//
//    public record DatasetResponse(UUID id, String name, long recordCount, String schemaJson) {}
//    public record RecordResponse(UUID id, long sourceRowNumber, boolean valid, String rawValuesJson) {}
//
//    @GetMapping
//    public List<DatasetResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
//        return datasetRepository.findAllByOrganizationId(principal.getOrganizationId()).stream()
//                .map(d -> new DatasetResponse(d.getId(), d.getName(), d.getRecordCount(), d.getSchemaJson()))
//                .toList();
//    }
//
//    @GetMapping("/{datasetId}")
//    public DatasetResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID datasetId) {
//        Dataset dataset = requireDatasetInOrg(principal.getOrganizationId(), datasetId);
//        return new DatasetResponse(dataset.getId(), dataset.getName(), dataset.getRecordCount(), dataset.getSchemaJson());
//    }
//
//    @GetMapping("/{datasetId}/records")
//    public List<RecordResponse> records(@AuthenticationPrincipal UserPrincipal principal,
//                                         @PathVariable UUID datasetId,
//                                         @RequestParam(defaultValue = "0") int page,
//                                         @RequestParam(defaultValue = "50") int size) {
//        requireDatasetInOrg(principal.getOrganizationId(), datasetId); // 404s if not ours, before paging
//        int cappedSize = Math.min(size, 200);
//        Page<ImportedRecord> results = importedRecordRepository.findAllByDatasetId(
//                datasetId, PageRequest.of(page, cappedSize));
//        return results.map(r -> new RecordResponse(r.getId(), r.getSourceRowNumber(), r.isValid(), r.getRawValuesJson()))
//                .getContent();
//    }
//
//    private Dataset requireDatasetInOrg(UUID organizationId, UUID datasetId) {
//        Dataset dataset = datasetRepository.findById(datasetId)
//                .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));
//        if (!dataset.getOrganizationId().equals(organizationId)) {
//            throw new ResourceNotFoundException("Dataset not found");
//        }
//        return dataset;
//    }
//}
