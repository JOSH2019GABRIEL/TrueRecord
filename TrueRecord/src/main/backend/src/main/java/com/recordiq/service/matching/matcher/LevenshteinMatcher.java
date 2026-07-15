package com.recordiq.service.matching.matcher;

import org.apache.commons.text.similarity.LevenshteinDistance;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class LevenshteinMatcher implements FieldMatcher {

    private final LevenshteinDistance distance = LevenshteinDistance.getDefaultInstance();

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        String a = value1.trim().toLowerCase();
        String b = value2.trim().toLowerCase();
        int maxLen = Math.max(a.length(), b.length());
        if (maxLen == 0) return 1.0;
        int editDistance = distance.apply(a, b);
        return 1.0 - ((double) editDistance / maxLen);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}