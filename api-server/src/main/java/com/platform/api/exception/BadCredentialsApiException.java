package com.platform.api.exception;

import org.springframework.http.HttpStatus;

public class BadCredentialsApiException extends ApiException {
    public BadCredentialsApiException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Email or password is incorrect");
    }
}
