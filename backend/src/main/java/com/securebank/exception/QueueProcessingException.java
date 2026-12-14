package com.securebank.exception;

import org.springframework.http.HttpStatus;

public class QueueProcessingException extends ApiException {
    public QueueProcessingException(String message) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, "QUEUE_PROCESSING", message);
    }
}
