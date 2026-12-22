package com.tdb.prasadam.exception;

/** A rule Bean Validation cannot express failed for one request field: mapped to 400 with that field's error. */
public class InvalidFieldException extends RuntimeException {

    private final String field;

    public InvalidFieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
