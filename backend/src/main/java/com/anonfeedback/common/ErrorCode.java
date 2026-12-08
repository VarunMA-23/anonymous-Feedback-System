package com.anonfeedback.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
    INVALID_ADMIN_TOKEN(HttpStatus.UNAUTHORIZED),
    FORM_NOT_FOUND(HttpStatus.NOT_FOUND),
    FORM_CLOSED(HttpStatus.CONFLICT),
    RESPONSE_LIMIT_REACHED(HttpStatus.CONFLICT),
    ALREADY_SUBMITTED(HttpStatus.CONFLICT),
    PAYLOAD_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

    private final HttpStatus status;

    ErrorCode(HttpStatus status) {
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
