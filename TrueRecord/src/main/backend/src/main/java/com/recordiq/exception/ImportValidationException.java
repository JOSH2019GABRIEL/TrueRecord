package com.recordiq.exception;

import org.springframework.http.HttpStatus;

public class ImportValidationException extends BusinessException {
    public ImportValidationException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
