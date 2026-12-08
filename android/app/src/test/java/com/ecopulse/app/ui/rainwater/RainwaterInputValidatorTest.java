package com.ecopulse.app.ui.rainwater;

import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.FIELD_LATITUDE;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.FIELD_LONGITUDE;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.FIELD_MANUAL_RAINFALL;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.FIELD_ROOF_AREA;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.FIELD_ROOF_TYPE;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.Problem.NOT_A_NUMBER;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.Problem.OUT_OF_RANGE;
import static com.ecopulse.app.ui.rainwater.RainwaterInputValidator.Problem.REQUIRED;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.RainwaterRequest;
import com.ecopulse.app.ui.rainwater.RainwaterInputValidator.Problem;
import com.ecopulse.app.ui.rainwater.RainwaterInputValidator.Result;

import org.junit.Test;

/** Plain JVM test: each contract rule at and just past its boundaries. */
public class RainwaterInputValidatorTest {

    private static final double DELTA = 1e-9;

    // Islamabad, 100 m2 concrete, forecast mode: valid; each test changes one input.
    private static Result forecast(String area, String type, String lat, String lon) {
        return RainwaterInputValidator.validate(area, type, lat, lon, false, "");
    }

    private static Result areaOnly(String area) {
        return forecast(area, "CONCRETE", "33.6844", "73.0479");
    }

    private static Result latOnly(String lat) {
        return forecast("100", "CONCRETE", lat, "73.0479");
    }

    private static Result lonOnly(String lon) {
        return forecast("100", "CONCRETE", "33.6844", lon);
    }

    private static Result manual(String rainfall) {
        return RainwaterInputValidator.validate("100", "CONCRETE", "33.6844", "73.0479", true, rainfall);
    }

    /** Exactly one problem, on the given field. */
    private static void assertOnly(Result r, String field, Problem problem) {
        assertFalse(r.isValid());
        assertNull(r.getRequest());
        assertEquals(1, r.getErrors().size());
        assertEquals(problem, r.getProblem(field));
    }

    // ---------- valid forms build the request ----------

    @Test
    public void validForecast_buildsRequestWith7DaysAndNoManualRainfall() {
        Result r = areaOnly("100");

        assertTrue(r.isValid());
        assertTrue(r.getErrors().isEmpty());
        RainwaterRequest req = r.getRequest();
        assertNotNull(req);
        assertEquals(100, req.getRoofAreaM2(), DELTA);
        assertEquals("CONCRETE", req.getRoofType());
        assertEquals(33.6844, req.getLatitude(), DELTA);
        assertEquals(73.0479, req.getLongitude(), DELTA);
        assertEquals(Integer.valueOf(7), req.getForecastDays());
        assertNull(req.getManualRainfallMm());
    }

    @Test
    public void validManual_sendsRainfallAndNoForecastDays() {
        RainwaterRequest req = manual("20").getRequest();

        assertNotNull(req);
        assertEquals(Double.valueOf(20), req.getManualRainfallMm());
        assertNull(req.getForecastDays());
    }

    @Test
    public void manualOff_ignoresTheRainfallField() {
        Result r = RainwaterInputValidator.validate("100", "CONCRETE", "33.6844", "73.0479", false, "-5");
        assertTrue(r.isValid());
        assertNull(r.getRequest().getManualRainfallMm());
    }

    // ---------- roof area 1..5000 ----------

    @Test public void area_1_isValid() { assertTrue(areaOnly("1").isValid()); }
    @Test public void area_5000_isValid() { assertTrue(areaOnly("5000").isValid()); }
    @Test public void area_0_isOutOfRange() { assertOnly(areaOnly("0"), FIELD_ROOF_AREA, OUT_OF_RANGE); }
    @Test public void area_justBelow1_isOutOfRange() { assertOnly(areaOnly("0.99"), FIELD_ROOF_AREA, OUT_OF_RANGE); }
    @Test public void area_5001_isOutOfRange() { assertOnly(areaOnly("5001"), FIELD_ROOF_AREA, OUT_OF_RANGE); }
    @Test public void area_justAbove5000_isOutOfRange() { assertOnly(areaOnly("5000.01"), FIELD_ROOF_AREA, OUT_OF_RANGE); }
    @Test public void area_negative_isOutOfRange() { assertOnly(areaOnly("-10"), FIELD_ROOF_AREA, OUT_OF_RANGE); }
    @Test public void area_empty_isRequired() { assertOnly(areaOnly(""), FIELD_ROOF_AREA, REQUIRED); }
    @Test public void area_blank_isRequired() { assertOnly(areaOnly("   "), FIELD_ROOF_AREA, REQUIRED); }
    @Test public void area_null_isRequired() { assertOnly(areaOnly(null), FIELD_ROOF_AREA, REQUIRED); }
    @Test public void area_text_isNotANumber() { assertOnly(areaOnly("abc"), FIELD_ROOF_AREA, NOT_A_NUMBER); }
    @Test public void area_nan_isNotANumber() { assertOnly(areaOnly("NaN"), FIELD_ROOF_AREA, NOT_A_NUMBER); }
    @Test public void area_infinity_isNotANumber() { assertOnly(areaOnly("Infinity"), FIELD_ROOF_AREA, NOT_A_NUMBER); }

    @Test
    public void area_decimalCommaAndSpaces_areAccepted() {
        Result r = areaOnly(" 12,5 ");
        assertTrue(r.isValid());
        assertEquals(12.5, r.getRequest().getRoofAreaM2(), DELTA);
    }

    // ---------- roof type ----------

    @Test
    public void roofType_eachContractValue_isValid() {
        for (String type : RainwaterInputValidator.ROOF_TYPES) {
            assertTrue(type, forecast("100", type, "33.6844", "73.0479").isValid());
        }
    }

    @Test public void roofType_empty_isRequired() {
        assertOnly(forecast("100", "", "33.6844", "73.0479"), FIELD_ROOF_TYPE, REQUIRED);
    }

    @Test public void roofType_null_isRequired() {
        assertOnly(forecast("100", null, "33.6844", "73.0479"), FIELD_ROOF_TYPE, REQUIRED);
    }

    @Test public void roofType_unknownOrLabel_isRejected() {
        assertOnly(forecast("100", "GLASS", "33.6844", "73.0479"), FIELD_ROOF_TYPE, OUT_OF_RANGE);
        // The display label is not the API value.
        assertOnly(forecast("100", "Concrete", "33.6844", "73.0479"), FIELD_ROOF_TYPE, OUT_OF_RANGE);
    }

    // ---------- latitude -90..90, longitude -180..180 ----------

    @Test public void lat_minus90_isValid() { assertTrue(latOnly("-90").isValid()); }
    @Test public void lat_90_isValid() { assertTrue(latOnly("90").isValid()); }
    @Test public void lat_0_isValid() { assertTrue(latOnly("0").isValid()); }
    @Test public void lat_90point0001_isOutOfRange() { assertOnly(latOnly("90.0001"), FIELD_LATITUDE, OUT_OF_RANGE); }
    @Test public void lat_91_isOutOfRange() { assertOnly(latOnly("91"), FIELD_LATITUDE, OUT_OF_RANGE); }
    @Test public void lat_minus91_isOutOfRange() { assertOnly(latOnly("-91"), FIELD_LATITUDE, OUT_OF_RANGE); }
    @Test public void lat_empty_isRequired() { assertOnly(latOnly(""), FIELD_LATITUDE, REQUIRED); }
    @Test public void lat_minusSignOnly_isNotANumber() { assertOnly(latOnly("-"), FIELD_LATITUDE, NOT_A_NUMBER); }

    @Test public void lon_minus180_isValid() { assertTrue(lonOnly("-180").isValid()); }
    @Test public void lon_180_isValid() { assertTrue(lonOnly("180").isValid()); }
    @Test public void lon_180point0001_isOutOfRange() { assertOnly(lonOnly("180.0001"), FIELD_LONGITUDE, OUT_OF_RANGE); }
    @Test public void lon_181_isOutOfRange() { assertOnly(lonOnly("181"), FIELD_LONGITUDE, OUT_OF_RANGE); }
    @Test public void lon_minus181_isOutOfRange() { assertOnly(lonOnly("-181"), FIELD_LONGITUDE, OUT_OF_RANGE); }
    @Test public void lon_empty_isRequired() { assertOnly(lonOnly(""), FIELD_LONGITUDE, REQUIRED); }

    // ---------- manual rainfall 0..1000 ----------

    @Test public void manual_0_isValid() { assertTrue(manual("0").isValid()); }
    @Test public void manual_1000_isValid() { assertTrue(manual("1000").isValid()); }
    @Test public void manual_minus1_isOutOfRange() { assertOnly(manual("-1"), FIELD_MANUAL_RAINFALL, OUT_OF_RANGE); }
    @Test public void manual_1001_isOutOfRange() { assertOnly(manual("1001"), FIELD_MANUAL_RAINFALL, OUT_OF_RANGE); }
    @Test public void manual_justAbove1000_isOutOfRange() { assertOnly(manual("1000.01"), FIELD_MANUAL_RAINFALL, OUT_OF_RANGE); }
    @Test public void manual_empty_isRequiredWhenSwitchIsOn() { assertOnly(manual(""), FIELD_MANUAL_RAINFALL, REQUIRED); }
    @Test public void manual_text_isNotANumber() { assertOnly(manual("lots"), FIELD_MANUAL_RAINFALL, NOT_A_NUMBER); }

    // ---------- several problems at once ----------

    @Test
    public void allEmpty_reportsEveryFieldInFormOrder() {
        Result r = RainwaterInputValidator.validate("", "", "", "", true, "");

        assertFalse(r.isValid());
        assertNull(r.getRequest());
        assertEquals(5, r.getErrors().size());
        assertEquals(
                java.util.Arrays.asList(FIELD_ROOF_AREA, FIELD_ROOF_TYPE, FIELD_LATITUDE, FIELD_LONGITUDE,
                        FIELD_MANUAL_RAINFALL),
                new java.util.ArrayList<>(r.getErrors().keySet()));
        for (Problem p : r.getErrors().values()) assertEquals(REQUIRED, p);
    }
}
