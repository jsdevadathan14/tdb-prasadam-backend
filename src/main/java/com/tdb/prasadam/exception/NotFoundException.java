package com.tdb.prasadam.exception;

/** A referenced resource does not exist: mapped to 404. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
