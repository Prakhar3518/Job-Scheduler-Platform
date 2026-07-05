package com.platform.api.exception;

import org.springframework.http.HttpStatus;

/** Base class for all application-thrown exceptions that should map to a
 *  specific HTTP status. Never let a raw RuntimeException reach the client —
 *  either it extends this, or GlobalExceptionHandler catches it as a 500
 *  and logs it as a bug to fix, not a design choice. */
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;

    public ApiException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() { return status; }
    public String getErrorCode() { return errorCode; }
}
