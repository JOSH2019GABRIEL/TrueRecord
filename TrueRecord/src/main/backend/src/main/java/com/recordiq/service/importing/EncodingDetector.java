package com.recordiq.service.importing;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Best-effort encoding detection for uploaded CSV files (Spec Section 6.5:
 * "encoding detection"). Field data collection tools (Kobo/CommCare exports,
 * Excel "CSV" saves, etc.) most commonly produce UTF-8 (with or without a
 * BOM), Windows-1252, or ISO-8859-1. This is a pragmatic heuristic, not a
 * full charset-detection library (e.g. ICU4J) - it covers the common cases
 * without adding a heavy dependency for Phase 1.
 */
public final class EncodingDetector {

    private EncodingDetector() {
    }

    public static Result detect(byte[] bytes) {
        if (hasUtf8Bom(bytes)) {
            return new Result(StandardCharsets.UTF_8, 3);
        }
        if (isValidUtf8(bytes)) {
            return new Result(StandardCharsets.UTF_8, 0);
        }
        // Fall back: Windows-1252 accepts virtually any byte sequence, so it's a safe
        // last resort for Latin-script field data that isn't valid UTF-8.
        return new Result(Charset.forName("windows-1252"), 0);
    }

    private static boolean hasUtf8Bom(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xEF
                && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF;
    }

    private static boolean isValidUtf8(byte[] bytes) {
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(java.nio.ByteBuffer.wrap(bytes));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    public record Result(Charset charset, int bomLengthBytes) {}
}
