package com.securebank.exception;

import org.springframework.http.HttpStatus;

public class FraudDetectedException extends ApiException {
    public FraudDetectedException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "BLOCKED_BY_RULE", message);
    }
}
