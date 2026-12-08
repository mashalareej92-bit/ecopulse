package com.ecopulse.app.ui.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.dto.ApiError;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UpdateSettingsRequest;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.StationSelection;
import com.ecopulse.app.ui.common.UiState;
import com.ecopulse.app.ui.home.HomeStationHint;
import com.google.gson.Gson;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Plain JVM tests: Settings validation, form, screen state, save errors and the Home hint. */
public class SettingsLogicTest {

    private static final StationDto STATION =
            new Gson().fromJson("{\"id\":3,\"name\":\"Lahore Station\"}", StationDto.class);
    private static final UiState<List<StationDto>> STATIONS = UiState.success(Collections.singletonList(STATION));
    private static final AppError NETWORK = new AppError(AppError.CODE_NETWORK, "No connection", 0, null);

    private static UserDto user(String extra) {
        return new Gson().fromJson("{\"id\":7,\"pm25Threshold\":55.5,\"pm10Threshold\":255.0,"
                + "\"waterAlertsEnabled\":true" + extra + "}", UserDto.class);
    }

    private static SettingsInputValidator.Result validate(String name, long station, String pm25, String pm10) {
        return SettingsInputValidator.validate(name, station, pm25, pm10, true);
    }

    private static SettingsInputValidator.Problem pm25Problem(String value) {
        return validate("", 3, value, "255").getErrors().get(SettingsInputValidator.FIELD_PM25);
    }

    // ---------- validation ----------

    @Test
    public void validForm_buildsTheRequest_trimmingTheName() {
        UpdateSettingsRequest r = SettingsInputValidator.validate("  Mashal ", 3, "55.5", "255", false).getRequest();
        assertEquals("Mashal", r.getDisplayName());
        assertEquals(3, r.getHomeStationId());
        assertEquals(55.5, r.getPm25Threshold(), 0);
        assertEquals(255, r.getPm10Threshold(), 0);
        assertFalse(r.isWaterAlertsEnabled());
    }

    @Test
    public void blankName_isSentAsNull() {
        assertNull(validate("   ", 3, "55.5", "255").getRequest().getDisplayName());
        assertNull(validate(null, 3, "55.5", "255").getRequest().getDisplayName());
    }

    @Test
    public void nameLength_2to60() {
        String sixty = String.join("", Collections.nCopies(60, "a"));
        assertTrue(validate("ab", 3, "1", "1").isValid());
        assertTrue(validate(sixty, 3, "1", "1").isValid());
        for (String bad : new String[]{"a", sixty + "a"}) {
            assertEquals(SettingsInputValidator.Problem.NAME_LENGTH,
                    validate(bad, 3, "1", "1").getErrors().get(SettingsInputValidator.FIELD_DISPLAY_NAME));
        }
    }

    @Test
    public void station_isRequired() {
        SettingsInputValidator.Result result = validate("", StationSelection.NONE, "55.5", "255");
        assertFalse(result.isValid());
        assertEquals(SettingsInputValidator.Problem.REQUIRED,
                result.getErrors().get(SettingsInputValidator.FIELD_HOME_STATION));
    }

    @Test
    public void threshold_limitsAreInclusive() {
        for (String ok : new String[]{"1", "1.0", "999", "999.0", "55.50", " 12.5 ", "7."}) {
            assertNull(ok, pm25Problem(ok));
        }
        for (String out : new String[]{"0", "0.9", "999.1", "1000", "-5"}) {
            assertEquals(out, SettingsInputValidator.Problem.OUT_OF_RANGE, pm25Problem(out));
        }
    }

    @Test
    public void threshold_otherProblems() {
        assertEquals(SettingsInputValidator.Problem.REQUIRED, pm25Problem(" "));
        for (String bad : new String[]{"abc", "1,5", "1e2", "NaN", "."}) {
            assertEquals(bad, SettingsInputValidator.Problem.NOT_A_NUMBER, pm25Problem(bad));
        }
        assertEquals(SettingsInputValidator.Problem.TOO_MANY_DECIMALS, pm25Problem("55.55"));
    }

    @Test
    public void everyBadFieldIsReported() {
        assertEquals(4, validate("a", StationSelection.NONE, "", "0").getErrors().size());
    }

    // ---------- form ----------

    @Test
    public void form_fromAProfileWithoutNameOrStation() {
        SettingsForm form = SettingsForm.from(user(""));
        assertEquals("", form.displayName);
        assertEquals(StationSelection.NONE, form.stationId);
        assertEquals("55.5", form.pm25);
        assertEquals("255", form.pm10);
        assertTrue(form.waterAlerts);
    }

    @Test
    public void form_fromASavedProfile() {
        SettingsForm form = SettingsForm.from(user(",\"displayName\":\"Mashal\",\"homeStation\":{\"id\":3}"));
        assertEquals("Mashal", form.displayName);
        assertEquals(3, form.stationId);
    }

    // ---------- screen state ----------

    @Test
    public void screen_loadsBothBeforeTheForm() {
        UiState<UserDto> ok = UiState.success(user(""));
        assertEquals(SettingsScreenState.View.LOADING,
                SettingsScreenState.of(UiState.loading(), STATIONS, false).view);
        assertEquals(SettingsScreenState.View.LOADING,
                SettingsScreenState.of(ok, UiState.loading(), false).view);
        assertEquals(SettingsScreenState.View.FORM, SettingsScreenState.of(ok, STATIONS, false).view);
    }

    @Test
    public void screen_eitherErrorIsShown() {
        SettingsScreenState a = SettingsScreenState.of(UiState.error(NETWORK), UiState.loading(), false);
        SettingsScreenState b = SettingsScreenState.of(UiState.success(user("")), UiState.error(NETWORK), false);
        for (SettingsScreenState s : new SettingsScreenState[]{a, b}) {
            assertEquals(SettingsScreenState.View.ERROR, s.view);
            assertEquals("No connection", s.errorText);
        }
    }

    @Test
    public void screen_noStations_andAFilledFormStays() {
        assertEquals(SettingsScreenState.View.NO_STATIONS, SettingsScreenState.of(UiState.success(user("")),
                UiState.success(Collections.<StationDto>emptyList()), false).view);
        assertEquals(SettingsScreenState.View.FORM,
                SettingsScreenState.of(UiState.error(NETWORK), STATIONS, true).view);
    }

    // ---------- save errors ----------

    private static AppError invalid(String field) {
        ApiError.FieldError fe = new Gson().fromJson(
                "{\"field\":\"" + field + "\",\"message\":\"bad value\"}", ApiError.FieldError.class);
        return new AppError("VALIDATION_FAILED", "Request has invalid fields", 400, Collections.singletonList(fe));
    }

    @Test
    public void saveError_fieldMessagesGoToTheirInputs_withoutASnackbar() {
        SettingsSaveError e = SettingsSaveError.of(invalid("pm25Threshold"));
        assertEquals("bad value", e.fieldMessages.get(SettingsInputValidator.FIELD_PM25));
        assertNull(e.snackbarText);
    }

    @Test
    public void saveError_unknownFieldOrNetwork_usesTheSnackbar() {
        assertEquals("Request has invalid fields", SettingsSaveError.of(invalid("somethingElse")).snackbarText);
        assertEquals("No connection", SettingsSaveError.of(NETWORK).snackbarText);
        assertTrue(SettingsSaveError.of(NETWORK).fieldMessages.isEmpty());
    }

    @Test
    public void saveError_unknownStation_marksTheStationInput() {
        SettingsSaveError e = SettingsSaveError.of(new AppError("NOT_FOUND", "Station 9 not found", 404, null));
        assertEquals("Station 9 not found", e.fieldMessages.get(SettingsInputValidator.FIELD_HOME_STATION));
        assertNull(e.snackbarText);
    }

    // ---------- Home hint ----------

    @Test
    public void hint_showsOnlyForAKnownProfileWithoutAStation() {
        assertEquals(Boolean.TRUE, HomeStationHint.visibility(UiState.success(user(""))));
        assertEquals(Boolean.FALSE,
                HomeStationHint.visibility(UiState.success(user(",\"homeStation\":{\"id\":3}"))));
        assertNull(HomeStationHint.visibility(null));
        assertNull(HomeStationHint.visibility(UiState.loading()));
        assertNull(HomeStationHint.visibility(UiState.error(NETWORK)));
    }
}
