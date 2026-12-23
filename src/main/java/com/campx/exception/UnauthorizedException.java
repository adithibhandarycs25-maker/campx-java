package com.campx.exception;

import org.springframework.http.HttpStatus;

public class UnauthorizedException extends CampXException {
    public UnauthorizedException(String message) {
        super(HttpStatus.UNAUTHORIZED, message);
    }
}
