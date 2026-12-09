package com.ecopulse.app.notify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.AlertDto;
import com.google.gson.Gson;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Plain JVM tests: which alerts are new, how loud they are, and the permission / check rules. */
public class NotifyLogicTest {

    private static AlertDto alert(long id, String severity) {
        return new Gson().fromJson("{\"id\":" + id + ",\"severity\":\"" + severity + "\",\"title\":\"t" + id + "\"}",
                AlertDto.class);
    }

    private static AlertDto alert(long id) {
        return alert(id, "WARNING");
    }

    private static List<Long> ids(List<AlertDto> alerts) {
        List<Long> ids = new ArrayList<>();
        for (AlertDto a : alerts) ids.add(a.getId());
        return ids;
    }

    // ---------- NewAlertSelector ----------

    @Test
    public void noNewAlerts_postsNothing_andKeepsTheBaseline() {
        NewAlertSelector.Plan plan = NewAlertSelector.select(Arrays.asList(alert(7), alert(5)), 7);
        assertTrue(plan.isEmpty());
        assertFalse(plan.isSummary());
        assertEquals(7, plan.newBaseline);
    }

    @Test
    public void emptyOrMissingList_isNothingNew() {
        assertTrue(NewAlertSelector.select(Collections.<AlertDto>emptyList(), 7).isEmpty());
        assertEquals(7, NewAlertSelector.select(null, 7).newBaseline);
    }

    @Test
    public void oneNewAlert_isPostedAlone() {
        NewAlertSelector.Plan plan = NewAlertSelector.select(Arrays.asList(alert(8), alert(7)), 7);
        assertEquals(Collections.singletonList(8L), ids(plan.separate));
        assertFalse(plan.isSummary());
        assertEquals(8, plan.newBaseline);
    }

    @Test
    public void severalNewAlerts_arePostedOldestFirst_whateverOrderTheyCameIn() {
        NewAlertSelector.Plan plan = NewAlertSelector.select(Arrays.asList(alert(12), alert(9), alert(10), alert(3)), 8);
        assertEquals(Arrays.asList(9L, 10L, 12L), ids(plan.separate));
        assertEquals(Arrays.asList(9L, 10L, 12L), ids(plan.all));
        assertEquals(12, plan.newBaseline);
    }

    @Test
    public void exactlyThreeAreSeparate_fourBecomeASummary() {
        NewAlertSelector.Plan three = NewAlertSelector.select(Arrays.asList(alert(1), alert(2), alert(3)), 0);
        assertFalse(three.isSummary());
        assertEquals(3, three.separate.size());

        NewAlertSelector.Plan four = NewAlertSelector.select(Arrays.asList(alert(1), alert(2), alert(3), alert(4)), 0);
        assertTrue(four.isSummary());
        assertTrue("a summary posts no separate ones", four.separate.isEmpty());
        assertEquals(4, four.all.size());
        assertEquals(4, four.newBaseline);
    }

    @Test
    public void firstRun_postsNothing_andOnlyRecordsTheBaseline() {
        NewAlertSelector.Plan plan = NewAlertSelector.select(Arrays.asList(alert(40), alert(41), alert(5)),
                NewAlertSelector.NO_BASELINE);
        assertTrue(plan.isEmpty());
        assertEquals(41, plan.newBaseline);
    }

    @Test
    public void firstRunWithNoAlerts_setsTheBaselineToZero_soTheNextAlertIsNew() {
        NewAlertSelector.Plan first = NewAlertSelector.select(Collections.<AlertDto>emptyList(), NewAlertSelector.NO_BASELINE);
        assertEquals(0, first.newBaseline);

        assertEquals(Collections.singletonList(1L),
                ids(NewAlertSelector.select(Collections.singletonList(alert(1)), first.newBaseline).separate));
    }

    @Test
    public void theSameAlertsAreNeverPostedTwice() {
        List<AlertDto> fetched = Arrays.asList(alert(9), alert(10));
        NewAlertSelector.Plan once = NewAlertSelector.select(fetched, 8);
        NewAlertSelector.Plan again = NewAlertSelector.select(fetched, once.newBaseline);
        assertEquals(2, once.separate.size());
        assertTrue(again.isEmpty());
    }

    // ---------- AlertNotificationStyle ----------

    @Test
    public void warningAndCritical_areUrgent_theRestNormal() {
        assertEquals(AlertNotificationStyle.URGENT, AlertNotificationStyle.forSeverity("WARNING"));
        assertEquals(AlertNotificationStyle.URGENT, AlertNotificationStyle.forSeverity("CRITICAL"));
        assertEquals(AlertNotificationStyle.NORMAL, AlertNotificationStyle.forSeverity("INFO"));
        assertEquals(AlertNotificationStyle.NORMAL, AlertNotificationStyle.forSeverity("ODD"));
        assertEquals(AlertNotificationStyle.NORMAL, AlertNotificationStyle.forSeverity(null));
    }

    @Test
    public void aGroupIsAsLoudAsItsLoudestAlert() {
        assertEquals(AlertNotificationStyle.URGENT, AlertNotificationStyle.loudest(Arrays.asList("INFO", "CRITICAL")));
        assertEquals(AlertNotificationStyle.NORMAL, AlertNotificationStyle.loudest(Arrays.asList("INFO", "INFO")));
        assertEquals(AlertNotificationStyle.NORMAL, AlertNotificationStyle.loudest(Collections.<String>emptyList()));
    }

    // ---------- NotificationRules ----------

    @Test
    public void permissionIsAskedOnlyOnAndroid13Plus_once_withAHomeStation_andTheSwitchOn() {
        assertTrue(NotificationRules.shouldAskPermission(33, false, false, true, true));
        assertTrue(NotificationRules.shouldAskPermission(35, false, false, true, true));
        assertFalse("Android 12 has no permission", NotificationRules.shouldAskPermission(32, false, false, true, true));
        assertFalse("already granted", NotificationRules.shouldAskPermission(33, true, false, true, true));
        assertFalse("asked before", NotificationRules.shouldAskPermission(33, false, true, true, true));
        assertFalse("switched off", NotificationRules.shouldAskPermission(33, false, false, false, true));
        assertFalse("no home station yet", NotificationRules.shouldAskPermission(33, false, false, true, false));
    }

    @Test
    public void blockedHint_onlyWhenWantedButNotAllowed() {
        assertTrue(NotificationRules.shouldShowBlockedHint(true, false));
        assertFalse(NotificationRules.shouldShowBlockedHint(true, true));
        assertFalse(NotificationRules.shouldShowBlockedHint(false, false));
    }

    @Test
    public void checkOnOpening_isRateLimitedToOncePerMinute() {
        assertTrue("never checked", NotificationRules.isCheckDue(0, 1_000));
        assertFalse(NotificationRules.isCheckDue(100_000, 159_999));
        assertTrue(NotificationRules.isCheckDue(100_000, 160_000));
        assertTrue("clock went back", NotificationRules.isCheckDue(100_000, 50_000));
    }
}
