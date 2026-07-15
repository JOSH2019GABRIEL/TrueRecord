package com.recordiq.service.matching.matcher;

import org.apache.commons.codec.language.DoubleMetaphone;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Binary phonetic match: 1.0 if Double Metaphone codes match, else 0.0. Handles more transliteration variance than Soundex. */
@Component
public class DoubleMetaphoneMatcher implements FieldMatcher {

    private final DoubleMetaphone metaphone = new DoubleMetaphone();

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        String code1 = metaphone.doubleMetaphone(value1.trim());
        String code2 = metaphone.doubleMetaphone(value2.trim());
        if (code1 == null || code1.isBlank() || code2 == null || code2.isBlank()) return 0.0;
        return code1.equals(code2) ? 1.0 : 0.0;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}