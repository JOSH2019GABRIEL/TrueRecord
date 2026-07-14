package com.recordiq.service.importing;

import java.util.ArrayList;
import java.util.List;

/**
 * Basic structural validation for Phase 1 (Spec Section 6.5: "null/validation
 * checks"). Field-level semantic validation (e.g. "DOB must be a valid date",
 * matching-weight-aware required fields) is part of Field Mapping in Phase 3,
 * once canonical field mapping exists to validate against.
 */
public final class RowValidator {

    private RowValidator() {
    }

    public record ValidationIssue(long rowNumber, String column, String message) {}

    public record ValidationResult(List<ValidationIssue> issues, boolean rowIsValid) {}

    public static ValidationResult validateRow(List<String> headers, List<String> row, long rowNumber) {
        List<ValidationIssue> issues = new ArrayList<>();

        if (row.size() != headers.size()) {
            issues.add(new ValidationIssue(rowNumber, null,
                    "Row has " + row.size() + " values but header has " + headers.size() + " columns"));
        }

        boolean allBlank = row.stream().allMatch(v -> v == null || v.isBlank());
        if (allBlank) {
            issues.add(new ValidationIssue(rowNumber, null, "Row is entirely blank"));
        }

        return new ValidationResult(issues, issues.isEmpty());
    }
}
