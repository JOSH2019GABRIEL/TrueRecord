package com.recordiq.controller;

import com.recordiq.domain.entity.Dataset;
import com.recordiq.domain.entity.ImportedRecord;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.DatasetRepository;
import com.recordiq.repository.ImportedRecordRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/datasets")
public class DatasetController {

    private final DatasetRepository datasetRepository;
    private final ImportedRecordRepository importedRecordRepository;

    public DatasetController(DatasetRepository datasetRepository, ImportedRecordRepository importedRecordRepository) {
        this.datasetRepository = datasetRepository;
        this.importedRecordRepository = importedRecordRepository;
    }

    public record DatasetResponse(UUID id, String name, long recordCount, String schemaJson) {}
    public record RecordResponse(UUID id, long sourceRowNumber, boolean valid, String rawValuesJson) {}

    @GetMapping
    public List<DatasetResponse> list(@AuthenticationPrincipal UserPrincipal principal) {
        return datasetRepository.findAllByOrganizationId(principal.getOrganizationId()).stream()
                .map(d -> new DatasetResponse(d.getId(), d.getName(), d.getRecordCount(), d.getSchemaJson()))
                .toList();
    }

    @GetMapping("/{datasetId}")
    public DatasetResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID datasetId) {
        Dataset dataset = requireDatasetInOrg(principal.getOrganizationId(), datasetId);
        return new DatasetResponse(dataset.getId(), dataset.getName(), dataset.getRecordCount(), dataset.getSchemaJson());
    }

    @GetMapping("/{datasetId}/records")
    public List<RecordResponse> records(@AuthenticationPrincipal UserPrincipal principal,
                                         @PathVariable UUID datasetId,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "50") int size) {
        requireDatasetInOrg(principal.getOrganizationId(), datasetId); // 404s if not ours, before paging
        int cappedSize = Math.min(size, 200);
        Page<ImportedRecord> results = importedRecordRepository.findAllByDatasetId(
                datasetId, PageRequest.of(page, cappedSize));
        return results.map(r -> new RecordResponse(r.getId(), r.getSourceRowNumber(), r.isValid(), r.getRawValuesJson()))
                .getContent();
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
