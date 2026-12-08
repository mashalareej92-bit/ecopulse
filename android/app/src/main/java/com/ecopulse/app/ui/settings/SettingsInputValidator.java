package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.UpdateSettingsRequest;
import com.ecopulse.app.ui.common.StationSelection;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Client-side checks of the U2 body, with the limits of docs/api-contract.md section 4. Plain Java. */
public final class SettingsInputValidator {

    /** Contract field names, so client and server errors land on the same inputs. */
    public static final String FIELD_DISPLAY_NAME = "displayName";
    public static final String FIELD_HOME_STATION = "homeStationId";
    public static final String FIELD_PM25 = "pm25Threshold";
    public static final String FIELD_PM10 = "pm10Threshold";

    private static final int NAME_MIN = 2;
    private static final int NAME_MAX = 60;
    private static final BigDecimal THRESHOLD_MIN = BigDecimal.ONE;
    private static final BigDecimal THRESHOLD_MAX = new BigDecimal("999");
    private static final Pattern NUMBER = Pattern.compile("-?(\\d+(\\.\\d*)?|\\.\\d+)");

    public enum Problem { REQUIRED, NOT_A_NUMBER, OUT_OF_RANGE, TOO_MANY_DECIMALS, NAME_LENGTH }

    /** Either errors (by field), or the request to send. */
    public static final class Result {
        private final Map<String, Problem> errors;
        @Nullable private final UpdateSettingsRequest request;

        private Result(Map<String, Problem> errors, @Nullable UpdateSettingsRequest request) {
            this.errors = errors;
            this.request = request;
        }

        public boolean isValid() { return request != null; }
        @NonNull public Map<String, Problem> getErrors() { return errors; }
        @Nullable public UpdateSettingsRequest getRequest() { return request; }
    }

    private SettingsInputValidator() { }

    @NonNull
    public static Result validate(@Nullable String displayName, long stationId, @Nullable String pm25,
                                  @Nullable String pm10, boolean waterAlerts) {
        Map<String, Problem> errors = new LinkedHashMap<>();

        // The name is optional: blank is sent as null (the backend rejects an empty string).
        String name = displayName == null ? "" : displayName.trim();
        if (!name.isEmpty() && (name.length() < NAME_MIN || name.length() > NAME_MAX)) {
            errors.put(FIELD_DISPLAY_NAME, Problem.NAME_LENGTH);
        }
        if (stationId == StationSelection.NONE) errors.put(FIELD_HOME_STATION, Problem.REQUIRED);
        BigDecimal pm25Value = threshold(pm25, FIELD_PM25, errors);
        BigDecimal pm10Value = threshold(pm10, FIELD_PM10, errors);

        if (!errors.isEmpty()) return new Result(Collections.unmodifiableMap(errors), null);
        return new Result(Collections.emptyMap(), new UpdateSettingsRequest(name.isEmpty() ? null : name,
                stationId, pm25Value.doubleValue(), pm10Value.doubleValue(), waterAlerts));
    }

    /** A threshold from 1 to 999 with at most one decimal, or null after recording why not. */
    @Nullable
    private static BigDecimal threshold(@Nullable String text, String field, Map<String, Problem> errors) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            errors.put(field, Problem.REQUIRED);
        } else if (!NUMBER.matcher(value).matches()) {
            errors.put(field, Problem.NOT_A_NUMBER);
        } else {
            BigDecimal number = new BigDecimal(value);
            if (number.compareTo(THRESHOLD_MIN) < 0 || number.compareTo(THRESHOLD_MAX) > 0) {
                errors.put(field, Problem.OUT_OF_RANGE);
            } else if (number.stripTrailingZeros().scale() > 1) {
                errors.put(field, Problem.TOO_MANY_DECIMALS);
            } else {
                return number;
            }
        }
        return null;
    }
}
