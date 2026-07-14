package com.recordiq.service.licensing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;

/**
 * Verifies the RSA signature over a license payload against RecordIQ's
 * public key. The corresponding private key never ships with the
 * application - it lives only with whoever issues licenses (see
 * {@code tools/license-issuer} in the repo root), which is what makes a
 * license file something a customer can hold and run offline without being
 * able to forge or extend it themselves.
 */
@Component
public class LicenseSignatureVerifier {

    private static final String ALGORITHM = "SHA256withRSA";
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(LicenseSignatureVerifier.class);

    private final PublicKey publicKey; // null if not yet provisioned (dev environments before keypair generation)

    public LicenseSignatureVerifier(@Value("${recordiq.licensing.public-key-path}") String publicKeyPath) {
        PublicKey loaded;
        try {
            loaded = loadPublicKey(publicKeyPath);
        } catch (Exception e) {
            log.warn("License public key not available at '{}' - license verification will reject all licenses "
                    + "until a keypair is generated (see tools/license-issuer/generate-keypair.sh). Cause: {}",
                    publicKeyPath, e.getMessage());
            loaded = null;
        }
        this.publicKey = loaded;
    }

    public boolean verify(byte[] payloadBytes, byte[] signatureBytes) {
        if (publicKey == null) {
            return false;
        }
        try {
            Signature sig = Signature.getInstance(ALGORITHM);
            sig.initVerify(publicKey);
            sig.update(payloadBytes);
            return sig.verify(signatureBytes);
        } catch (Exception e) {
            return false;
        }
    }

    private PublicKey loadPublicKey(String path) {
        try {
            Resource resource = new DefaultResourceLoader().getResource(path);
            String pem;
            try (InputStream is = resource.getInputStream()) {
                pem = new String(is.readAllBytes());
            }
            String base64 = pem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] der = Base64.getDecoder().decode(base64);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not load license public key from " + path
                            + ". Generate one with tools/license-issuer/generate-keypair.sh", e);
        }
    }
}
