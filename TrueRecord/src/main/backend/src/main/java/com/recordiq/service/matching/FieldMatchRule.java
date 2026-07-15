package com.recordiq.service.matching;

import java.util.Map;

/**
 * One field's contribution to the composite match score. Persisted as part of
 * MatchingRule.fieldRulesJson (a JSON array of these). Params vary by algorithm:
 * DATE_TOLERANCE expects {"windowDays": N}; GEO_PROXIMITY expects {"radiusMeters": N}.
 * Other algorithms currently need no params.
 */
public record FieldMatchRule(
        String sourceField,
        com.recordiq.domain.enums.MatchAlgorithm algorithm,
        double weight,
        Map<String, Object> params
) {
}