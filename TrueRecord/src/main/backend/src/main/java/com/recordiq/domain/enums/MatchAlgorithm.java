package com.recordiq.domain.enums;

public enum MatchAlgorithm {
    EXACT,
    LEVENSHTEIN,
    JARO_WINKLER,
    SOUNDEX,
    DOUBLE_METAPHONE,
    DATE_TOLERANCE,
    GEO_PROXIMITY
}