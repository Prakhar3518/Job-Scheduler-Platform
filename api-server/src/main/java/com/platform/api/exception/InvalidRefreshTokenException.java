package com.platform.api.exception;

import org.springframework.http.HttpStatus;

public class InvalidRefreshTokenException extends ApiException {
    public InvalidRefreshTokenException(String reason) {
        super(HttpStatus.UNAUTHORIZED, "INVALID_REFRESH_TOKEN", reason);
    }
}
