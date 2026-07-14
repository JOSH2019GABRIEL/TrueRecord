package com.recordiq.service;

import com.recordiq.repository.ImportJobRepository;
import com.recordiq.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Runs off the web request thread (Design Principle: "Async by default").
 * Because this executes on a plain worker thread with no incoming HTTP
 * request, it must manually (re)establish {@link TenantContext} for the
 * duration of the job - neither the servlet filter chain nor Spring Security
 * ever runs here.
 * <p>
 * The actual processing transaction lives in {@link ImportJobRunner}, which
 * is a separate bean. This split matters: Spring's {@code @Transactional} is
 * implemented via a proxy, so calling {@code this.doProcess(...)} from within
 * the same class bypasses the proxy and silently runs with no transaction at
 * all. Delegating to a distinct injected bean ensures the call goes through
 * the proxy and the transaction is real.
 */
@Service
public class ImportProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ImportProcessingService.class);

    private final ImportJobRunner importJobRunner;
    private final ImportJobRepository importJobRepository;
    private final AuditService auditService;

    public ImportProcessingService(ImportJobRunner importJobRunner,
                                   ImportJobRepository importJobRepository,
                                   AuditService auditService) {
        this.importJobRunner = importJobRunner;
        this.importJobRepository = importJobRepository;
        this.auditService = auditService;
    }

    @Async("importTaskExecutor")
    public void processAsync(UUID importJobId, UUID organizationId) {
        TenantContext.setOrganizationId(organizationId);
        try {
            importJobRunner.doProcess(importJobId, organizationId);
        } catch (Exception e) {
            log.error("Import job {} failed", importJobId, e);
            markFailed(importJobId, e.getMessage());
        } finally {
            TenantContext.clear();
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    protected void markFailed(UUID importJobId, String errorMessage) {
        importJobRepository.findById(importJobId).ifPresent(job -> {
            job.setStatus(com.recordiq.domain.entity.ImportJob.ImportStatus.FAILED);
            job.setErrorMessage(errorMessage != null ? errorMessage : "Unknown error during import processing");
            job.setCompletedAt(Instant.now());
            importJobRepository.save(job);
            auditService.record(job.getOrganizationId(), job.getUploadedByUserId(), null, "IMPORT_FAILED",
                    "ImportJob", job.getId().toString(), "{\"error\":\"" + job.getErrorMessage() + "\"}");
        });
    }
}
//package com.recordiq.service;
//
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.recordiq.config.ImportProperties;
//import com.recordiq.domain.entity.Dataset;
//import com.recordiq.domain.entity.ImportJob;
//import com.recordiq.domain.entity.ImportedRecord;
//import com.recordiq.repository.DatasetRepository;
//import com.recordiq.repository.ImportJobRepository;
//import com.recordiq.repository.ImportedRecordRepository;
//import com.recordiq.service.importing.CsvFileParser;
//import com.recordiq.service.importing.ExcelFileParser;
//import com.recordiq.service.importing.ParsedFile;
//import com.recordiq.service.importing.RowValidator;
//import com.recordiq.tenant.TenantContext;
//import jakarta.persistence.EntityManager;
//import org.hibernate.Session;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.scheduling.annotation.Async;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Propagation;
//import org.springframework.transaction.annotation.Transactional;
//
//import java.nio.file.Files;
//import java.nio.file.Path;
//import java.time.Instant;
//import java.util.ArrayList;
//import java.util.LinkedHashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.UUID;
//
///**
// * Runs off the web request thread (Design Principle: "Async by default").
// * Because this executes on a plain worker thread with no incoming HTTP
// * request, it must manually (re)establish both {@link TenantContext} and the
// * Hibernate tenant filter for the duration of the job - neither the servlet
// * filter chain nor Spring Security ever runs here.
// */
//@Service
//public class ImportProcessingService {
//
//    private static final Logger log = LoggerFactory.getLogger(ImportProcessingService.class);
//    private static final int BATCH_SIZE = 500;
//    private static final int MAX_SAMPLE_ERRORS = 200;
//
//    private final ImportJobRepository importJobRepository;
//    private final DatasetRepository datasetRepository;
//    private final ImportedRecordRepository importedRecordRepository;
//    private final ImportProperties importProperties;
//    private final AuditService auditService;
//    private final EntityManager entityManager;
//    private final ObjectMapper objectMapper = new ObjectMapper();
//
//    public ImportProcessingService(ImportJobRepository importJobRepository,
//                                    DatasetRepository datasetRepository,
//                                    ImportedRecordRepository importedRecordRepository,
//                                    ImportProperties importProperties,
//                                    AuditService auditService,
//                                    EntityManager entityManager) {
//        this.importJobRepository = importJobRepository;
//        this.datasetRepository = datasetRepository;
//        this.importedRecordRepository = importedRecordRepository;
//        this.importProperties = importProperties;
//        this.auditService = auditService;
//        this.entityManager = entityManager;
//    }
//
//    @Async("importTaskExecutor")
//    public void processAsync(UUID importJobId, UUID organizationId) {
//        TenantContext.setOrganizationId(organizationId);
//        try {
//            Session session = entityManager.unwrap(Session.class);
//            session.enableFilter("tenantFilter").setParameter("organizationId", organizationId);
//            doProcess(importJobId, organizationId);
//        } catch (Exception e) {
//            log.error("Import job {} failed", importJobId, e);
//            markFailed(importJobId, e.getMessage());
//        } finally {
//            TenantContext.clear();
//        }
//    }
//
//    @Transactional
//    protected void doProcess(UUID importJobId, UUID organizationId) throws Exception {
//        ImportJob job = importJobRepository.findById(importJobId)
//                .orElseThrow(() -> new IllegalStateException("Import job vanished mid-processing: " + importJobId));
//
//        job.setStatus(ImportJob.ImportStatus.DETECTING_SCHEMA);
//        job.setStartedAt(Instant.now());
//        importJobRepository.save(job);
//
//        byte[] fileBytes = Files.readAllBytes(Path.of(job.getStoredPath()));
//
//        ParsedFile parsed = switch (job.getFileType()) {
//            case CSV -> CsvFileParser.parse(fileBytes);
//            case XLSX, XLS -> ExcelFileParser.parse(fileBytes);
//        };
//
//        job.setDetectedEncoding(parsed.detectedEncoding());
//
//        Dataset dataset = job.getDataset();
//        dataset.setSchemaJson(objectMapper.writeValueAsString(
//                parsed.headers().stream().map(h -> Map.of("name", h, "type", "STRING")).toList()));
//
//        job.setStatus(ImportJob.ImportStatus.VALIDATING);
//        importJobRepository.save(job);
//
//        List<Map<String, Object>> errorSample = new ArrayList<>();
//        long validCount = 0;
//        long invalidCount = 0;
//
//        job.setStatus(ImportJob.ImportStatus.IMPORTING);
//        importJobRepository.save(job);
//
//        List<ImportedRecord> batch = new ArrayList<>(BATCH_SIZE);
//        long rowNumber = 1; // row 1 is the first data row, right after the header
//        for (List<String> row : parsed.rows()) {
//            RowValidator.ValidationResult result = RowValidator.validateRow(parsed.headers(), row, rowNumber);
//
//            if (result.rowIsValid()) {
//                validCount++;
//            } else {
//                invalidCount++;
//                if (errorSample.size() < MAX_SAMPLE_ERRORS) {
//                    for (var issue : result.issues()) {
//                        errorSample.add(Map.of("row", issue.rowNumber(), "message", issue.message()));
//                    }
//                }
//            }
//
//            Map<String, String> rowMap = new LinkedHashMap<>();
//            for (int i = 0; i < parsed.headers().size(); i++) {
//                String value = i < row.size() ? row.get(i) : null;
//                rowMap.put(parsed.headers().get(i), value);
//            }
//
//            ImportedRecord record = new ImportedRecord();
//            record.setOrganizationId(organizationId);
//            record.setDataset(dataset);
//            record.setImportJob(job);
//            record.setSourceRowNumber(rowNumber);
//            record.setRawValuesJson(objectMapper.writeValueAsString(rowMap));
//            record.setValid(result.rowIsValid());
//            batch.add(record);
//
//            if (batch.size() >= BATCH_SIZE) {
//                importedRecordRepository.saveAll(batch);
//                entityManager.flush();
//                entityManager.clear();
//                batch.clear();
//            }
//
//            rowNumber++;
//        }
//        if (!batch.isEmpty()) {
//            importedRecordRepository.saveAll(batch);
//        }
//
//        dataset.setRecordCount(dataset.getRecordCount() + validCount + invalidCount);
//        datasetRepository.save(dataset);
//
//        job.setTotalRows(validCount + invalidCount);
//        job.setValidRows(validCount);
//        job.setInvalidRows(invalidCount);
//        job.setValidationErrorsJson(objectMapper.writeValueAsString(errorSample));
//        job.setStatus(ImportJob.ImportStatus.COMPLETED);
//        job.setCompletedAt(Instant.now());
//        importJobRepository.save(job);
//
//        auditService.record(organizationId, job.getUploadedByUserId(), null, "IMPORT_COMPLETED", "ImportJob",
//                job.getId().toString(),
//                "{\"totalRows\":" + job.getTotalRows() + ",\"validRows\":" + validCount + ",\"invalidRows\":" + invalidCount + "}");
//    }
//
//    @Transactional(propagation = Propagation.REQUIRES_NEW)
//    protected void markFailed(UUID importJobId, String errorMessage) {
//        importJobRepository.findById(importJobId).ifPresent(job -> {
//            job.setStatus(ImportJob.ImportStatus.FAILED);
//            job.setErrorMessage(errorMessage != null ? errorMessage : "Unknown error during import processing");
//            job.setCompletedAt(Instant.now());
//            importJobRepository.save(job);
//            auditService.record(job.getOrganizationId(), job.getUploadedByUserId(), null, "IMPORT_FAILED",
//                    "ImportJob", job.getId().toString(), "{\"error\":\"" + job.getErrorMessage() + "\"}");
//        });
//    }
//}
