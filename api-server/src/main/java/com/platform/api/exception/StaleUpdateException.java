package com.platform.api.exception;

import org.springframework.http.HttpStatus;

/** Thrown when a client's submitted `version` doesn't match the current row
 *  — maps to 409 Conflict, distinct from generic 500s so the frontend can
 *  specifically prompt "someone else changed this, reload and retry"
 *  rather than showing a generic error toast. */
public class StaleUpdateException extends ApiException {
    public StaleUpdateException(String resource) {
        super(HttpStatus.CONFLICT, "STALE_VERSION",
                resource + " was modified by someone else. Please reload and try again.");
    }
}
