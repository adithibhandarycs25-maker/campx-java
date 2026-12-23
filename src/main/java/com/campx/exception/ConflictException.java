package com.campx.exception;

import org.springframework.http.HttpStatus;

public class ConflictException extends CampXException {
    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
