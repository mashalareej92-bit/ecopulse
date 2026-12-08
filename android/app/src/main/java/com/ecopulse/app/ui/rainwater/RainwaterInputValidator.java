package com.ecopulse.app.ui.rainwater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.RainwaterRequest;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the rainwater form before R1 is called, with the same ranges as the contract (section 4).
 * Plain Java, so it is unit-tested on the JVM. Field keys are the contract field names, so client
 * and server errors land on the same input.
 */
public final class RainwaterInputValidator {

    public static final String FIELD_ROOF_AREA = "roofAreaM2";
    public static final String FIELD_ROOF_TYPE = "roofType";
    public static final String FIELD_LATITUDE = "latitude";
    public static final String FIELD_LONGITUDE = "longitude";
    public static final String FIELD_MANUAL_RAINFALL = "manualRainfallMm";

    public static final double MIN_ROOF_AREA = 1;
    public static final double MAX_ROOF_AREA = 5000;
    public static final double MAX_MANUAL_RAINFALL = 1000;
    /** The screen always asks for a 7-day forecast. */
    public static final int FORECAST_DAYS = 7;

    /** Contract roofType values, in the order of R.array.rainwater_roof_type_labels. */
    public static final List<String> ROOF_TYPES =
            Collections.unmodifiableList(Arrays.asList("CONCRETE", "METAL", "TILE", "OTHER"));

    /** What is wrong with one field; the screen turns it into a string resource. */
    public enum Problem { REQUIRED, NOT_A_NUMBER, OUT_OF_RANGE }

    private RainwaterInputValidator() { }

    /** manualRainfall is only checked (and sent) when manual is true. */
    @NonNull
    public static Result validate(@Nullable String roofArea, @Nullable String roofType,
                                  @Nullable String latitude, @Nullable String longitude,
                                  boolean manual, @Nullable String manualRainfall) {
        Map<String, Problem> errors = new LinkedHashMap<>();

        Double area = number(roofArea, MIN_ROOF_AREA, MAX_ROOF_AREA, FIELD_ROOF_AREA, errors);

        if (roofType == null || roofType.trim().isEmpty()) {
            errors.put(FIELD_ROOF_TYPE, Problem.REQUIRED);
        } else if (!ROOF_TYPES.contains(roofType)) {
            errors.put(FIELD_ROOF_TYPE, Problem.OUT_OF_RANGE);
        }

        Double lat = number(latitude, -90, 90, FIELD_LATITUDE, errors);
        Double lon = number(longitude, -180, 180, FIELD_LONGITUDE, errors);
        Double rain = manual
                ? number(manualRainfall, 0, MAX_MANUAL_RAINFALL, FIELD_MANUAL_RAINFALL, errors)
                : null;

        if (!errors.isEmpty()) {
            return new Result(errors, null);
        }
        RainwaterRequest request = new RainwaterRequest(area, roofType, lat, lon,
                manual ? null : FORECAST_DAYS, manual ? rain : null);
        return new Result(errors, request);
    }

    /** Parses and range-checks one number (inclusive); records a Problem and returns null if invalid. */
    @Nullable
    private static Double number(@Nullable String raw, double min, double max, String field,
                                 Map<String, Problem> errors) {
        if (raw == null || raw.trim().isEmpty()) {
            errors.put(field, Problem.REQUIRED);
            return null;
        }
        double value;
        try {
            // Some keyboards type a decimal comma.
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
        @Nullable private final RainwaterRequest request;

        Result(Map<String, Problem> errors, @Nullable RainwaterRequest request) {
            this.errors = Collections.unmodifiableMap(new LinkedHashMap<>(errors));
            this.request = request;
        }

        public boolean isValid() { return errors.isEmpty(); }
        @NonNull public Map<String, Problem> getErrors() { return errors; }
        @Nullable public Problem getProblem(@NonNull String field) { return errors.get(field); }
        /** Non-null exactly when isValid(). */
        @Nullable public RainwaterRequest getRequest() { return request; }
    }
}
