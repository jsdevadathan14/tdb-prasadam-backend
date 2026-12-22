package com.tdb.prasadam.exception;

/** The request clashes with the current state (duplicate, overlap, wrong status): mapped to 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
