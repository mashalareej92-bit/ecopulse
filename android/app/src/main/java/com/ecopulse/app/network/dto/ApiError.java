package com.ecopulse.app.network.dto;

import java.util.Collections;
import java.util.List;

/** Contract section 1, error body produced by the backend's GlobalExceptionHandler. */
public class ApiError {

    private String timestamp;
    private int status;
    /** Machine code, e.g. "VALIDATION_FAILED", "MISSING_DEVICE_ID". */
    private String error;
    private String message;
    private String path;
    private List<FieldError> fieldErrors;

    public String getTimestamp() { return timestamp; }
    public int getStatus() { return status; }
    public String getError() { return error; }
    public String getMessage() { return message; }
    public String getPath() { return path; }

    /** Never null: an empty list when absent. */
    public List<FieldError> getFieldErrors() {
        return fieldErrors == null ? Collections.emptyList() : fieldErrors;
    }

    /** One entry of fieldErrors: the invalid input and why. */
    public static class FieldError {
        private String field;
        private String message;

        public FieldError() { }

        public FieldError(String field, String message) {
            this.field = field;
            this.message = message;
        }

        public String getField() { return field; }
        public String getMessage() { return message; }
    }
}
