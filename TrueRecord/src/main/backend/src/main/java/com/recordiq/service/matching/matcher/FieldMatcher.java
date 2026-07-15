package com.recordiq.service.matching.matcher;

import java.util.Map;

/**
 * Scores similarity between two field values, normalized to [0.0, 1.0] where
 * 1.0 is an exact/confident match and 0.0 is no similarity. Returns 0.0 (not an
 * exception) when either value is null/blank - a missing value contributes no
 * evidence of similarity but shouldn't crash the composite scoring pass.
 */
public interface FieldMatcher {
    double score(String value1, String value2, Map<String, Object> params);
}