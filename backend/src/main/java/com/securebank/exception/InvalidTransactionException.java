package com.securebank.exception;

import org.springframework.http.HttpStatus;

public class InvalidTransactionException extends ApiException {
    public InvalidTransactionException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_TRANSACTION", message);
    }
}
