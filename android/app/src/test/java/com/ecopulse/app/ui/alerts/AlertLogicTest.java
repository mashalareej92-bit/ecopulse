package com.ecopulse.app.ui.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.R;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.AlertDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.network.dto.UnreadCountDto;
import com.ecopulse.app.ui.common.UiState;
import com.google.gson.Gson;

import org.junit.Test;

/** Plain JVM tests: alert DTO parsing, severity chip, Home badge and Alerts screen state. */
public class AlertLogicTest {

    private static final AppError NETWORK = new AppError(AppError.CODE_NETWORK, "No connection", 0, null);

    private static AlertPageDto page(String items, int totalItems) {
        return new Gson().fromJson("{\"items\":[" + items + "],\"page\":0,\"size\":100,\"totalItems\":"
                + totalItems + ",\"totalPages\":1}", AlertPageDto.class);
    }

    private static String item(String type) {
        return "{\"id\":4,\"alertType\":\"" + type + "\",\"severity\":\"CRITICAL\",\"title\":\"T\","
                + "\"message\":\"M\",\"read\":false,\"createdAt\":\"2026-12-08T08:32:48Z\"}";
    }

    private static UiState<UnreadCountDto> count(long n) {
        return UiState.success(new Gson().fromJson("{\"count\":" + n + "}", UnreadCountDto.class));
    }

    @Test
    public void page_contractShapeIsParsed() {
        AlertPageDto page = page(item("AIR"), 7);
        assertEquals(7, page.getTotalItems());
        assertEquals(100, page.getSize());
        assertEquals(1, page.getTotalPages());
        AlertDto a = page.getItems().get(0);
        assertEquals(4, a.getId());
        assertEquals("AIR", a.getAlertType());
        assertEquals("CRITICAL", a.getSeverity());
        assertEquals("T", a.getTitle());
        assertEquals("M", a.getMessage());
        assertFalse(a.isRead());
        assertEquals("2026-12-08T08:32:48Z", a.getCreatedAt());
    }

    @Test
    public void severity_labelsAndColours() {
        String[] labels = {"Info", "Warning", "Critical"};
        assertEquals("Info", AlertSeverityStyle.label("INFO", labels));
        assertEquals("Critical", AlertSeverityStyle.label("CRITICAL", labels));
        assertEquals("ODD", AlertSeverityStyle.label("ODD", labels));
        assertEquals("", AlertSeverityStyle.label(null, labels));
        assertEquals(R.color.alert_info, AlertSeverityStyle.color("INFO"));
        assertEquals(R.color.alert_warning, AlertSeverityStyle.color("WARNING"));
        assertEquals(R.color.alert_critical, AlertSeverityStyle.color("CRITICAL"));
        assertEquals(R.color.eco_outline, AlertSeverityStyle.color(null));
        assertEquals(R.color.black, AlertSeverityStyle.textColor("WARNING"));
    }

    @Test
    public void badge_showsThePositiveCount_cappedAt99() {
        assertEquals("1", AlertBadge.text(count(1)));
        assertEquals("99", AlertBadge.text(count(99)));
        assertEquals("99+", AlertBadge.text(count(100)));
    }

    @Test
    public void badge_isHiddenForZero_loading_failure_andNoBody() {
        assertNull(AlertBadge.text(count(0)));
        assertNull(AlertBadge.text(null));
        assertNull(AlertBadge.text(UiState.<UnreadCountDto>loading()));
        assertNull(AlertBadge.text(UiState.<UnreadCountDto>error(NETWORK)));
        assertNull(AlertBadge.text(UiState.<UnreadCountDto>success(null)));
    }

    @Test
    public void firstLoad_loadingThenError() {
        assertEquals(AlertsScreenState.View.LOADING,
                AlertsScreenState.of(UiState.<AlertPageDto>loading(), null).view);
        AlertsScreenState failed = AlertsScreenState.of(UiState.<AlertPageDto>error(NETWORK), null);
        assertEquals(AlertsScreenState.View.ERROR, failed.view);
        assertEquals("No connection", failed.errorText);
        assertEquals(ErrorParser.MSG_UNKNOWN,
                AlertsScreenState.of(UiState.<AlertPageDto>success(null), null).errorText);
    }

    @Test
    public void success_listOrEmpty() {
        AlertsScreenState list = AlertsScreenState.of(UiState.success(page(item("AIR"), 1)), null);
        assertEquals(AlertsScreenState.View.LIST, list.view);
        assertFalse(list.hasWaterAlert());
        assertFalse(list.isTruncated());
        AlertsScreenState empty = AlertsScreenState.of(UiState.success(page("", 0)), null);
        assertEquals(AlertsScreenState.View.EMPTY, empty.view);
        assertNull(empty.page);
    }

    @Test
    public void waterAlertAndOlderAlerts_areFlagged() {
        AlertsScreenState state = AlertsScreenState.of(
                UiState.success(page(item("AIR") + "," + item("WATER"), 240)), null);
        assertTrue(state.hasWaterAlert());
        assertTrue(state.isTruncated());
    }

    @Test
    public void reload_keepsTheOldListWhileLoadingAndAfterAFailure() {
        AlertPageDto last = page(item("WATER"), 1);
        AlertsScreenState reloading = AlertsScreenState.of(UiState.<AlertPageDto>loading(), last);
        assertEquals(AlertsScreenState.View.LIST, reloading.view);
        assertTrue(reloading.refreshing);

        AlertsScreenState failed = AlertsScreenState.of(UiState.<AlertPageDto>error(NETWORK), last);
        assertEquals(AlertsScreenState.View.LIST, failed.view);
        assertFalse(failed.refreshing);
        assertNull(failed.errorText);
        assertEquals("No connection", failed.refreshErrorText);
    }
}
