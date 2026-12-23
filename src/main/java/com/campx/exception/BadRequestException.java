package com.campx.exception;

import org.springframework.http.HttpStatus;

public class BadRequestException extends CampXException {
    public BadRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
