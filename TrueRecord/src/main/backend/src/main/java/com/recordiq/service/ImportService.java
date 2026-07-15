package com.recordiq.service;

import com.recordiq.config.ImportProperties;
import com.recordiq.domain.entity.Connector;
import com.recordiq.domain.entity.Dataset;
import com.recordiq.domain.entity.ImportJob;
import com.recordiq.domain.entity.Project;
import com.recordiq.domain.enums.ImportSourceType;
import com.recordiq.dto.ImportJobResponse;
import com.recordiq.exception.ImportValidationException;
import com.recordiq.exception.ResourceNotFoundException;
import com.recordiq.repository.ConnectorRepository;
import com.recordiq.repository.DatasetRepository;
import com.recordiq.repository.ImportJobRepository;
import com.recordiq.repository.ProjectRepository;
import com.recordiq.security.UserPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Handles the synchronous, fast part of an import: validating the upload
 * itself, storing the file, and creating the {@link ImportJob} record. The
 * slow part (parsing, row validation, ingestion) is handed off to
 * {@link ImportProcessingService#processAsync} so the HTTP response returns
 * immediately with a job id the client can poll.
 * <p>
 * IMPORTANT: dispatch of the async job is deferred until after this method's
 * transaction actually commits (see {@link TransactionSynchronizationManager}
 * usage below). Without this, the async worker thread can query for the
 * {@link ImportJob} row on its own DB connection before the INSERT from this
 * transaction is visible (READ COMMITTED semantics), causing a spurious
 * "Import job vanished mid-processing" failure.
 */
@Service
public class ImportService {

    private final ImportJobRepository importJobRepository;
    private final ProjectRepository projectRepository;
    private final DatasetRepository datasetRepository;
    private final ImportProperties importProperties;
    private final ImportProcessingService importProcessingService;
    private final LicenseService licenseService;
    private final AuditService auditService;
    private final ConnectorRepository connectorRepository;

    public ImportService(ImportJobRepository importJobRepository,
                         ProjectRepository projectRepository,
                         DatasetRepository datasetRepository,
                         ImportProperties importProperties,
                         ImportProcessingService importProcessingService,
                         LicenseService licenseService,
                         AuditService auditService, ConnectorRepository connectorRepository) {
        this.importJobRepository = importJobRepository;
        this.projectRepository = projectRepository;
        this.datasetRepository = datasetRepository;
        this.importProperties = importProperties;
        this.importProcessingService = importProcessingService;
        this.licenseService = licenseService;
        this.auditService = auditService;
        this.connectorRepository = connectorRepository;
    }

    @Transactional
    public ImportJobResponse startImport(UUID organizationId, UUID projectId, UUID existingDatasetId,
                                         String newDatasetName, MultipartFile file, UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);

        if (file == null || file.isEmpty()) {
            throw new ImportValidationException("No file was uploaded");
        }

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        ImportJob.FileType fileType = detectFileType(file.getOriginalFilename());

        Dataset dataset;
        if (existingDatasetId != null) {
            dataset = datasetRepository.findById(existingDatasetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));
        } else {
            dataset = new Dataset();
            dataset.setOrganizationId(organizationId);
            dataset.setProject(project);
            dataset.setName(newDatasetName != null && !newDatasetName.isBlank()
                    ? newDatasetName
                    : stripExtension(file.getOriginalFilename()));
            dataset = datasetRepository.save(dataset);
        }

        Path storedPath = storeFile(organizationId, file);

        ImportJob job = new ImportJob();
        job.setOrganizationId(organizationId);
        job.setDataset(dataset);
        job.setOriginalFilename(file.getOriginalFilename());
        job.setStoredPath(storedPath.toString());
        job.setFileType(fileType);
        job.setStatus(ImportJob.ImportStatus.UPLOADED);
        job.setUploadedByUserId(actor.getUserId());
        job = importJobRepository.save(job);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "IMPORT_STARTED", "ImportJob",
                job.getId().toString(), "{\"filename\":\"" + job.getOriginalFilename() + "\"}");

        scheduleProcessingAfterCommit(job.getId(), organizationId);

        return toResponse(job);
    }

    /**
     * Ensures the async import worker only starts after this transaction's
     * INSERT of the ImportJob row is actually committed and visible to other
     * connections. Falls back to firing immediately if, for some reason,
     * there's no active transaction (e.g. called from a test harness).
     */
    private void scheduleProcessingAfterCommit(UUID jobId, UUID organizationId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    importProcessingService.processAsync(jobId, organizationId);
                }
            });
        } else {
            importProcessingService.processAsync(jobId, organizationId);
        }
    }

    public ImportJobResponse getStatus(UUID organizationId, UUID importJobId) {
        ImportJob job = requireJobInOrg(organizationId, importJobId);
        return toResponse(job);
    }

    public List<ImportJobResponse> listImports(UUID organizationId) {
        return importJobRepository.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
                .map(ImportService::toResponse)
                .toList();
    }

    private ImportJob requireJobInOrg(UUID organizationId, UUID importJobId) {
        ImportJob job = importJobRepository.findById(importJobId)
                .orElseThrow(() -> new ResourceNotFoundException("Import job not found"));
        if (!job.getOrganizationId().equals(organizationId)) {
            throw new ResourceNotFoundException("Import job not found");
        }
        return job;
    }

    private ImportJob.FileType detectFileType(String filename) {
        String ext = extension(filename);
        return switch (ext) {
            case "csv" -> ImportJob.FileType.CSV;
            case "xlsx" -> ImportJob.FileType.XLSX;
            case "xls" -> ImportJob.FileType.XLS;
            default -> throw new ImportValidationException(
                    "Unsupported file type '." + ext + "'. Supported: " + importProperties.getSupportedExtensions());
        };
    }

    private String extension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private String stripExtension(String filename) {
        if (filename == null) return "Untitled dataset";
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private Path storeFile(UUID organizationId, MultipartFile file) {
        try {
            Path dir = Paths.get(importProperties.getStoragePath(), organizationId.toString());
            Files.createDirectories(dir);
            String safeName = UUID.randomUUID() + "-" + sanitizeFilename(file.getOriginalFilename());
            Path target = dir.resolve(safeName);
            file.transferTo(target);
            return target;
        } catch (IOException e) {
            throw new ImportValidationException("Failed to store uploaded file: " + e.getMessage());
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null) return "upload";
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static ImportJobResponse toResponse(ImportJob job) {
        return new ImportJobResponse(
                job.getId(),
                job.getOriginalFilename(),
                job.getFileType() != null ? job.getFileType().name() : null,
                job.getStatus().name(),
                job.getDetectedEncoding(),
                job.getTotalRows(),
                job.getValidRows(),
                job.getInvalidRows(),
                job.getValidationErrorsJson(),
                job.getDataset() != null ? job.getDataset().getId() : null,
                job.getCreatedAt(),
                job.getCompletedAt(),
                job.getErrorMessage()
        );
    }

    // new method:
    @Transactional
    public ImportJobResponse startImportFromConnector(UUID organizationId, UUID connectorId, UUID projectId,
                                                      UUID existingDatasetId, String newDatasetName,
                                                      UserPrincipal actor) {
        licenseService.requireActiveLicense(organizationId);

        Connector connector = connectorRepository.findByIdAndOrganizationId(connectorId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Connector not found"));

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));

        Dataset dataset;
        if (existingDatasetId != null) {
            dataset = datasetRepository.findById(existingDatasetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));
        } else {
            dataset = new Dataset();
            dataset.setOrganizationId(organizationId);
            dataset.setProject(project);
            dataset.setName(newDatasetName != null && !newDatasetName.isBlank()
                    ? newDatasetName
                    : connector.getName() + " import");
            dataset = datasetRepository.save(dataset);
        }

        ImportJob job = new ImportJob();
        job.setOrganizationId(organizationId);
        job.setDataset(dataset);
        job.setSourceType(ImportSourceType.CONNECTOR);
        job.setConnector(connector);
        job.setOriginalFilename(connector.getName() + " (" + Instant.now() + ")");
        job.setStatus(ImportJob.ImportStatus.UPLOADED);
        job.setUploadedByUserId(actor.getUserId());
        job = importJobRepository.save(job);

        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "IMPORT_STARTED", "ImportJob",
                job.getId().toString(), "{\"connectorId\":\"" + connectorId + "\",\"connectorName\":\"" + connector.getName() + "\"}");

        UUID jobId = job.getId();
        scheduleProcessingAfterCommit(jobId, organizationId);

        return toResponse(job);
    }
}
//package com.recordiq.service;
//
//import com.recordiq.config.ImportProperties;
//import com.recordiq.domain.entity.Dataset;
//import com.recordiq.domain.entity.ImportJob;
//import com.recordiq.domain.entity.Project;
//import com.recordiq.dto.ImportJobResponse;
//import com.recordiq.exception.ImportValidationException;
//import com.recordiq.exception.ResourceNotFoundException;
//import com.recordiq.repository.DatasetRepository;
//import com.recordiq.repository.ImportJobRepository;
//import com.recordiq.repository.ProjectRepository;
//import com.recordiq.security.UserPrincipal;
//import org.springframework.stereotype.Service;
//import org.springframework.transaction.annotation.Transactional;
//import org.springframework.web.multipart.MultipartFile;
//
//import java.io.IOException;
//import java.nio.file.Files;
//import java.nio.file.Path;
//import java.nio.file.Paths;
//import java.util.List;
//import java.util.Locale;
//import java.util.UUID;
//
///**
// * Handles the synchronous, fast part of an import: validating the upload
// * itself, storing the file, and creating the {@link ImportJob} record. The
// * slow part (parsing, row validation, ingestion) is handed off to
// * {@link ImportProcessingService#processAsync} so the HTTP response returns
// * immediately with a job id the client can poll.
// */
//@Service
//public class ImportService {
//
//    private final ImportJobRepository importJobRepository;
//    private final ProjectRepository projectRepository;
//    private final DatasetRepository datasetRepository;
//    private final ImportProperties importProperties;
//    private final ImportProcessingService importProcessingService;
//    private final LicenseService licenseService;
//    private final AuditService auditService;
//
//    public ImportService(ImportJobRepository importJobRepository,
//                          ProjectRepository projectRepository,
//                          DatasetRepository datasetRepository,
//                          ImportProperties importProperties,
//                          ImportProcessingService importProcessingService,
//                          LicenseService licenseService,
//                          AuditService auditService) {
//        this.importJobRepository = importJobRepository;
//        this.projectRepository = projectRepository;
//        this.datasetRepository = datasetRepository;
//        this.importProperties = importProperties;
//        this.importProcessingService = importProcessingService;
//        this.licenseService = licenseService;
//        this.auditService = auditService;
//    }
//
//    @Transactional
//    public ImportJobResponse startImport(UUID organizationId, UUID projectId, UUID existingDatasetId,
//                                          String newDatasetName, MultipartFile file, UserPrincipal actor) {
//        licenseService.requireActiveLicense(organizationId);
//
//        if (file == null || file.isEmpty()) {
//            throw new ImportValidationException("No file was uploaded");
//        }
//
//        Project project = projectRepository.findById(projectId)
//                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
//
//        ImportJob.FileType fileType = detectFileType(file.getOriginalFilename());
//
//        Dataset dataset;
//        if (existingDatasetId != null) {
//            dataset = datasetRepository.findById(existingDatasetId)
//                    .orElseThrow(() -> new ResourceNotFoundException("Dataset not found"));
//        } else {
//            dataset = new Dataset();
//            dataset.setOrganizationId(organizationId);
//            dataset.setProject(project);
//            dataset.setName(newDatasetName != null && !newDatasetName.isBlank()
//                    ? newDatasetName
//                    : stripExtension(file.getOriginalFilename()));
//            dataset = datasetRepository.save(dataset);
//        }
//
//        Path storedPath = storeFile(organizationId, file);
//
//        ImportJob job = new ImportJob();
//        job.setOrganizationId(organizationId);
//        job.setDataset(dataset);
//        job.setOriginalFilename(file.getOriginalFilename());
//        job.setStoredPath(storedPath.toString());
//        job.setFileType(fileType);
//        job.setStatus(ImportJob.ImportStatus.UPLOADED);
//        job.setUploadedByUserId(actor.getUserId());
//        job = importJobRepository.save(job);
//
//        auditService.record(organizationId, actor.getUserId(), actor.getUsername(), "IMPORT_STARTED", "ImportJob",
//                job.getId().toString(), "{\"filename\":\"" + job.getOriginalFilename() + "\"}");
//
//        importProcessingService.processAsync(job.getId(), organizationId);
//
//        return toResponse(importJobRepository.findById(job.getId()).orElseThrow());
//    }
//
//    public ImportJobResponse getStatus(UUID organizationId, UUID importJobId) {
//        ImportJob job = requireJobInOrg(organizationId, importJobId);
//        return toResponse(job);
//    }
//
//    public List<ImportJobResponse> listImports(UUID organizationId) {
//        return importJobRepository.findAllByOrganizationIdOrderByCreatedAtDesc(organizationId).stream()
//                .map(ImportService::toResponse)
//                .toList();
//    }
//
//    private ImportJob requireJobInOrg(UUID organizationId, UUID importJobId) {
//        ImportJob job = importJobRepository.findById(importJobId)
//                .orElseThrow(() -> new ResourceNotFoundException("Import job not found"));
//        if (!job.getOrganizationId().equals(organizationId)) {
//            throw new ResourceNotFoundException("Import job not found");
//        }
//        return job;
//    }
//
//    private ImportJob.FileType detectFileType(String filename) {
//        String ext = extension(filename);
//        return switch (ext) {
//            case "csv" -> ImportJob.FileType.CSV;
//            case "xlsx" -> ImportJob.FileType.XLSX;
//            case "xls" -> ImportJob.FileType.XLS;
//            default -> throw new ImportValidationException(
//                    "Unsupported file type '." + ext + "'. Supported: " + importProperties.getSupportedExtensions());
//        };
//    }
//
//    private String extension(String filename) {
//        if (filename == null || !filename.contains(".")) {
//            return "";
//        }
//        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
//    }
//
//    private String stripExtension(String filename) {
//        if (filename == null) return "Untitled dataset";
//        int dot = filename.lastIndexOf('.');
//        return dot > 0 ? filename.substring(0, dot) : filename;
//    }
//
//    private Path storeFile(UUID organizationId, MultipartFile file) {
//        try {
//            Path dir = Paths.get(importProperties.getStoragePath(), organizationId.toString());
//            Files.createDirectories(dir);
//            String safeName = UUID.randomUUID() + "-" + sanitizeFilename(file.getOriginalFilename());
//            Path target = dir.resolve(safeName);
//            file.transferTo(target);
//            return target;
//        } catch (IOException e) {
//            throw new ImportValidationException("Failed to store uploaded file: " + e.getMessage());
//        }
//    }
//
//    private String sanitizeFilename(String filename) {
//        if (filename == null) return "upload";
//        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
//    }
//
//    private static ImportJobResponse toResponse(ImportJob job) {
//        return new ImportJobResponse(
//                job.getId(),
//                job.getOriginalFilename(),
//                job.getFileType().name(),
//                job.getStatus().name(),
//                job.getDetectedEncoding(),
//                job.getTotalRows(),
//                job.getValidRows(),
//                job.getInvalidRows(),
//                job.getValidationErrorsJson(),
//                job.getDataset() != null ? job.getDataset().getId() : null,
//                job.getCreatedAt(),
//                job.getCompletedAt(),
//                job.getErrorMessage()
//        );
//    }
//}
