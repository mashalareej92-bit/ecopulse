package com.ecopulse.app.ui.air;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.network.dto.AirReadingDto;
import com.google.gson.Gson;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Plain JVM test: caption and attribution for live and simulated readings. */
public class AirSourceInfoTest {

    private static AirReadingDto reading(String source) {
        return new Gson().fromJson("{\"source\":\"" + source + "\"}", AirReadingDto.class);
    }

    @Test
    public void caption_followsTheCurrentReading() {
        assertEquals(AirSourceInfo.Caption.LIVE, AirSourceInfo.of(reading("LIVE"), null).caption);
        assertEquals(AirSourceInfo.Caption.SIMULATED, AirSourceInfo.of(reading("SIMULATED"), null).caption);
        assertEquals(AirSourceInfo.Caption.NONE, AirSourceInfo.of(reading("OTHER"), null).caption);
        assertEquals(AirSourceInfo.Caption.NONE, AirSourceInfo.of(null, null).caption);
    }

    @Test
    public void aMixedChart_isBoth() {
        AirSourceInfo info = AirSourceInfo.of(reading("LIVE"), Arrays.asList(reading("SIMULATED"), reading("LIVE")));
        assertTrue(info.hasLive);
        assertTrue(info.hasSimulated);
    }

    @Test
    public void attributionIsDueForLiveDataAnywhereOnScreen() {
        assertTrue(AirSourceInfo.of(reading("SIMULATED"), Collections.singletonList(reading("LIVE"))).hasLive);
        assertFalse(AirSourceInfo.of(reading("SIMULATED"), Collections.singletonList(reading("SIMULATED"))).hasLive);
        assertFalse(AirSourceInfo.of(reading("LIVE"), null).hasSimulated);
    }
}
