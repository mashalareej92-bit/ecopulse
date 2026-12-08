package com.ecopulse.app.ui.plantation;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.PlantationLogRequest;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Client-side checks of the P3 body, with the limits of docs/api-contract.md section 4. Plain Java. */
public final class LogInputValidator {

    /** Contract field names, so client and server errors land on the same inputs. */
    public static final String FIELD_TREE_COUNT = "treeCount";
    public static final String FIELD_LOCATION = "locationName";
    public static final String FIELD_PLANTED_ON = "plantedOn";
    public static final String FIELD_NOTES = "notes";

    static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);
    private static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,9}");

    public enum Problem { REQUIRED, NOT_A_WHOLE_NUMBER, OUT_OF_RANGE, LENGTH, IN_FUTURE, TOO_EARLY }

    /** Either errors (by field), or the request to send. */
    public static final class Result {
        private final Map<String, Problem> errors;
        @Nullable private final PlantationLogRequest request;

        private Result(Map<String, Problem> errors, @Nullable PlantationLogRequest request) {
            this.errors = errors;
            this.request = request;
        }

        public boolean isValid() { return request != null; }
        @NonNull public Map<String, Problem> getErrors() { return errors; }
        @Nullable public PlantationLogRequest getRequest() { return request; }
    }

    private LogInputValidator() { }

    /** @param today the date in Pakistan, as the backend judges "not in the future" */
    @NonNull
    public static Result validate(long speciesId, @Nullable String treeCount, @Nullable String location,
                                  @Nullable LocalDate plantedOn, @Nullable String notes, @NonNull LocalDate today) {
        Map<String, Problem> errors = new LinkedHashMap<>();

        String count = treeCount == null ? "" : treeCount.trim();
        int trees = 0;
        if (count.isEmpty()) {
            errors.put(FIELD_TREE_COUNT, Problem.REQUIRED);
        } else if (!WHOLE_NUMBER.matcher(count).matches()) {
            errors.put(FIELD_TREE_COUNT, Problem.NOT_A_WHOLE_NUMBER);
        } else {
            trees = Integer.parseInt(count);
            if (trees < 1 || trees > 10000) errors.put(FIELD_TREE_COUNT, Problem.OUT_OF_RANGE);
        }

        String place = location == null ? "" : location.trim();
        if (place.isEmpty()) errors.put(FIELD_LOCATION, Problem.REQUIRED);
        else if (place.length() < 2 || place.length() > 120) errors.put(FIELD_LOCATION, Problem.LENGTH);

        if (plantedOn == null) errors.put(FIELD_PLANTED_ON, Problem.REQUIRED);
        else if (plantedOn.isAfter(today)) errors.put(FIELD_PLANTED_ON, Problem.IN_FUTURE);
        else if (plantedOn.isBefore(EARLIEST)) errors.put(FIELD_PLANTED_ON, Problem.TOO_EARLY);

        String note = notes == null ? "" : notes.trim();
        if (note.length() > 500) errors.put(FIELD_NOTES, Problem.LENGTH);

        if (!errors.isEmpty()) return new Result(Collections.unmodifiableMap(errors), null);
        return new Result(Collections.emptyMap(), new PlantationLogRequest(speciesId, trees, place,
                plantedOn.toString(), note.isEmpty() ? null : note));
    }
}
