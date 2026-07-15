package com.recordiq.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.recordiq.domain.entity.Connector;
import com.recordiq.domain.entity.Dataset;
import com.recordiq.domain.entity.ImportJob;
import com.recordiq.domain.entity.ImportedRecord;
import com.recordiq.domain.enums.ImportSourceType;
import com.recordiq.repository.DatasetRepository;
import com.recordiq.repository.ImportJobRepository;
import com.recordiq.repository.ImportedRecordRepository;
import com.recordiq.service.connector.ConnectorDownloadResult;
import com.recordiq.service.connector.ConnectorRegistry;
import com.recordiq.service.connector.DataConnector;
import com.recordiq.service.importing.CsvFileParser;
import com.recordiq.service.importing.ExcelFileParser;
import com.recordiq.service.importing.ParsedFile;
import com.recordiq.service.importing.RowValidator;
import jakarta.persistence.EntityManager;
import org.hibernate.Session;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Does the actual parse/validate/ingest work for a single import job, inside
 * a real Spring-managed transaction. Split out from {@link ImportProcessingService}
 * specifically so {@code @Transactional} isn't silently bypassed by
 * self-invocation (see that class's javadoc for why).
 */
@Service
public class ImportJobRunner {

    private static final int BATCH_SIZE = 500;
    private static final int MAX_SAMPLE_ERRORS = 200;

    private final ImportJobRepository importJobRepository;
    private final DatasetRepository datasetRepository;
    private final ImportedRecordRepository importedRecordRepository;
    private final AuditService auditService;
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final ConnectorRegistry connectorRegistry;

    public ImportJobRunner(ImportJobRepository importJobRepository,
                           DatasetRepository datasetRepository,
                           ImportedRecordRepository importedRecordRepository,
                           AuditService auditService,
                           EntityManager entityManager, ConnectorRegistry connectorRegistry) {
        this.importJobRepository = importJobRepository;
        this.datasetRepository = datasetRepository;
        this.importedRecordRepository = importedRecordRepository;
        this.auditService = auditService;
        this.entityManager = entityManager;
        this.connectorRegistry = connectorRegistry;
    }

    @Transactional
    public void doProcess(UUID importJobId, UUID organizationId) throws Exception {
        Session session = entityManager.unwrap(Session.class);
        session.enableFilter("tenantFilter").setParameter("organizationId", organizationId);

        ImportJob job = importJobRepository.findById(importJobId)
                .orElseThrow(() -> new IllegalStateException("Import job vanished mid-processing: " + importJobId));

        job.setStatus(ImportJob.ImportStatus.DETECTING_SCHEMA);
        job.setStartedAt(Instant.now());
        importJobRepository.save(job);

        List<String> headers;
        List<List<String>> rows;
        String detectedEncoding;

        if (job.getSourceType() == ImportSourceType.CONNECTOR) {
            Connector connector = job.getConnector();
            DataConnector impl = connectorRegistry.get(connector.getType());
            ConnectorDownloadResult result = impl.download(connector.getConfigJson(), connector.getEncryptedCredentials());
            headers = result.headers();
            rows = result.rows();
            detectedEncoding = result.detectedEncoding();
        } else {
            byte[] fileBytes = Files.readAllBytes(Path.of(job.getStoredPath()));
            ParsedFile parsed = switch (job.getFileType()) {
                case CSV -> CsvFileParser.parse(fileBytes);
                case XLSX, XLS -> ExcelFileParser.parse(fileBytes);
            };
            headers = parsed.headers();
            rows = parsed.rows();
            detectedEncoding = parsed.detectedEncoding();
        }

        ingestRows(job, organizationId, headers, rows, detectedEncoding);
    }

    /** Shared by both file-based and connector-based imports once rows are in hand. */
    private void ingestRows(ImportJob job, UUID organizationId, List<String> headers,
                            List<List<String>> rows, String detectedEncoding) throws Exception {
        job.setDetectedEncoding(detectedEncoding);

        Dataset dataset = job.getDataset();
        dataset.setSchemaJson(objectMapper.writeValueAsString(
                headers.stream().map(h -> Map.of("name", h, "type", "STRING")).toList()));

        job.setStatus(ImportJob.ImportStatus.VALIDATING);
        importJobRepository.save(job);

        List<Map<String, Object>> errorSample = new ArrayList<>();
        long validCount = 0;
        long invalidCount = 0;

        job.setStatus(ImportJob.ImportStatus.IMPORTING);
        importJobRepository.save(job);

        List<ImportedRecord> batch = new ArrayList<>(BATCH_SIZE);
        long rowNumber = 1;
        for (List<String> row : rows) {
            RowValidator.ValidationResult result = RowValidator.validateRow(headers, row, rowNumber);

            if (result.rowIsValid()) {
                validCount++;
            } else {
                invalidCount++;
                if (errorSample.size() < MAX_SAMPLE_ERRORS) {
                    for (var issue : result.issues()) {
                        errorSample.add(Map.of("row", issue.rowNumber(), "message", issue.message()));
                    }
                }
            }

            Map<String, String> rowMap = new LinkedHashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                String value = i < row.size() ? row.get(i) : null;
                rowMap.put(headers.get(i), value);
            }

            ImportedRecord record = new ImportedRecord();
            record.setOrganizationId(organizationId);
            record.setDataset(dataset);
            record.setImportJob(job);
            record.setSourceRowNumber(rowNumber);
            record.setRawValuesJson(objectMapper.writeValueAsString(rowMap));
            record.setValid(result.rowIsValid());
            batch.add(record);

            if (batch.size() >= BATCH_SIZE) {
                importedRecordRepository.saveAll(batch);
                entityManager.flush();
                entityManager.clear();
                batch.clear();
            }

            rowNumber++;
        }
        if (!batch.isEmpty()) {
            importedRecordRepository.saveAll(batch);
        }

        dataset.setRecordCount(dataset.getRecordCount() + validCount + invalidCount);
        datasetRepository.save(dataset);

        job.setTotalRows(validCount + invalidCount);
        job.setValidRows(validCount);
        job.setInvalidRows(invalidCount);
        job.setValidationErrorsJson(objectMapper.writeValueAsString(errorSample));
        job.setStatus(ImportJob.ImportStatus.COMPLETED);
        job.setCompletedAt(Instant.now());
        importJobRepository.save(job);

        auditService.record(organizationId, job.getUploadedByUserId(), null, "IMPORT_COMPLETED", "ImportJob",
                job.getId().toString(),
                "{\"totalRows\":" + job.getTotalRows() + ",\"validRows\":" + validCount + ",\"invalidRows\":" + invalidCount + "}");
    }
//    @Transactional
//    public void doProcess(UUID importJobId, UUID organizationId) throws Exception {
//        // Enable the tenant filter on THIS bean's persistence context - it does
//        // not carry over from ImportProcessingService, since that class's call
//        // into this @Transactional method opens a fresh EntityManager/session.
//        Session session = entityManager.unwrap(Session.class);
//        session.enableFilter("tenantFilter").setParameter("organizationId", organizationId);
//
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
}