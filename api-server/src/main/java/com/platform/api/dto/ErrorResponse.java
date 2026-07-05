package com.platform.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/** Structured error body returned by GlobalExceptionHandler for every
 *  non-2xx response. `fieldErrors` is only populated for validation
 *  failures (400s from @Valid) — keeping the shape consistent either way
 *  means frontend error handling never has to branch on error type. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        Instant timestamp,
        int status,
        String errorCode,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
    public static ErrorResponse of(int status, String errorCode, String message, String path) {
        return new ErrorResponse(Instant.now(), status, errorCode, message, path, null);
    }

    public static ErrorResponse validation(String message, String path, Map<String, String> fieldErrors) {
        return new ErrorResponse(Instant.now(), 400, "VALIDATION_FAILED", message, path, fieldErrors);
    }
}
