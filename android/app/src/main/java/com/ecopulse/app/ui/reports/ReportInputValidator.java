package com.ecopulse.app.ui.reports;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.CreateReportRequest;
import com.ecopulse.app.ui.common.ReportCategoryLabels;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Checks the new-report form before M1 is called, with the contract's rules (section 4).
 * Plain Java, so it is unit-tested on the JVM. Field keys are the contract field names, so client
 * and server errors land on the same input. The description is trimmed before it is checked and sent.
 */
public final class ReportInputValidator {

    public static final String FIELD_CATEGORY = "category";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_LATITUDE = "latitude";
    public static final String FIELD_LONGITUDE = "longitude";

    public static final int MIN_DESCRIPTION = 10;
    public static final int MAX_DESCRIPTION = 1000;

    /** What is wrong with one field; the screen turns it into a string resource. */
    public enum Problem { REQUIRED, NOT_A_NUMBER, OUT_OF_RANGE, TOO_SHORT, TOO_LONG }

    private ReportInputValidator() { }

    @NonNull
    public static Result validate(@Nullable String category, @Nullable String description,
                                  @Nullable String latitude, @Nullable String longitude) {
        Map<String, Problem> errors = new LinkedHashMap<>();

        if (category == null || category.trim().isEmpty()) {
            errors.put(FIELD_CATEGORY, Problem.REQUIRED);
        } else if (ReportCategoryLabels.indexOf(category) < 0) {
            errors.put(FIELD_CATEGORY, Problem.OUT_OF_RANGE);
        }

        String text = description == null ? "" : description.trim();
        if (text.isEmpty()) {
            errors.put(FIELD_DESCRIPTION, Problem.REQUIRED);
        } else if (text.length() < MIN_DESCRIPTION) {
            errors.put(FIELD_DESCRIPTION, Problem.TOO_SHORT);
        } else if (text.length() > MAX_DESCRIPTION) {
            errors.put(FIELD_DESCRIPTION, Problem.TOO_LONG);
        }

        Double lat = number(latitude, -90, 90, FIELD_LATITUDE, errors);
        Double lon = number(longitude, -180, 180, FIELD_LONGITUDE, errors);

        if (!errors.isEmpty()) return new Result(errors, null);
        return new Result(errors, new CreateReportRequest(category, text, lat, lon));
    }

    /** Same parsing as the rainwater form: trimmed, decimal comma accepted, NaN/Infinity rejected. */
    @Nullable
    private static Double number(@Nullable String raw, double min, double max, String field,
                                 Map<String, Problem> errors) {
        if (raw == null || raw.trim().isEmpty()) {
            errors.put(field, Problem.REQUIRED);
            return null;
        }
        double value;
        try {
            value = Double.parseDouble(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            errors.put(field, Problem.NOT_A_NUMBER);
            return null;
        }
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            errors.put(field, Problem.NOT_A_NUMBER);
            return null;
        }
        if (value < min || value > max) {
            errors.put(field, Problem.OUT_OF_RANGE);
            return null;
        }
        return value;
    }

    /** Field problems (empty when valid) and, when valid, the request to send. */
    public static final class Result {
        private final Map<String, Problem> errors;
        @Nullable private final CreateReportRequest request;

        Result(Map<String, Problem> errors, @Nullable CreateReportRequest request) {
            this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
            this.request = request;
        }

        public boolean isValid() { return errors.isEmpty(); }
        @NonNull public Map<String, Problem> getErrors() { return errors; }
        @Nullable public Problem getProblem(@NonNull String field) { return errors.get(field); }
        /** Non-null exactly when isValid(). */
        @Nullable public CreateReportRequest getRequest() { return request; }
    }
}
