package com.ecopulse.app.network;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.ApiError;

import java.util.Collections;
import java.util.List;

/**
 * A failure in a form the UI can show directly. Built by ErrorParser.
 * code is the backend "error" value (e.g. VALIDATION_FAILED) or one of the local codes below.
 */
public class AppError {

    /** No connection, timeout, server not running. */
    public static final String CODE_NETWORK = "NETWORK_ERROR";
    /** Something unexpected on the app side (e.g. a success body that could not be read). */
    public static final String CODE_UNKNOWN = "UNKNOWN_ERROR";
    /** Prefix used when the server sent no usable error body: "HTTP_500", "HTTP_404", ... */
    public static final String CODE_HTTP_PREFIX = "HTTP_";

    private final String code;
    private final String message;
    private final int httpStatus;
    private final List<ApiError.FieldError> fieldErrors;

    public AppError(@NonNull String code, @NonNull String message, int httpStatus,
                    @Nullable List<ApiError.FieldError> fieldErrors) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
        this.fieldErrors = fieldErrors == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(fieldErrors);
    }

    @NonNull public String getCode() { return code; }
    /** Human-readable text, safe to show in a Snackbar. */
    @NonNull public String getMessage() { return message; }
    /** HTTP status, or 0 when the request never got a response. */
    public int getHttpStatus() { return httpStatus; }
    @NonNull public List<ApiError.FieldError> getFieldErrors() { return fieldErrors; }

    public boolean isNetworkError() { return CODE_NETWORK.equals(code); }

    /** Message for one input field, or null if that field is fine. Used to highlight form fields. */
    @Nullable
    public String getFieldMessage(@NonNull String field) {
        for (ApiError.FieldError fe : fieldErrors) {
            if (field.equals(fe.getField())) return fe.getMessage();
        }
        return null;
    }
}
