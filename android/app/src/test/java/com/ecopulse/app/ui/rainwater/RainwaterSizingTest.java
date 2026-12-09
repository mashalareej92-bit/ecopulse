package com.ecopulse.app.ui.rainwater;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.RainwaterRequest;
import com.ecopulse.app.network.dto.RainwaterResponse;
import com.google.gson.Gson;

import org.junit.Test;

/** Plain JVM tests: the household fields in the request, the validator, and parsing the sizing response. */
public class RainwaterSizingTest {

    private static final Gson GSON = new Gson();
    private static final String BASE_RESPONSE = "\"id\":7,\"rainfallMm\":40.0,\"dailyRainfall\":[],"
            + "\"runoffFactor\":0.85,\"harvestedLitres\":3400.0,\"suggestedTankLitres\":5000,"
            + "\"rainfallSource\":\"MANUAL\",\"forecastFetchedAt\":null,\"formula\":\"f\"";

    private static RainwaterInputValidator.Result validate(String household, String days) {
        return RainwaterInputValidator.validate("100", "CONCRETE", "33.6844", "73.0479", true, "40", household, days);
    }

    private static RainwaterInputValidator.Problem problem(String household, String days, String field) {
        return validate(household, days).getProblem(field);
    }

    // ---------- request ----------

    @Test
    public void noHousehold_sendsNothingAboutOne() {
        RainwaterRequest request = validate("", "30").getRequest();

        assertNull(request.getHouseholdSize());
        assertNull("days only matter with a household", request.getStorageDays());
        String json = GSON.toJson(request);
        assertFalse(json, json.contains("householdSize"));
        assertFalse(json, json.contains("storageDays"));
    }

    @Test
    public void theOldSixArgumentValidate_stillWorks_andSendsNoHousehold() {
        RainwaterInputValidator.Result result = RainwaterInputValidator.validate(
                "100", "CONCRETE", "33.6844", "73.0479", true, "40");

        assertTrue(result.isValid());
        assertNull(result.getRequest().getHouseholdSize());
    }

    @Test
    public void household_isSentAsAWholeNumber_withOrWithoutDays() {
        RainwaterRequest withDays = validate(" 4 ", " 21 ").getRequest();
        assertEquals(Integer.valueOf(4), withDays.getHouseholdSize());
        assertEquals(Integer.valueOf(21), withDays.getStorageDays());
        assertTrue(GSON.toJson(withDays).contains("\"householdSize\":4"));

        RainwaterRequest defaultDays = validate("4", "").getRequest();
        assertEquals(Integer.valueOf(4), defaultDays.getHouseholdSize());
        assertNull("empty days: the server's default", defaultDays.getStorageDays());
        assertFalse(GSON.toJson(defaultDays).contains("storageDays"));
    }

    // ---------- validation ----------

    @Test
    public void householdSize_1to50() {
        assertTrue(validate("1", "").isValid());
        assertTrue(validate("50", "").isValid());
        for (String bad : new String[]{"0", "51", "-3", "1000000000", "999999999"}) {
            assertEquals(bad, RainwaterInputValidator.Problem.OUT_OF_RANGE,
                    problem(bad, "", RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE));
        }
    }

    @Test
    public void storageDays_1to60_whenThereIsAHousehold() {
        assertTrue(validate("3", "1").isValid());
        assertTrue(validate("3", "60").isValid());
        for (String bad : new String[]{"0", "61", "-1"}) {
            assertEquals(bad, RainwaterInputValidator.Problem.OUT_OF_RANGE,
                    problem("3", bad, RainwaterInputValidator.FIELD_STORAGE_DAYS));
        }
    }

    @Test
    public void notWholeNumbers_andNotNumbers() {
        for (String bad : new String[]{"2.5", "3.", ".5"}) {
            assertEquals(bad, RainwaterInputValidator.Problem.NOT_A_WHOLE_NUMBER,
                    problem(bad, "", RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE));
        }
        for (String bad : new String[]{"four", "1e2", "1,5", "--2"}) {
            assertEquals(bad, RainwaterInputValidator.Problem.NOT_A_NUMBER,
                    problem(bad, "", RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE));
        }
        assertEquals(RainwaterInputValidator.Problem.NOT_A_WHOLE_NUMBER,
                problem("3", "7.5", RainwaterInputValidator.FIELD_STORAGE_DAYS));
    }

    @Test
    public void days_areNotCheckedWithoutAHousehold() {
        assertTrue("invalid days are ignored when no household is entered", validate("", "999").isValid());
    }

    @Test
    public void householdProblems_comeWithTheOtherFieldsProblems() {
        RainwaterInputValidator.Result result = RainwaterInputValidator.validate(
                "", "CONCRETE", "33", "73", true, "40", "0", "99");

        assertEquals(RainwaterInputValidator.Problem.REQUIRED, result.getProblem(RainwaterInputValidator.FIELD_ROOF_AREA));
        assertEquals(RainwaterInputValidator.Problem.OUT_OF_RANGE,
                result.getProblem(RainwaterInputValidator.FIELD_HOUSEHOLD_SIZE));
        assertEquals(RainwaterInputValidator.Problem.OUT_OF_RANGE,
                result.getProblem(RainwaterInputValidator.FIELD_STORAGE_DAYS));
    }

    // ---------- response ----------

    @Test
    public void responseWithoutHousehold_hasNoSizing_andOldFieldsStillParse() {
        RainwaterResponse r = GSON.fromJson("{" + BASE_RESPONSE + ",\"demandLitresPerDay\":null,\"daysCovered\":null,"
                + "\"recommendedTankLitres\":null,\"exactTankLitres\":null,\"litresPerPersonPerDay\":null,"
                + "\"sizingNote\":null}", RainwaterResponse.class);

        assertFalse(r.hasHouseholdSizing());
        assertEquals(5000, r.getSuggestedTankLitres());
        assertEquals(3400.0, r.getHarvestedLitres(), 0);
        assertNull(r.getSizingNote());
    }

    @Test
    public void anOlderResponseWithoutTheFieldsAtAll_isFine() {
        RainwaterResponse r = GSON.fromJson("{" + BASE_RESPONSE + "}", RainwaterResponse.class);

        assertFalse(r.hasHouseholdSizing());
        assertNull(r.getRecommendedTankLitres());
    }

    @Test
    public void responseWithHousehold_mapsEveryField() {
        RainwaterResponse r = GSON.fromJson("{" + BASE_RESPONSE + ",\"demandLitresPerDay\":400,\"daysCovered\":8.5,"
                + "\"recommendedTankLitres\":5000,\"exactTankLitres\":4080.0,\"litresPerPersonPerDay\":100,"
                + "\"sizingNote\":\"The tank is the rainwater collected plus a 20% margin, rounded up to a common size.\"}",
                RainwaterResponse.class);

        assertTrue(r.hasHouseholdSizing());
        assertEquals(Integer.valueOf(400), r.getDemandLitresPerDay());
        assertEquals(8.5, r.getDaysCovered(), 0);
        assertEquals(Integer.valueOf(5000), r.getRecommendedTankLitres());
        assertEquals(4080.0, r.getExactTankLitres(), 0);
        assertEquals(Integer.valueOf(100), r.getLitresPerPersonPerDay());
        assertTrue(r.getSizingNote().contains("20% margin"));
        assertEquals("the old suggestion is untouched", 5000, r.getSuggestedTankLitres());
    }
}
