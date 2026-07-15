package com.recordiq.service.matching.matcher;

import com.recordiq.domain.enums.MatchAlgorithm;
import com.recordiq.exception.MatchingException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
public class FieldMatcherRegistry {

    private final Map<MatchAlgorithm, FieldMatcher> byAlgorithm = new EnumMap<>(MatchAlgorithm.class);

    public FieldMatcherRegistry(ExactMatcher exact, LevenshteinMatcher levenshtein, JaroWinklerMatcher jaroWinkler,
                                SoundexMatcher soundex, DoubleMetaphoneMatcher doubleMetaphone,
                                DateToleranceMatcher dateTolerance, GeoProximityMatcher geoProximity) {
        byAlgorithm.put(MatchAlgorithm.EXACT, exact);
        byAlgorithm.put(MatchAlgorithm.LEVENSHTEIN, levenshtein);
        byAlgorithm.put(MatchAlgorithm.JARO_WINKLER, jaroWinkler);
        byAlgorithm.put(MatchAlgorithm.SOUNDEX, soundex);
        byAlgorithm.put(MatchAlgorithm.DOUBLE_METAPHONE, doubleMetaphone);
        byAlgorithm.put(MatchAlgorithm.DATE_TOLERANCE, dateTolerance);
        byAlgorithm.put(MatchAlgorithm.GEO_PROXIMITY, geoProximity);
    }

    public FieldMatcher get(MatchAlgorithm algorithm) {
        FieldMatcher matcher = byAlgorithm.get(algorithm);
        if (matcher == null) {
            throw new MatchingException("No matcher implementation registered for algorithm " + algorithm);
        }
        return matcher;
    }
}