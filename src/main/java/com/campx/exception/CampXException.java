package com.campx.exception;

import org.springframework.http.HttpStatus;

/**
 * Abstract base class for all custom domain and infrastructure exceptions in CampX.
 * Encapsulates the HTTP status code mapped to the REST response.
 */
public abstract class CampXException extends RuntimeException {

    private final HttpStatus status;

    protected CampXException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    protected CampXException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
