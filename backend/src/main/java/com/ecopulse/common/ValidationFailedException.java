package com.ecopulse.common;

/**
 * A request is invalid in a way annotations cannot express (e.g. "stationId is required
 * because the user has no home station"). GlobalExceptionHandler maps it to
 * 400 VALIDATION_FAILED with one fieldErrors entry.
 */
public class ValidationFailedException extends RuntimeException {

    private final String field;
    private final String fieldMessage;

    public ValidationFailedException(String message, String field, String fieldMessage) {
        super(message);
        this.field = field;
        this.fieldMessage = fieldMessage;
    }

    public String getField() { return field; }
    public String getFieldMessage() { return fieldMessage; }
}
