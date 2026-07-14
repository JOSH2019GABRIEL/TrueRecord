package com.recordiq.service.licensing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

/** Deterministic JSON (de)serialization for {@link LicensePayload}, shared by issuer and verifier. */
@Component
public class LicenseCodec {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    public byte[] toCanonicalBytes(LicensePayload payload) {
        try {
            return mapper.writeValueAsBytes(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize license payload", e);
        }
    }

    public LicensePayload fromBytes(byte[] bytes) {
        try {
            return mapper.readValue(bytes, LicensePayload.class);
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed license payload", e);
        }
    }
}
