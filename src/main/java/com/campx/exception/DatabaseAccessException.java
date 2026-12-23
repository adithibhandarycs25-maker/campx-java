package com.campx.exception;

import org.springframework.http.HttpStatus;

public class DatabaseAccessException extends CampXException {
    public DatabaseAccessException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message);
    }

    public DatabaseAccessException(String message, Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, cause);
    }
}
