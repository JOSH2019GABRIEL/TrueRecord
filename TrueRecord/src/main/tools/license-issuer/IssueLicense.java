/**
 * Standalone license-issuing tool. Deliberately has ZERO dependency on the
 * Spring Boot application or any third-party library - it only needs a JDK,
 * so it can run on an air-gapped "license issuing" machine that never talks
 * to the internet.
 *
 * <p>Usage:
 * <pre>
 *   javac IssueLicense.java
 *   java IssueLicense \
 *     --private-key keys/license-private.pem \
 *     --license-key RIQ-2026-0001 \
 *     --org-id 3f2a1b10-6e2e-4b8a-9a3d-111111111111 \
 *     --org-slug unicef-nigeria \
 *     --tier ENTERPRISE \
 *     --valid-days 365 \
 *     --max-users 50 \
 *     --max-records 5000000 \
 *     --connectors csv,xlsx,kobo,commcare \
 *     --features photo_matching,sso,ai_matching
 * </pre>
 *
 * <p>Prints two Base64 blobs (signedPayloadBase64, signatureBase64) that the
 * customer pastes into RecordIQ's "Apply License" screen, which POSTs them
 * verbatim to {@code POST /api/v1/organizations/{id}/license}.
 */
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class IssueLicense {

    public static void main(String[] args) throws Exception {
        Map<String, String> opts = parseArgs(args);

        require(opts, "private-key", "license-key", "org-id", "org-slug", "tier", "valid-days");

        String licenseKey = opts.get("license-key");
        String orgId = opts.get("org-id");
        String orgSlug = opts.get("org-slug");
        String tier = opts.get("tier").toUpperCase();
        int validDays = Integer.parseInt(opts.get("valid-days"));
        String maxUsers = opts.getOrDefault("max-users", null);
        String maxRecords = opts.getOrDefault("max-records", null);
        String machineFingerprint = opts.getOrDefault("machine-fingerprint", null);
        String connectors = opts.getOrDefault("connectors", "");
        String features = opts.getOrDefault("features", "");

        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(validDays, ChronoUnit.DAYS);

        String payloadJson = buildPayloadJson(licenseKey, orgId, orgSlug, tier, issuedAt, expiresAt,
                maxUsers, maxRecords, machineFingerprint, csvToJsonArray(connectors), csvToJsonArray(features));

        byte[] payloadBytes = payloadJson.getBytes(StandardCharsets.UTF_8);

        PrivateKey privateKey = loadPrivateKey(Path.of(opts.get("private-key")));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(payloadBytes);
        byte[] signatureBytes = signature.sign();

        String signedPayloadBase64 = Base64.getEncoder().encodeToString(payloadBytes);
        String signatureBase64 = Base64.getEncoder().encodeToString(signatureBytes);

        System.out.println("=== License payload (plaintext, for your records) ===");
        System.out.println(payloadJson);
        System.out.println();
        System.out.println("=== signedPayloadBase64 ===");
        System.out.println(signedPayloadBase64);
        System.out.println();
        System.out.println("=== signatureBase64 ===");
        System.out.println(signatureBase64);
    }

    private static String buildPayloadJson(String licenseKey, String orgId, String orgSlug, String tier,
                                            Instant issuedAt, Instant expiresAt, String maxUsers, String maxRecords,
                                            String machineFingerprint, String connectorsJsonArray, String featuresJsonArray) {
        StringBuilder sb = new StringBuilder("{");
        sb.append("\"licenseKey\":\"").append(escape(licenseKey)).append("\",");
        sb.append("\"organizationId\":\"").append(escape(orgId)).append("\",");
        sb.append("\"organizationSlug\":\"").append(escape(orgSlug)).append("\",");
        sb.append("\"tier\":\"").append(escape(tier)).append("\",");
        sb.append("\"issuedAt\":\"").append(issuedAt).append("\",");
        sb.append("\"expiresAt\":\"").append(expiresAt).append("\",");
        sb.append("\"maxUsers\":").append(maxUsers == null ? "null" : maxUsers).append(",");
        sb.append("\"maxRecords\":").append(maxRecords == null ? "null" : maxRecords).append(",");
        sb.append("\"machineFingerprint\":").append(machineFingerprint == null ? "null" : "\"" + escape(machineFingerprint) + "\"").append(",");
        sb.append("\"enabledConnectors\":").append(connectorsJsonArray).append(",");
        sb.append("\"enabledFeatures\":").append(featuresJsonArray);
        sb.append("}");
        return sb.toString();
    }

    private static String csvToJsonArray(String csv) {
        if (csv == null || csv.isBlank()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        String[] parts = csv.split(",");
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(",");
            sb.append("\"").append(escape(parts[i].trim())).append("\"");
        }
        return sb.append("]").toString();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static PrivateKey loadPrivateKey(Path path) throws Exception {
        String pem = Files.readString(path);
        String base64 = pem
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(base64);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].startsWith("--")) {
                String key = args[i].substring(2);
                String value = (i + 1 < args.length) ? args[i + 1] : "";
                map.put(key, value);
                i++;
            }
        }
        return map;
    }

    private static void require(Map<String, String> opts, String... keys) {
        for (String k : keys) {
            if (!opts.containsKey(k)) {
                System.err.println("Missing required argument: --" + k);
                System.err.println("Required: " + Arrays.toString(keys));
                System.exit(1);
            }
        }
        // sanity check org-id looks like a UUID (fails fast with a clear message rather than a cryptic 404 later)
        try {
            UUID.fromString(opts.get("org-id"));
        } catch (IllegalArgumentException e) {
            System.err.println("--org-id must be a UUID (the organization's id, not its slug)");
            System.exit(1);
        }
    }
}
