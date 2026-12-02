package com.ecopulse.app.network;

import androidx.annotation.NonNull;

import com.ecopulse.app.network.dto.ApiError;
import com.google.gson.Gson;

import java.io.IOException;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Response;

/**
 * Turns failed calls into AppError. Plain Java (no Android classes) so it can be unit-tested.
 * Never throws: empty, non-JSON or partial bodies fall back to a message based on the status code.
 */
public final class ErrorParser {

    public static final String MSG_NETWORK =
            "Cannot reach the server. Check Wi-Fi and that the backend is running.";
    public static final String MSG_UNKNOWN = "Something unexpected happened. Please try again.";
    static final String MSG_BAD_REQUEST = "Some of the information sent was not valid.";
    static final String MSG_NOT_FOUND = "The requested item was not found.";
    static final String MSG_UNAVAILABLE =
            "The service is temporarily unavailable. Please try again later.";
    static final String MSG_SERVER = "Something went wrong on the server. Please try again.";

    /** Contract error codes are UPPER_SNAKE_CASE; anything else (e.g. a Spring default "Not Found") is ignored. */
    private static final Pattern ERROR_CODE = Pattern.compile("[A-Z][A-Z0-9_]*");

    private static final Gson GSON = new Gson();

    private ErrorParser() { }

    /** For a Response whose code is not 2xx. */
    @NonNull
    public static AppError fromResponse(@NonNull Response<?> response) {
        int status = response.code();
        ApiError body = readBody(response.errorBody());

        String code = AppError.CODE_HTTP_PREFIX + status;
        String message = fallbackMessage(status);
        if (body == null) {
            return new AppError(code, message, status, null);
        }
        if (body.getError() != null && ERROR_CODE.matcher(body.getError()).matches()) {
            code = body.getError();
        }
        if (body.getMessage() != null && !body.getMessage().trim().isEmpty()) {
            message = body.getMessage();
        }
        return new AppError(code, message, status, body.getFieldErrors());
    }

    /** For Callback.onFailure: IOException means no network / timeout; anything else is unexpected. */
    @NonNull
    public static AppError fromThrowable(@NonNull Throwable t) {
        if (t instanceof IOException) {
            return new AppError(AppError.CODE_NETWORK, MSG_NETWORK, 0, null);
        }
        return new AppError(AppError.CODE_UNKNOWN, MSG_UNKNOWN, 0, null);
    }

    private static ApiError readBody(ResponseBody errorBody) {
        if (errorBody == null) return null;
        try {
            String raw = errorBody.string();
            if (raw.trim().isEmpty()) return null;
            return GSON.fromJson(raw, ApiError.class);
        } catch (IOException | RuntimeException e) {
            // Unreadable stream, HTML page, plain text, JSON of the wrong shape: use the fallback.
            return null;
        } finally {
            errorBody.close();
        }
    }

    static String fallbackMessage(int status) {
        if (status == 404) return MSG_NOT_FOUND;
        if (status == 503) return MSG_UNAVAILABLE;
        if (status >= 500) return MSG_SERVER;
        if (status >= 400) return MSG_BAD_REQUEST;
        return MSG_UNKNOWN;
    }
}
