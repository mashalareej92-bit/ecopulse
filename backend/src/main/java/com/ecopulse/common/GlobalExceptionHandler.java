package com.ecopulse.common;

import com.ecopulse.rainwater.WeatherUnavailableException;
import com.ecopulse.reports.UnsupportedFileTypeException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.ClassUtils;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The only place that turns exceptions into HTTP errors. Every response uses the
 * {@link ApiError} shape from docs/api-contract.md section 1.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    private static final String INVALID_FIELDS = "Request has invalid fields";

    // ---------- 400: identity ----------

    @ExceptionHandler(DeviceIdException.class)
    public ResponseEntity<ApiError> handleDeviceId(DeviceIdException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, ex.getCode(), ex.getMessage(), req);
    }

    // ---------- 400: validation ----------

    /** @Valid @RequestBody failed. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        List<ApiError.FieldError> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new ApiError.FieldError(f.getField(), f.getDefaultMessage()))
                .toList();
        return validationFailed(INVALID_FIELDS, fields, req);
    }

    /** Constraint annotations directly on controller parameters, e.g. @RequestParam @Min(1) int hours. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ApiError> handleMethodValidation(HandlerMethodValidationException ex, HttpServletRequest req) {
        List<ApiError.FieldError> fields = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors errors) {
                // An object parameter (e.g. a @Valid body) validated as part of the method: report its fields.
                errors.getFieldErrors().forEach(f ->
                        fields.add(new ApiError.FieldError(f.getField(), f.getDefaultMessage())));
            } else {
                String name = parameterName(result.getMethodParameter());
                result.getResolvableErrors().forEach(e ->
                        fields.add(new ApiError.FieldError(name, e.getDefaultMessage())));
            }
        }
        return validationFailed(INVALID_FIELDS, fields, req);
    }

    /** Same as above, but raised when a class is annotated @Validated (AOP-based method validation). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiError> handleConstraintViolation(ConstraintViolationException ex, HttpServletRequest req) {
        List<ApiError.FieldError> fields = ex.getConstraintViolations().stream()
                .map(v -> new ApiError.FieldError(lastNode(v), v.getMessage()))
                .toList();
        return validationFailed(INVALID_FIELDS, fields, req);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> handleMissingParam(MissingServletRequestParameterException ex, HttpServletRequest req) {
        return validationFailed("Required parameter '" + ex.getParameterName() + "' is missing",
                List.of(new ApiError.FieldError(ex.getParameterName(), "is required")), req);
    }

    /** e.g. ?hours=abc for an int parameter. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest req) {
        Class<?> type = ex.getRequiredType();
        String message = (type != null && Number.class.isAssignableFrom(ClassUtils.resolvePrimitiveIfNecessary(type)))
                ? "must be a number"
                : "has an invalid value";
        return validationFailed("Parameter '" + ex.getName() + "' has an invalid value",
                List.of(new ApiError.FieldError(ex.getName(), message)), req);
    }

    /** A multipart request without a required part (e.g. POST /reports without "data"). */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiError> handleMissingPart(MissingServletRequestPartException ex, HttpServletRequest req) {
        return validationFailed("Required part '" + ex.getRequestPartName() + "' is missing",
                List.of(new ApiError.FieldError(ex.getRequestPartName(), "is required")), req);
    }

    /** A rule checked in a service, e.g. Q1 without stationId when the user has no home station. */
    @ExceptionHandler(ValidationFailedException.class)
    public ResponseEntity<ApiError> handleValidationFailed(ValidationFailedException ex, HttpServletRequest req) {
        return validationFailed(ex.getMessage(),
                List.of(new ApiError.FieldError(ex.getField(), ex.getFieldMessage())), req);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "Request body is missing or malformed", req);
    }

    // ---------- 404 ----------

    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    public ResponseEntity<ApiError> handleNotFound(Exception ex, HttpServletRequest req) {
        String message = (ex instanceof NotFoundException) ? ex.getMessage() : "Resource not found";
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", message, req);
    }

    // ---------- 405 / 413 / 415 ----------

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiError> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", ex.getMessage(), req);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiError> handleTooLarge(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "Uploaded file is too large", req);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiError> handleMediaType(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        String sent = (ex.getContentType() == null) ? "none" : ex.getContentType().toString();
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE",
                "Content type '" + sent + "' is not supported", req);
    }

    /** M1 photo that is not really a JPEG or PNG (decided by its first bytes, not the declared type). */
    @ExceptionHandler(UnsupportedFileTypeException.class)
    public ResponseEntity<ApiError> handleFileType(UnsupportedFileTypeException ex, HttpServletRequest req) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FILE_TYPE", ex.getMessage(), req);
    }

    // ---------- 503 ----------

    /** Open-Meteo failed and no forecast is cached for that place (R1). */
    @ExceptionHandler(WeatherUnavailableException.class)
    public ResponseEntity<ApiError> handleWeatherUnavailable(WeatherUnavailableException ex, HttpServletRequest req) {
        return build(HttpStatus.SERVICE_UNAVAILABLE, "WEATHER_UNAVAILABLE", ex.getMessage(), req);
    }

    // ---------- 500 ----------

    // Safety net: log the real cause, but never show internals to the client.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unexpected error on {}", req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong", req);
    }

    // ---------- helpers ----------

    private ResponseEntity<ApiError> build(HttpStatus status, String code, String message, HttpServletRequest req) {
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), code, message, req.getRequestURI()));
    }

    private ResponseEntity<ApiError> validationFailed(String message, List<ApiError.FieldError> fields,
                                                      HttpServletRequest req) {
        ApiError body = new ApiError(Instant.now(), HttpStatus.BAD_REQUEST.value(), VALIDATION_FAILED,
                message, req.getRequestURI(), fields);
        return ResponseEntity.badRequest().body(body);
    }

    /** The name the client used: @RequestParam("x") / @PathVariable("x") if given, else the Java name. */
    private static String parameterName(MethodParameter p) {
        RequestParam rp = p.getParameterAnnotation(RequestParam.class);
        if (rp != null && !rp.name().isEmpty()) {
            return rp.name();
        }
        PathVariable pv = p.getParameterAnnotation(PathVariable.class);
        if (pv != null && !pv.name().isEmpty()) {
            return pv.name();
        }
        return p.getParameterName();
    }

    /** "probe.hours" -> "hours". */
    private static String lastNode(ConstraintViolation<?> v) {
        String name = null;
        for (Path.Node node : v.getPropertyPath()) {
            name = node.getName();
        }
        return name;
    }
}
