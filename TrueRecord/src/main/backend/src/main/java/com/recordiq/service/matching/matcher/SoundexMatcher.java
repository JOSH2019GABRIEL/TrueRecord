package com.recordiq.service.matching.matcher;

import org.apache.commons.codec.language.Soundex;
import org.springframework.stereotype.Component;

import java.util.Map;

/** Binary phonetic match: 1.0 if Soundex codes match, else 0.0. Best suited for names. */
@Component
public class SoundexMatcher implements FieldMatcher {

    private final Soundex soundex = new Soundex();

    @Override
    public double score(String value1, String value2, Map<String, Object> params) {
        if (isBlank(value1) || isBlank(value2)) return 0.0;
        try {
            return soundex.encode(value1.trim()).equals(soundex.encode(value2.trim())) ? 1.0 : 0.0;
        } catch (IllegalArgumentException e) {
            // Soundex throws on inputs with no mappable letters (e.g. all-numeric or all-symbol strings)
            return 0.0;
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}