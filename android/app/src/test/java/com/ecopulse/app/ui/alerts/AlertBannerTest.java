package com.ecopulse.app.ui.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.ui.common.UiState;
import com.google.gson.Gson;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/** Plain JVM test: which alert the banner and the strips show, the counts and the severity ordering. */
public class AlertBannerTest {

    private static final Gson GSON = new Gson();
    private static final Set<Long> NONE = Collections.emptySet();

    private static AlertDto alert(long id, String type, String severity, String station, boolean read) {
        String title = (type.equals("AIR") ? "Air quality" : "Water quality") + " at " + station + ": X";
        return GSON.fromJson("{\"id\":" + id + ",\"alertType\":\"" + type + "\",\"severity\":\"" + severity
                + "\",\"title\":\"" + title + "\",\"read\":" + read + "}", AlertDto.class);
    }

    private static AlertPageDto page(AlertDto... items) {
        return GSON.fromJson(GSON.toJson(Collections.singletonMap("items", Arrays.asList(items))),
                AlertPageDto.class);
    }

    private static UiState<AlertPageDto> ok(AlertPageDto p) {
        return UiState.success(p);
    }

    private static AlertBanner home(AlertPageDto p, Set<Long> read) {
        return AlertBanner.of(ok(p), p, read, null, null);
    }

    @Test
    public void noUnreadAlertsMeansNoBanner() {
        assertNull(home(page(), NONE));
        assertNull(home(page(alert(1, "AIR", "CRITICAL", "A", true)), NONE));
    }

    @Test
    public void locallyReadAlertsAreNotShown() {
        AlertPageDto p = page(alert(1, "AIR", "CRITICAL", "A", false));
        assertNull(home(p, new HashSet<>(Collections.singletonList(1L))));
    }

    @Test
    public void countsUnreadOnly() {
        AlertBanner b = home(page(alert(3, "AIR", "INFO", "A", false), alert(2, "AIR", "INFO", "A", true),
                alert(1, "WATER", "INFO", "A", false)), NONE);
        assertEquals(2, b.unread);
    }

    @Test
    public void mostSevereUnreadWins() {
        AlertBanner b = home(page(alert(3, "AIR", "INFO", "A", false), alert(2, "AIR", "CRITICAL", "A", false),
                alert(1, "AIR", "WARNING", "A", false)), NONE);
        assertEquals(2, b.alert.getId());
        assertTrue(b.isStrong());
    }

    @Test
    public void newestWinsAmongEqualSeverity() {
        AlertBanner b = home(page(alert(9, "AIR", "WARNING", "A", false), alert(8, "WATER", "WARNING", "A", false)),
                NONE);
        assertEquals(9, b.alert.getId());
    }

    @Test
    public void aReadCriticalDoesNotBeatAnUnreadInfo() {
        AlertBanner b = home(page(alert(2, "AIR", "CRITICAL", "A", true), alert(1, "AIR", "INFO", "A", false)), NONE);
        assertEquals(1, b.alert.getId());
        assertFalse(b.isStrong());
    }

    @Test
    public void severityRanksAndUnknownIsBelowInfo() {
        assertTrue(AlertBanner.rank("CRITICAL") > AlertBanner.rank("WARNING"));
        assertTrue(AlertBanner.rank("WARNING") > AlertBanner.rank("INFO"));
        assertTrue(AlertBanner.rank("INFO") > AlertBanner.rank("???"));
        assertTrue(AlertBanner.rank("INFO") > AlertBanner.rank(null));
    }

    @Test
    public void loadingWithoutDataErrorAndNoStateShowNothing() {
        AlertPageDto p = page(alert(1, "AIR", "CRITICAL", "A", false));
        assertNull(AlertBanner.of(null, p, NONE, null, null));
        assertNull(AlertBanner.of(UiState.<AlertPageDto>error(new AppError(AppError.CODE_NETWORK, "No connection", 0, null)), p, NONE, null, null));
        assertNull(AlertBanner.of(UiState.<AlertPageDto>loading(), null, NONE, null, null));
    }

    @Test
    public void reloadingKeepsTheLastBanner() {
        AlertPageDto p = page(alert(1, "AIR", "WARNING", "A", false));
        assertNotNull(AlertBanner.of(UiState.<AlertPageDto>loading(), p, NONE, null, null));
    }

    @Test
    public void airStripOnlyForAirAlertsOfTheSelectedStation() {
        AlertPageDto p = page(alert(4, "WATER", "CRITICAL", "Alpha", false),
                alert(3, "AIR", "CRITICAL", "Beta", false),
                alert(2, "AIR", "INFO", "Alpha", false),
                alert(1, "AIR", "WARNING", "Alpha", false));
        AlertBanner b = AlertBanner.of(ok(p), p, NONE, AlertBanner.TYPE_AIR, "Alpha");
        assertEquals(1, b.alert.getId());
        assertEquals(2, b.unread);
    }

    @Test
    public void waterStripOnlyForWaterAlerts() {
        AlertPageDto p = page(alert(2, "AIR", "CRITICAL", "Alpha", false), alert(1, "WATER", "INFO", "Alpha", false));
        AlertBanner b = AlertBanner.of(ok(p), p, NONE, AlertBanner.TYPE_WATER, "Alpha");
        assertEquals(1, b.alert.getId());
        assertEquals(1, b.unread);
        assertNull(AlertBanner.of(ok(p), p, NONE, AlertBanner.TYPE_WATER, "Beta"));
    }

    @Test
    public void stripNeedsAKnownStation() {
        AlertPageDto p = page(alert(1, "AIR", "INFO", "Alpha", false));
        assertNull(AlertBanner.of(ok(p), p, NONE, AlertBanner.TYPE_AIR, null));
        assertNull(AlertBanner.of(ok(p), p, NONE, AlertBanner.TYPE_AIR, ""));
    }

    @Test
    public void stationMatchIsNotAPrefixMatch() {
        assertTrue(AlertBanner.namesStation("Air quality at F-7: Good", "F-7"));
        assertFalse(AlertBanner.namesStation("Air quality at F-7 Markaz: Good", "F-7"));
        assertFalse(AlertBanner.namesStation(null, "F-7"));
    }

    @Test
    public void countTextCapsAtNinetyNine() {
        assertEquals("3", AlertBanner.countText(3));
        assertEquals("99", AlertBanner.countText(99));
        assertEquals("99+", AlertBanner.countText(100));
    }

    @Test
    public void onlyWarningAndCriticalAreStrong() {
        List<AlertDto> items = Arrays.asList(alert(1, "AIR", "INFO", "A", false));
        assertFalse(home(page(items.toArray(new AlertDto[0])), NONE).isStrong());
        assertTrue(home(page(alert(1, "AIR", "WARNING", "A", false)), NONE).isStrong());
    }
}
