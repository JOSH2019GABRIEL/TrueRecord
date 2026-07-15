package com.recordiq.service.matching.matcher;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ExactMatcher implements FieldMatcher {
    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        return value1.trim().equalsIgnoreCase(value2.trim()) ? 1.0 : 0.0;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}