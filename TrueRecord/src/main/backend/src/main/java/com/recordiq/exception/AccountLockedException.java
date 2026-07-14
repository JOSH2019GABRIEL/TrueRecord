package com.recordiq.exception;

import org.springframework.http.HttpStatus;

public class AccountLockedException extends BusinessException {
    public AccountLockedException(String message) {
        super(HttpStatus.LOCKED, message);
    }
}
