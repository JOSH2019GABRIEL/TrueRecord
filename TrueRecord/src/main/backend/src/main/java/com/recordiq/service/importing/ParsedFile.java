package com.recordiq.service.importing;

import java.util.List;

/**
 * Uniform result of parsing either a CSV or an Excel file, so downstream
 * validation/ingestion doesn't need to know or care which file type it
 * originally came from.
 */
public record ParsedFile(
        List<String> headers,
        List<List<String>> rows,
        String detectedEncoding // null for Excel, which is binary and encoding-agnostic
) {}
