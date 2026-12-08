package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ApiError;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Where a failed save (U2) is shown: next to inputs, or in a Snackbar. Plain Java. */
public final class SettingsSaveError {

    private static final List<String> FIELDS = Arrays.asList(
            SettingsInputValidator.FIELD_DISPLAY_NAME, SettingsInputValidator.FIELD_HOME_STATION,
            SettingsInputValidator.FIELD_PM25, SettingsInputValidator.FIELD_PM10);

    /** Server messages by contract field name. */
    @NonNull public final Map<String, String> fieldMessages;
    /** Null when every problem is already shown next to its input. */
    @Nullable public final String snackbarText;

    private SettingsSaveError(@NonNull Map<String, String> fieldMessages, @Nullable String snackbarText) {
        this.fieldMessages = fieldMessages;
        this.snackbarText = snackbarText;
    }

    @NonNull
    public static SettingsSaveError of(@Nullable AppError error) {
        if (error == null) return new SettingsSaveError(Collections.emptyMap(), ErrorParser.MSG_UNKNOWN);

        Map<String, String> fields = new LinkedHashMap<>();
        boolean unplaced = false;
        for (ApiError.FieldError fe : error.getFieldErrors()) {
            if (FIELDS.contains(fe.getField())) {
                fields.put(fe.getField(), fe.getMessage());
            } else {
                unplaced = true;
            }
        }
        // 404 on U2 means the chosen station no longer exists.
        if (error.getHttpStatus() == 404) {
            fields.put(SettingsInputValidator.FIELD_HOME_STATION, error.getMessage());
        }
        boolean allShown = !fields.isEmpty() && !unplaced;
        return new SettingsSaveError(fields, allShown ? null : error.getMessage());
    }
}
