package com.ecopulse.app.ui.plantation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.dto.PlantationLogDto;
import com.ecopulse.app.network.dto.PlantationLogRequest;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.RegionDto;
import com.ecopulse.app.ui.common.UiState;
import com.google.gson.Gson;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import org.junit.Test;

/** Plain JVM tests: plantation DTOs, formatting, screen state and the P3 form rules. */
public class PlantationLogicTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 8);
    private static final AppError NETWORK = new AppError(AppError.CODE_NETWORK, "No connection", 0, null);
    private static final UiState<List<RegionDto>> REGIONS = UiState.success(Collections.singletonList(
            new Gson().fromJson("{\"code\":\"POTOHAR\",\"label\":\"Potohar\"}", RegionDto.class)));

    private static RecommendationsDto recommendations(String species) {
        return new Gson().fromJson("{\"region\":\"POTOHAR\",\"season\":\"SPRING\",\"isPlantingSeasonNow\":true,"
                + "\"advice\":\"A\",\"species\":[" + species + "]}", RecommendationsDto.class);
    }

    private static LogInputValidator.Result validate(String count, String place, LocalDate date, String notes) {
        return LogInputValidator.validate(5, count, place, date, notes, TODAY);
    }

    // ---------- DTOs ----------

    @Test
    public void recommendations_contractShape() {
        RecommendationsDto r = recommendations("{\"id\":1,\"commonName\":\"Neem\",\"urduName\":\"نیم\","
                + "\"scientificName\":\"Azadirachta indica\",\"description\":\"D\",\"waterNeed\":\"LOW\"}");
        assertEquals("SPRING", r.getSeason());
        assertTrue(r.isPlantingSeasonNow());
        assertEquals("A", r.getAdvice());
        assertEquals("نیم", r.getSpecies().get(0).getUrduName());
        assertEquals("LOW", r.getSpecies().get(0).getWaterNeed());
    }

    @Test
    public void logRequestAndResponse_useTheContractNames() {
        String json = new Gson().toJson(new PlantationLogRequest(5, 2, "Park", "2026-03-15", null));
        assertEquals("{\"speciesId\":5,\"treeCount\":2,\"locationName\":\"Park\",\"plantedOn\":\"2026-03-15\"}",
                json);
        PlantationLogDto log = new Gson().fromJson("{\"id\":1,\"species\":{\"id\":5,\"commonName\":\"Neem\"},"
                + "\"treeCount\":2,\"latitude\":null,\"plantedOn\":\"2026-03-15\"}", PlantationLogDto.class);
        assertEquals("Neem", log.getSpecies().getCommonName());
        assertEquals(2, log.getTreeCount());
        assertNull(log.getLatitude());
    }

    // ---------- formatting ----------

    @Test
    public void title_addsTheUrduNameWhenThereIsOne() {
        assertEquals("Neem · ⁨نیم⁩", PlantationFormat.title("Neem", " نیم "));
        assertEquals("Neem", PlantationFormat.title("Neem", null));
        assertEquals("Neem", PlantationFormat.title("Neem", "  "));
    }

    @Test
    public void waterNeedAndDate() {
        String[] labels = {"Low", "Medium", "High"};
        assertEquals("Medium", PlantationFormat.waterNeed("MEDIUM", labels));
        assertEquals("ODD", PlantationFormat.waterNeed("ODD", labels));
        assertEquals("", PlantationFormat.waterNeed(null, labels));
        assertEquals("15 Mar 2026", PlantationFormat.date(LocalDate.of(2026, 3, 15), Locale.US));
    }

    // ---------- screen state ----------

    @Test
    public void screen_regionsFirst() {
        PlantationScreenState loading = PlantationScreenState.of(UiState.loading(), null);
        assertEquals(PlantationScreenState.View.LOADING, loading.view);
        assertFalse(loading.filtersEnabled);
        PlantationScreenState failed = PlantationScreenState.of(UiState.error(NETWORK), null);
        assertEquals(PlantationScreenState.View.ERROR, failed.view);
        assertEquals("No connection", failed.errorText);
        assertFalse(failed.filtersEnabled);
    }

    @Test
    public void screen_thenTheRecommendations() {
        PlantationScreenState loading = PlantationScreenState.of(REGIONS, UiState.loading());
        assertEquals(PlantationScreenState.View.LOADING, loading.view);
        assertTrue(loading.filtersEnabled);

        PlantationScreenState list = PlantationScreenState.of(REGIONS, UiState.success(recommendations("{\"id\":1}")));
        assertEquals(PlantationScreenState.View.LIST, list.view);
        PlantationScreenState empty = PlantationScreenState.of(REGIONS, UiState.success(recommendations("")));
        assertEquals(PlantationScreenState.View.EMPTY, empty.view);
        assertEquals("the advice and disclaimer still show", "A", empty.data.getAdvice());

        PlantationScreenState failed = PlantationScreenState.of(REGIONS, UiState.error(NETWORK));
        assertEquals(PlantationScreenState.View.ERROR, failed.view);
        assertTrue("the user can try another region", failed.filtersEnabled);
    }

    // ---------- log form ----------

    @Test
    public void validForm_isTrimmed_andBlankNotesAreLeftOut() {
        PlantationLogRequest r = validate(" 3 ", "  F-9 Park ", TODAY, "   ").getRequest();
        assertEquals(5, r.getSpeciesId());
        assertEquals(3, r.getTreeCount());
        assertEquals("F-9 Park", r.getLocationName());
        assertEquals("2026-12-08", r.getPlantedOn());
        assertNull(r.getNotes());
    }

    @Test
    public void treeCount_1to10000_wholeNumbersOnly() {
        for (String ok : new String[]{"1", "10000"}) assertTrue(ok, validate(ok, "Park", TODAY, "").isValid());
        for (String bad : new String[]{"0", "10001"}) {
            assertEquals(LogInputValidator.Problem.OUT_OF_RANGE,
                    validate(bad, "Park", TODAY, "").getErrors().get("treeCount"));
        }
        for (String bad : new String[]{"2.5", "-1", "ten", "99999999999"}) {
            assertEquals(bad, LogInputValidator.Problem.NOT_A_WHOLE_NUMBER,
                    validate(bad, "Park", TODAY, "").getErrors().get("treeCount"));
        }
    }

    @Test
    public void date_from2000ToToday() {
        assertTrue(validate("1", "Park", LocalDate.of(2000, 1, 1), "").isValid());
        assertEquals(LogInputValidator.Problem.TOO_EARLY,
                validate("1", "Park", LocalDate.of(1999, 12, 31), "").getErrors().get("plantedOn"));
        assertEquals(LogInputValidator.Problem.IN_FUTURE,
                validate("1", "Park", TODAY.plusDays(1), "").getErrors().get("plantedOn"));
    }

    @Test
    public void locationAndNotesLengths_andAllMissing() {
        assertEquals(LogInputValidator.Problem.LENGTH, validate("1", "x", TODAY, "").getErrors().get("locationName"));
        String long501 = String.join("", Collections.nCopies(501, "n"));
        assertEquals(LogInputValidator.Problem.LENGTH, validate("1", "Park", TODAY, long501).getErrors().get("notes"));
        assertEquals(3, validate("", " ", null, null).getErrors().size());
    }
}
