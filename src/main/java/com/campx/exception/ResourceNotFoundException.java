package com.campx.exception;

import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends CampXException {
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
