package com.recordiq.service.matching.matcher;

import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class JaroWinklerMatcher implements FieldMatcher {

    private final JaroWinklerSimilarity similarity = new JaroWinklerSimilarity();

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        return similarity.apply(value1.trim().toLowerCase(), value2.trim().toLowerCase());
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}