package com.ecopulse.app.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.net.SocketTimeoutException;

import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.Test;
import retrofit2.Response;

/** Plain JVM test: ErrorParser uses no Android classes. */
public class ErrorParserTest {

    private static final MediaType JSON = MediaType.get("application/json");
    private static final MediaType HTML = MediaType.get("text/html");

    private static Response<Object> error(int code, String body, MediaType type) {
        return Response.error(code, ResponseBody.create(body, type));
    }

    @Test
    public void validation400_withFieldErrors_usesBackendCodeMessageAndFields() {
        String body = "{"
                + "\"timestamp\":\"2026-12-03T09:15:00Z\","
                + "\"status\":400,"
                + "\"error\":\"VALIDATION_FAILED\","
                + "\"message\":\"Request has invalid fields\","
                + "\"path\":\"/api/v1/users/me/settings\","
                + "\"fieldErrors\":[{\"field\":\"pm25Threshold\",\"message\":\"must be between 1 and 999\"}]"
                + "}";

        AppError e = ErrorParser.fromResponse(error(400, body, JSON));

        assertEquals("VALIDATION_FAILED", e.getCode());
        assertEquals("Request has invalid fields", e.getMessage());
        assertEquals(400, e.getHttpStatus());
        assertEquals(1, e.getFieldErrors().size());
        assertEquals("pm25Threshold", e.getFieldErrors().get(0).getField());
        assertEquals("must be between 1 and 999", e.getFieldMessage("pm25Threshold"));
        assertNull(e.getFieldMessage("displayName"));
    }

    @Test
    public void server500_withEmptyBody_fallsBackToFriendlyMessage() {
        AppError e = ErrorParser.fromResponse(error(500, "", JSON));

        assertEquals("HTTP_500", e.getCode());
        assertEquals(ErrorParser.MSG_SERVER, e.getMessage());
        assertEquals(500, e.getHttpStatus());
        assertTrue(e.getFieldErrors().isEmpty());
    }

    @Test
    public void nonJsonBody_doesNotThrow_andFallsBack() {
        AppError e = ErrorParser.fromResponse(
                error(502, "<html><body>Bad Gateway</body></html>", HTML));

        assertEquals("HTTP_502", e.getCode());
        assertEquals(ErrorParser.MSG_SERVER, e.getMessage());
        assertTrue(e.getFieldErrors().isEmpty());

        // Plain text that a lenient JSON reader might half-accept.
        AppError plain = ErrorParser.fromResponse(error(400, "Server exploded", HTML));
        assertEquals("HTTP_400", plain.getCode());
        assertEquals(ErrorParser.MSG_BAD_REQUEST, plain.getMessage());
    }

    @Test
    public void ioException_becomesNetworkError() {
        AppError e = ErrorParser.fromThrowable(new SocketTimeoutException("timeout"));

        assertEquals(AppError.CODE_NETWORK, e.getCode());
        assertEquals(ErrorParser.MSG_NETWORK, e.getMessage());
        assertEquals(0, e.getHttpStatus());
        assertTrue(e.isNetworkError());
    }
}
