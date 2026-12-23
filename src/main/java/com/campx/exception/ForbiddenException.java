package com.campx.exception;

import org.springframework.http.HttpStatus;

public class ForbiddenException extends CampXException {
    public ForbiddenException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
