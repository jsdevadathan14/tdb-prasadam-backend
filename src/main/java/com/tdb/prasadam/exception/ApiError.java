package com.tdb.prasadam.exception;

import java.time.Instant;
import java.util.List;

/**
 * The one JSON shape every error response uses (4xx and 5xx).
 * {@code fieldErrors} is always present: an empty list unless the request failed validation.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<FieldError> fieldErrors) {

    public record FieldError(String field, String message) {
    }
}
