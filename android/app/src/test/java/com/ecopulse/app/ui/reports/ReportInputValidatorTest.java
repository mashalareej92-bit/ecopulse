package com.ecopulse.app.ui.reports;

import static com.ecopulse.app.ui.reports.ReportInputValidator.FIELD_CATEGORY;
import static com.ecopulse.app.ui.reports.ReportInputValidator.FIELD_DESCRIPTION;
import static com.ecopulse.app.ui.reports.ReportInputValidator.FIELD_LATITUDE;
import static com.ecopulse.app.ui.reports.ReportInputValidator.FIELD_LONGITUDE;
import static com.ecopulse.app.ui.reports.ReportInputValidator.Problem.NOT_A_NUMBER;
import static com.ecopulse.app.ui.reports.ReportInputValidator.Problem.OUT_OF_RANGE;
import static com.ecopulse.app.ui.reports.ReportInputValidator.Problem.REQUIRED;
import static com.ecopulse.app.ui.reports.ReportInputValidator.Problem.TOO_LONG;
import static com.ecopulse.app.ui.reports.ReportInputValidator.Problem.TOO_SHORT;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.CreateReportRequest;
import com.ecopulse.app.ui.reports.ReportInputValidator.Problem;
import com.ecopulse.app.ui.reports.ReportInputValidator.Result;

import org.junit.Test;

/** Plain JVM test of the new-report form rules at their boundaries. */
public class ReportInputValidatorTest {

    private static final String TEXT = "Smoke from burning waste";

    private static Result form(String category, String description, String lat, String lon) {
        return ReportInputValidator.validate(category, description, lat, lon);
    }

    private static Result description(String d) { return form("SMOKE", d, "33.6844", "73.0479"); }
    private static Result lat(String v) { return form("SMOKE", TEXT, v, "73.0479"); }
    private static Result lon(String v) { return form("SMOKE", TEXT, "33.6844", v); }

    private static String chars(int n) {
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append('x');
        return sb.toString();
    }

    private static void assertOnly(Result r, String field, Problem problem) {
        assertFalse(r.isValid());
        assertNull(r.getRequest());
        assertEquals(1, r.getErrors().size());
        assertEquals(problem, r.getProblem(field));
    }

    @Test
    public void validForm_buildsTheRequest() {
        Result r = form("WATER_POLLUTION", TEXT, "33.6844", "73.0479");

        assertTrue(r.isValid());
        CreateReportRequest req = r.getRequest();
        assertNotNull(req);
        assertEquals("WATER_POLLUTION", req.getCategory());
        assertEquals(TEXT, req.getDescription());
        assertEquals(33.6844, req.getLatitude(), 1e-9);
        assertEquals(73.0479, req.getLongitude(), 1e-9);
    }

    // ---------- category ----------

    @Test public void category_null_isRequired() { assertOnly(form(null, TEXT, "1", "1"), FIELD_CATEGORY, REQUIRED); }
    @Test public void category_blank_isRequired() { assertOnly(form(" ", TEXT, "1", "1"), FIELD_CATEGORY, REQUIRED); }
    @Test public void category_unknown_isRejected() { assertOnly(form("FIRE", TEXT, "1", "1"), FIELD_CATEGORY, OUT_OF_RANGE); }
    @Test public void category_label_isNotTheApiValue() { assertOnly(form("Smoke", TEXT, "1", "1"), FIELD_CATEGORY, OUT_OF_RANGE); }

    // ---------- description 10..1000 (after trimming) ----------

    @Test public void description_10_isValid() { assertTrue(description(chars(10)).isValid()); }
    @Test public void description_1000_isValid() { assertTrue(description(chars(1000)).isValid()); }
    @Test public void description_9_isTooShort() { assertOnly(description(chars(9)), FIELD_DESCRIPTION, TOO_SHORT); }
    @Test public void description_1001_isTooLong() { assertOnly(description(chars(1001)), FIELD_DESCRIPTION, TOO_LONG); }
    @Test public void description_empty_isRequired() { assertOnly(description(""), FIELD_DESCRIPTION, REQUIRED); }
    @Test public void description_spaces_isRequired() { assertOnly(description("     "), FIELD_DESCRIPTION, REQUIRED); }
    @Test public void description_null_isRequired() { assertOnly(description(null), FIELD_DESCRIPTION, REQUIRED); }

    @Test
    public void description_spacesDoNotCount_andAreTrimmedBeforeSending() {
        assertOnly(description("   " + chars(9) + "   "), FIELD_DESCRIPTION, TOO_SHORT);
        assertEquals(chars(10), description("  " + chars(10) + "\n").getRequest().getDescription());
    }

    // ---------- latitude -90..90, longitude -180..180 ----------

    @Test public void lat_edges_areValid() { assertTrue(lat("-90").isValid()); assertTrue(lat("90").isValid()); }
    @Test public void lat_90point0001_isOutOfRange() { assertOnly(lat("90.0001"), FIELD_LATITUDE, OUT_OF_RANGE); }
    @Test public void lat_minus91_isOutOfRange() { assertOnly(lat("-91"), FIELD_LATITUDE, OUT_OF_RANGE); }
    @Test public void lat_empty_isRequired() { assertOnly(lat(""), FIELD_LATITUDE, REQUIRED); }
    @Test public void lat_text_isNotANumber() { assertOnly(lat("north"), FIELD_LATITUDE, NOT_A_NUMBER); }
    @Test public void lat_nan_isNotANumber() { assertOnly(lat("NaN"), FIELD_LATITUDE, NOT_A_NUMBER); }
    @Test public void lat_decimalComma_isAccepted() { assertEquals(33.5, lat("33,5").getRequest().getLatitude(), 1e-9); }

    @Test public void lon_edges_areValid() { assertTrue(lon("-180").isValid()); assertTrue(lon("180").isValid()); }
    @Test public void lon_180point0001_isOutOfRange() { assertOnly(lon("180.0001"), FIELD_LONGITUDE, OUT_OF_RANGE); }
    @Test public void lon_minus181_isOutOfRange() { assertOnly(lon("-181"), FIELD_LONGITUDE, OUT_OF_RANGE); }
    @Test public void lon_empty_isRequired() { assertOnly(lon(" "), FIELD_LONGITUDE, REQUIRED); }

    @Test
    public void everythingEmpty_reportsAllFourInFormOrder() {
        Result r = form(null, "", "", "");
        assertEquals(java.util.Arrays.asList(FIELD_CATEGORY, FIELD_DESCRIPTION, FIELD_LATITUDE, FIELD_LONGITUDE),
                new java.util.ArrayList<>(r.getErrors().keySet()));
    }
}
