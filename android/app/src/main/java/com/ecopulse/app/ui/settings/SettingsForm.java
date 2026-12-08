package com.ecopulse.app.ui.settings;

import androidx.annotation.NonNull;

import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.StationSelection;

import java.math.BigDecimal;

/** The Settings inputs as typed. Lives in the ViewModel, so a rotation keeps unsaved edits. Plain Java. */
public final class SettingsForm {

    @NonNull public String displayName = "";
    public long stationId = StationSelection.NONE;
    @NonNull public String pm25 = "";
    @NonNull public String pm10 = "";
    public boolean waterAlerts;

    /** The saved profile (U1 / U2) as form values. */
    @NonNull
    public static SettingsForm from(@NonNull UserDto user) {
        SettingsForm form = new SettingsForm();
        form.displayName = user.getDisplayName() == null ? "" : user.getDisplayName();
        form.stationId = user.getHomeStation() == null ? StationSelection.NONE : user.getHomeStation().getId();
        form.pm25 = number(user.getPm25Threshold());
        form.pm10 = number(user.getPm10Threshold());
        form.waterAlerts = user.isWaterAlertsEnabled();
        return form;
    }

    /** 255.0 -> "255", 55.5 -> "55.5": always a decimal point, which the validator expects. */
    static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
