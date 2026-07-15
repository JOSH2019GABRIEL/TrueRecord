package com.recordiq.service.matching.matcher;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Tolerant date comparison: score decays linearly from 1.0 (same date) to 0.0
 * at the configured windowDays. Dates outside the window score 0.0. Expects
 * ISO-8601 (yyyy-MM-dd) - field mapping/normalization upstream is responsible
 * for getting source dates into that format before matching runs.
 */
@Component
public class DateToleranceMatcher implements FieldMatcher {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        int windowDays = intParam(params, "windowDays", 0);

        try {
            LocalDate d1 = LocalDate.parse(value1.trim(), FORMAT);
            LocalDate d2 = LocalDate.parse(value2.trim(), FORMAT);
            long diffDays = Math.abs(java.time.temporal.ChronoUnit.DAYS.between(d1, d2));
            if (diffDays == 0) return 1.0;
            if (windowDays <= 0 || diffDays > windowDays) return 0.0;
            return 1.0 - ((double) diffDays / windowDays);
        } catch (DateTimeParseException e) {
            return 0.0;
        }
    }

    private int intParam(Map<String, Object> params, String key, int fallback) {
        if (params == null || !params.containsKey(key)) return fallback;
        Object v = params.get(key);
        return v instanceof Number n ? n.intValue() : fallback;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}