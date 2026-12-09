package com.ecopulse.app.ui.alerts;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.ecopulse.app.ui.common.AdviceStrings;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

import org.junit.Test;

/** Plain JVM test: the alert list's "how long ago", with the real res/values/strings_advice.xml labels. */
public class RelativeTimeTest {

    private static final String[] LABELS = AdviceStrings.array(AdviceStrings.arrayName(RelativeTime.LABELS_ARRAY));

    /** 9 Dec 2026, 15:00 in Pakistan (UTC+5). */
    private static final Instant NOW = Instant.parse("2026-12-09T10:00:00Z");

    private static String ago(Duration age) {
        return at(NOW.minus(age).toString());
    }

    private static String at(String isoUtc) {
        return RelativeTime.format(isoUtc, NOW, LABELS, Locale.US);
    }

    @Test
    public void labelsArray_isAlertRelativeTime_inFormatterOrder() {
        assertEquals("alert_relative_time", AdviceStrings.arrayName(RelativeTime.LABELS_ARRAY));
        assertNotNull(LABELS);
        assertEquals(RelativeTime.LABEL_COUNT, LABELS.length);
    }

    @Test
    public void underOneMinute_isJustNow() {
        assertEquals("Just now", ago(Duration.ZERO));
        assertEquals("Just now", ago(Duration.ofSeconds(59)));
        assertEquals("Just now", ago(Duration.ofSeconds(-90)));   // device clock behind the server
    }

    @Test
    public void oneToFiftyNineMinutes_isMinutes() {
        assertEquals("1 min ago", ago(Duration.ofMinutes(1)));
        assertEquals("5 min ago", ago(Duration.ofMinutes(5).plusSeconds(59)));   // rounds down
        assertEquals("59 min ago", ago(Duration.ofMinutes(60).minusSeconds(1)));
    }

    @Test
    public void oneToTwentyThreeHours_isHours() {
        assertEquals("1 h ago", ago(Duration.ofHours(1)));
        assertEquals("3 h ago", ago(Duration.ofHours(3).plusMinutes(59)));
        assertEquals("23 h ago", ago(Duration.ofDays(1).minusSeconds(1)));
    }

    @Test
    public void twentyFourHoursOrMore_onThePreviousPakistanDay_isYesterday() {
        assertEquals("Yesterday", ago(Duration.ofDays(1)));                       // 8 Dec 15:00 PKT
        assertEquals("Yesterday", at("2026-12-07T19:00:00Z"));                    // 8 Dec 00:00 PKT
    }

    @Test
    public void olderThanYesterday_isThePakistanDate() {
        assertEquals("7 Dec 2026", at("2026-12-07T18:59:59Z"));                   // 7 Dec 23:59:59 PKT
        assertEquals("1 Jan 2026", at("2026-01-01T06:00:00Z"));
        assertEquals("31 Dec 2025", at("2025-12-31T18:59:00Z"));
    }

    @Test
    public void pakistanDay_notUtcDay_decidesYesterday() {
        // 8 Dec 19:30 UTC is already 9 Dec 00:30 in Pakistan; seen at 10 Dec 01:00 PKT that is yesterday.
        Instant now = Instant.parse("2026-12-09T20:00:00Z");
        assertEquals("Yesterday", RelativeTime.format("2026-12-08T19:30:00Z", now, LABELS, Locale.US));
        // 8 Dec 18:30 UTC is 8 Dec 23:30 PKT: two Pakistan days back, so a date.
        assertEquals("8 Dec 2026", RelativeTime.format("2026-12-08T18:30:00Z", now, LABELS, Locale.US));
    }

    @Test
    public void missingOrUnreadable_isNull() {
        assertNull(at(null));
        assertNull(at(""));
        assertNull(at("yesterday"));
        assertNull(RelativeTime.format(NOW.toString(), NOW, new String[0], Locale.US));
    }

    @Test
    public void serverTimestampWithMicroseconds_isRead() {
        assertEquals("5 min ago", at("2026-12-09T09:54:59.634504Z"));   // 5 min 0.37 s
        assertEquals("4 min ago", at("2026-12-09T09:55:00.634504Z"));   // 4 min 59.37 s, rounds down
    }
}
