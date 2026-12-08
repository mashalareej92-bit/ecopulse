package com.ecopulse.app.network.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import java.util.Arrays;

import org.junit.Test;

/** Plain JVM test: the DTO field names match the Q1 / W1 JSON in docs/api-contract.md (Gson, as Retrofit uses). */
public class AirWaterDtoParsingTest {

    private static final String STATION = "{\"id\":1,\"name\":\"Islamabad Station\",\"city\":\"Islamabad\","
            + "\"region\":\"POTOHAR\",\"latitude\":33.684400,\"longitude\":73.047900}";

    @Test
    public void airReading_contractShape() {
        AirReadingDto r = new Gson().fromJson("{\"id\":12,\"station\":" + STATION + ",\"pm25\":42.3,\"pm10\":96.0,"
                + "\"category\":\"UNHEALTHY_SENSITIVE\",\"healthAdvice\":[\"Children, older adults ...\"],"
                + "\"source\":\"SIMULATED\",\"recordedAt\":\"2026-12-08T08:32:48.634504Z\"}", AirReadingDto.class);
        assertEquals(12, r.getId());
        assertNotNull(r.getStation());
        assertEquals("Islamabad Station", r.getStation().getName());
        assertEquals(42.3, r.getPm25(), 1e-9);
        assertEquals(96.0, r.getPm10(), 1e-9);
        assertEquals("UNHEALTHY_SENSITIVE", r.getCategory());
        assertEquals(Arrays.asList("Children, older adults ..."), r.getHealthAdvice());
        assertEquals("SIMULATED", r.getSource());
        assertEquals("2026-12-08T08:32:48.634504Z", r.getRecordedAt());
    }

    @Test
    public void airReading_missingAdvice_isEmptyNotNull() {
        AirReadingDto r = new Gson().fromJson("{\"id\":1}", AirReadingDto.class);
        assertTrue(r.getHealthAdvice().isEmpty());
    }

    @Test
    public void waterReading_contractShape() {
        WaterReadingDto r = new Gson().fromJson("{\"id\":5,\"station\":" + STATION + ",\"ph\":8.7,\"tdsMgL\":420,"
                + "\"turbidityNtu\":2.1,\"status\":\"CAUTION\",\"flags\":["
                + "{\"parameter\":\"PH\",\"value\":8.7,\"level\":\"CAUTION\",\"note\":\"Slightly above\"},"
                + "{\"parameter\":\"TDS\",\"value\":420,\"level\":\"NORMAL\",\"note\":\"ok\"},"
                + "{\"parameter\":\"TURBIDITY\",\"value\":2.1,\"level\":\"NORMAL\",\"note\":\"ok\"}],"
                + "\"disclaimer\":\"These values are simulated indicators...\",\"source\":\"SIMULATED\","
                + "\"recordedAt\":\"2026-12-08T08:32:48Z\"}", WaterReadingDto.class);
        assertEquals(5, r.getId());
        assertEquals(8.7, r.getPh(), 1e-9);
        assertEquals(420, r.getTdsMgL(), 1e-9);
        assertEquals(2.1, r.getTurbidityNtu(), 1e-9);
        assertEquals("CAUTION", r.getStatus());
        assertEquals(3, r.getFlags().size());
        WaterReadingDto.Flag ph = r.getFlags().get(0);
        assertEquals("PH", ph.getParameter());
        assertEquals(8.7, ph.getValue(), 1e-9);
        assertEquals("CAUTION", ph.getLevel());
        assertEquals("Slightly above", ph.getNote());
        assertEquals("These values are simulated indicators...", r.getDisclaimer());
        assertEquals("SIMULATED", r.getSource());
        assertEquals("2026-12-08T08:32:48Z", r.getRecordedAt());
    }

    @Test
    public void waterReading_missingFlags_isEmptyNotNull() {
        assertTrue(new Gson().fromJson("{\"id\":1}", WaterReadingDto.class).getFlags().isEmpty());
    }
}
