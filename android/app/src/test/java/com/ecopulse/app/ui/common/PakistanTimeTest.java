package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Locale;

import org.junit.Test;

/** Plain JVM test: UTC from the API to Pakistan time (UTC+5, no daylight saving). */
public class PakistanTimeTest {

    @Test
    public void backendTimestampWithMicroseconds_isShownInPkt() {
        assertEquals("8 Dec 2026, 1:32 PM",
                PakistanTime.format("2026-12-08T08:32:48.634504Z", PakistanTime.DATE_TIME, Locale.US));
    }

    @Test
    public void lateUtcEvening_isNextDayInPkt() {
        assertEquals("1 Jan 2027, 2:30 AM",
                PakistanTime.format("2026-12-31T21:30:00Z", PakistanTime.DATE_TIME, Locale.US));
    }

    @Test
    public void missingOrUnreadable_isNull() {
        assertNull(PakistanTime.format(null, PakistanTime.DATE_TIME, Locale.US));
        assertNull(PakistanTime.format("yesterday", PakistanTime.DATE_TIME, Locale.US));
        assertNull(PakistanTime.format("2026-12-08 08:32", PakistanTime.DATE_TIME, Locale.US));
    }
}
