package com.ecopulse.app.ui.plantation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import com.ecopulse.app.R;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.SpeciesDto;
import com.google.gson.Gson;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/** Plain JVM tests: parsing P2's new fields, and the words and colours the screen uses for them. */
public class PlantationFitTest {

    private static final Gson GSON = new Gson();
    private static final String[] CONTEXT_LABELS = {"Roadside", "Home garden", "Park", "Waterside"};
    private static final String SPECIES_BASE = "\"id\":1,\"commonName\":\"Neem\",\"urduName\":null,"
            + "\"scientificName\":\"Azadirachta indica\",\"description\":\"d\",\"waterNeed\":\"LOW\"";

    // ---------- parsing ----------

    @Test
    public void speciesWithTheFitFields_mapsThem() {
        SpeciesDto s = GSON.fromJson("{" + SPECIES_BASE + ",\"fit\":\"GOOD_FIT\","
                + "\"fitReasons\":[\"TOLERATES_POLLUTION\",\"SEASON_NOW\"],"
                + "\"plantingContext\":[\"ROADSIDE\",\"HOME_GARDEN\"]}", SpeciesDto.class);

        assertEquals("GOOD_FIT", s.getFit());
        assertEquals(Arrays.asList("TOLERATES_POLLUTION", "SEASON_NOW"), s.getFitReasons());
        assertEquals(Arrays.asList("ROADSIDE", "HOME_GARDEN"), s.getPlantingContext());
        assertEquals("LOW", s.getWaterNeed());
    }

    @Test
    public void anOlderServerWithoutThem_isFine() {
        SpeciesDto s = GSON.fromJson("{" + SPECIES_BASE + "}", SpeciesDto.class);

        assertNull(s.getFit());
        assertTrue(s.getFitReasons().isEmpty());
        assertTrue(s.getPlantingContext().isEmpty());
        assertEquals(0, FitText.verdictLabel(s.getFit()));
    }

    @Test
    public void feasibility_mapsEveryField_andIsNullWithoutIt() {
        RecommendationsDto with = GSON.fromJson("{\"region\":\"SINDH\",\"season\":\"SPRING\","
                + "\"isPlantingSeasonNow\":true,\"advice\":\"a\",\"species\":[],\"rainOutlook\":null,"
                + "\"feasibility\":{\"level\":\"CAUTION\",\"summary\":\"Plant with care.\",\"homeStationUsed\":true,"
                + "\"airQualityUsed\":true,\"rainOutlookUsed\":false,\"soilUsed\":true}}", RecommendationsDto.class);
        assertEquals("CAUTION", with.getFeasibility().getLevel());
        assertEquals("Plant with care.", with.getFeasibility().getSummary());
        assertTrue(with.getFeasibility().isHomeStationUsed());
        assertTrue(with.getFeasibility().isAirQualityUsed());
        assertFalse(with.getFeasibility().isRainOutlookUsed());
        assertTrue(with.getFeasibility().isSoilUsed());

        RecommendationsDto without = GSON.fromJson("{\"region\":\"SINDH\",\"season\":\"SPRING\","
                + "\"isPlantingSeasonNow\":false,\"advice\":\"a\",\"species\":[]}", RecommendationsDto.class);
        assertNull(without.getFeasibility());
    }

    // ---------- verdict chip ----------

    @Test
    public void verdictLabelsAndColours_greenAmberRed() {
        assertEquals(R.string.plantation_fit_good, FitText.verdictLabel("GOOD_FIT"));
        assertEquals(R.string.plantation_fit_possible, FitText.verdictLabel("POSSIBLE"));
        assertEquals(R.string.plantation_fit_not_now, FitText.verdictLabel("NOT_RECOMMENDED_NOW"));
        assertEquals(R.color.water_normal, FitText.verdictColor("GOOD_FIT"));
        assertEquals(R.color.water_caution, FitText.verdictColor("POSSIBLE"));
        assertEquals(R.color.water_needs_testing, FitText.verdictColor("NOT_RECOMMENDED_NOW"));
        assertEquals(R.color.black, FitText.verdictTextColor("POSSIBLE"));
        assertEquals(R.color.white, FitText.verdictTextColor("GOOD_FIT"));
        assertEquals(R.color.white, FitText.verdictTextColor("NOT_RECOMMENDED_NOW"));
    }

    @Test
    public void unknownOrMissingVerdict_hasNoChip() {
        assertEquals(0, FitText.verdictLabel(null));
        assertEquals(0, FitText.verdictLabel("MAYBE"));
        assertEquals(0, FitText.verdictColor("MAYBE"));
        assertEquals(0, FitText.verdictColor(null));
    }

    // ---------- reasons ----------

    @Test
    public void everyReasonCode_hasItsOwnSentence() {
        List<String> codes = Arrays.asList("SEASON_NOW", "PLAN_AHEAD", "TOLERATES_POLLUTION", "SENSITIVE_TO_POLLUTION",
                "SUITS_SOIL", "POOR_SOIL_MATCH", "NEEDS_WATER_DRY_WEEK", "DROUGHT_HARDY", "RAIN_EXPECTED");
        List<Integer> seen = new ArrayList<>();
        for (String code : codes) {
            int res = FitText.reason(code);
            assertNotEquals(code, 0, res);
            assertFalse("each code has a different sentence: " + code, seen.contains(res));
            seen.add(res);
        }
    }

    @Test
    public void reasonStrings_keepTheOrder_andSkipUnknownCodes() {
        assertEquals(Arrays.asList(R.string.plantation_reason_tolerates_pollution, R.string.plantation_reason_season_now),
                FitText.reasonStrings(Arrays.asList("TOLERATES_POLLUTION", "FROM_THE_FUTURE", "SEASON_NOW")));
        assertTrue(FitText.reasonStrings(Collections.<String>emptyList()).isEmpty());
        assertTrue(FitText.reasonStrings(null).isEmpty());
        assertEquals(0, FitText.reason(null));
    }

    /** The codes the backend can send, read from its own enums, so a new one cannot be forgotten here. */
    @Test
    public void everyCodeTheBackendCanSend_isKnownHere() throws IOException {
        Path backend = Path.of("../../backend/src/main/java/com/ecopulse/plantation");
        assumeTrue("the backend sources are next to the app", Files.isDirectory(backend));

        for (String code : enumValues(backend.resolve("FitReason.java"))) {
            assertNotEquals("FitReason." + code + " has no sentence in the app", 0, FitText.reason(code));
        }
        for (String code : enumValues(backend.resolve("FitVerdict.java"))) {
            assertNotEquals("FitVerdict." + code + " has no label in the app", 0, FitText.verdictLabel(code));
        }
        for (String code : enumValues(backend.resolve("PlantingContext.java"))) {
            assertTrue("PlantingContext." + code + " is not in the app", FitText.CONTEXTS.contains(code));
        }
        List<String> soils = enumValues(backend.resolve("Soil.java"));
        for (String soil : FitText.SOILS) {
            if (soil != null) assertTrue(soil + " is not a backend Soil", soils.contains(soil));
        }
        assertEquals("the app offers every backend soil", soils.size(), FitText.SOILS.size() - 1);
    }

    private static List<String> enumValues(Path file) throws IOException {
        String source = new String(Files.readAllBytes(file), StandardCharsets.UTF_8)
                .replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\n]*", "");
        Matcher body = Pattern.compile("(?s)enum\\s+\\w+\\s*\\{(.*?)(?:;|\\})\\s*(?:\\}|$)").matcher(source);
        assertTrue(file.toString(), body.find());
        List<String> values = new ArrayList<>();
        for (String name : body.group(1).split(",")) {
            String trimmed = name.trim().replaceAll("[;}].*", "").trim();
            if (trimmed.matches("[A-Z_]+")) values.add(trimmed);
        }
        return values;
    }

    // ---------- where to plant, soil ----------

    @Test
    public void contexts_areJoinedInTheServersOrder_skippingUnknownOnes() {
        assertEquals("Roadside, Home garden", FitText.contexts(Arrays.asList("ROADSIDE", "HOME_GARDEN"), CONTEXT_LABELS));
        assertEquals("Park", FitText.contexts(Arrays.asList("PARK", "MOON"), CONTEXT_LABELS));
        assertEquals("", FitText.contexts(Collections.<String>emptyList(), CONTEXT_LABELS));
        assertEquals("", FitText.contexts(null, CONTEXT_LABELS));
        assertEquals("Waterside", FitText.contexts(Collections.singletonList("WATERSIDE"), CONTEXT_LABELS));
    }

    @Test
    public void soils_startWithNotSure_whichSendsNothing() {
        assertEquals(Arrays.asList(null, "SANDY", "LOAMY", "CLAY"), FitText.SOILS);
        assertEquals(Arrays.asList("ROADSIDE", "HOME_GARDEN", "PARK", "WATERSIDE"), FitText.CONTEXTS);
    }
}
