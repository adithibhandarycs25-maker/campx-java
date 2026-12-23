package com.campx.exception;

import org.springframework.http.HttpStatus;

public class UnsupportedMediaException extends CampXException {
    public UnsupportedMediaException(String message) {
        super(HttpStatus.UNSUPPORTED_MEDIA_TYPE, message);
    }
}
