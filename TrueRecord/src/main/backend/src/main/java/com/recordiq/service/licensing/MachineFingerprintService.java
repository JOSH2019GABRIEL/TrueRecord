package com.recordiq.service.licensing;

import org.springframework.stereotype.Service;

import java.net.NetworkInterface;
import java.security.MessageDigest;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.TreeSet;

/**
 * Computes a stable fingerprint of the current host, used to bind on-premise
 * licenses to a specific machine (Spec Section 6.3 / 10: "signed licenses...
 * bound to machine fingerprint for on-prem deployments, preventing
 * unauthorized redistribution").
 * <p>
 * The fingerprint is deliberately based on hardware-ish identifiers (MAC
 * addresses) rather than hostname/IP, which change too easily. It is NOT
 * cryptographically secure against a determined attacker with root on the
 * box - it raises the bar against casual license-file copying, which is its
 * actual purpose.
 */
@Service
public class MachineFingerprintService {

    public String currentFingerprint() {
        try {
            TreeSet<String> macs = new TreeSet<>();
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();
                byte[] mac = ni.getHardwareAddress();
                if (mac != null && mac.length > 0 && !ni.isLoopback()) {
                    macs.add(HexFormat.of().formatHex(mac));
                }
            }
            if (macs.isEmpty()) {
                return "UNKNOWN-" + System.getProperty("os.name", "host");
            }
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(String.join(",", macs).getBytes());
            return HexFormat.of().formatHex(digest.digest()).substring(0, 32);
        } catch (Exception e) {
            return "UNKNOWN-fingerprint-unavailable";
        }
    }

    public boolean matches(String expectedFingerprint) {
        if (expectedFingerprint == null || expectedFingerprint.isBlank()) {
            return true; // no fingerprint required (SaaS / non-fingerprinted license)
        }
        return expectedFingerprint.equals(currentFingerprint());
    }
}
