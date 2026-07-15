package com.recordiq.dto;

import java.util.UUID;

public record StartConnectorImportRequest(UUID projectId, UUID datasetId, String newDatasetName) {
}