package com.recordiq.exception;

/** Thrown for connector configuration, connectivity, or credential problems. */
public class ConnectorException extends RuntimeException {
    public ConnectorException(String message) {
        super(message);
    }

    public ConnectorException(String message, Throwable cause) {
        super(message, cause);
    }
}