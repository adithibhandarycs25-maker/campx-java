package com.campx.exception;

import org.springframework.http.HttpStatus;

public class PayloadTooLargeException extends CampXException {
    public PayloadTooLargeException(String message) {
        super(HttpStatus.PAYLOAD_TOO_LARGE, message);
    }
}
