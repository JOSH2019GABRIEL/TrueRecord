package com.recordiq.exception;

import org.springframework.http.HttpStatus;

/** Thrown when there is no valid, active license for the current tenant/action (expired, revoked, over limit, bad signature, fingerprint mismatch). */
public class LicenseException extends BusinessException {
    public LicenseException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, message);
    }
}
