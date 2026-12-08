package com.ecopulse.app.ui.water;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.R;
import com.ecopulse.app.network.dto.WaterReadingDto;
import com.google.gson.Gson;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Plain JVM test: water level / parameter labels and colours (docs/thresholds.md section 2). */
public class WaterLevelStyleTest {

    private static final String[] LEVEL_LABELS = {"Normal", "Caution", "Needs further testing"};
    private static final String[] PARAMETER_LABELS = {"pH", "TDS", "Turbidity"};

    private static final WaterReadingDto READING = new Gson().fromJson(
            "{\"ph\":7.4,\"tdsMgL\":620,\"turbidityNtu\":11.2,\"status\":\"NEEDS_FURTHER_TESTING\","
                    + "\"flags\":[{\"parameter\":\"PH\",\"value\":7.4,\"level\":\"NORMAL\",\"note\":\"ok\"},"
                    + "{\"parameter\":\"TDS\",\"value\":620,\"level\":\"CAUTION\",\"note\":\"high\"}]}",
            WaterReadingDto.class);

    @Test
    public void enums_matchTheBackendOrder() {
        assertEquals(Arrays.asList("NORMAL", "CAUTION", "NEEDS_FURTHER_TESTING"), WaterLevelStyle.LEVELS);
        assertEquals(Arrays.asList("PH", "TDS", "TURBIDITY"), WaterLevelStyle.PARAMETERS);
    }

    @Test
    public void labels_knownAndUnknown() {
        assertEquals("Caution", WaterLevelStyle.levelLabel("CAUTION", LEVEL_LABELS));
        assertEquals("Needs further testing", WaterLevelStyle.levelLabel("NEEDS_FURTHER_TESTING", LEVEL_LABELS));
        assertEquals("ODD", WaterLevelStyle.levelLabel("ODD", LEVEL_LABELS));
        assertEquals("", WaterLevelStyle.levelLabel(null, LEVEL_LABELS));
        assertEquals("pH", WaterLevelStyle.parameterLabel("PH", PARAMETER_LABELS));
        assertEquals("Turbidity", WaterLevelStyle.parameterLabel("TURBIDITY", PARAMETER_LABELS));
        assertEquals("", WaterLevelStyle.parameterLabel(null, PARAMETER_LABELS));
    }

    @Test
    public void colours_greenAmberRed_neutralWhenUnknown() {
        assertEquals(R.color.water_normal, WaterLevelStyle.color("NORMAL"));
        assertEquals(R.color.water_caution, WaterLevelStyle.color("CAUTION"));
        assertEquals(R.color.water_needs_testing, WaterLevelStyle.color("NEEDS_FURTHER_TESTING"));
        assertEquals(R.color.eco_outline, WaterLevelStyle.color("ODD"));
        assertEquals(R.color.black, WaterLevelStyle.textColor("CAUTION"));
        assertEquals(R.color.white, WaterLevelStyle.textColor("NORMAL"));
    }

    @Test
    public void flagFor_findsTheParameter_orNull() {
        assertEquals("CAUTION", WaterLevelStyle.flagFor(READING.getFlags(), "TDS").getLevel());
        assertNull(WaterLevelStyle.flagFor(READING.getFlags(), "TURBIDITY"));
        assertNull(WaterLevelStyle.flagFor(Collections.<WaterReadingDto.Flag>emptyList(), "PH"));
    }

    @Test
    public void valueOf_eachParameter() {
        assertEquals(7.4, WaterLevelStyle.valueOf(READING, "PH"), 1e-9);
        assertEquals(620, WaterLevelStyle.valueOf(READING, "TDS"), 1e-9);
        assertEquals(11.2, WaterLevelStyle.valueOf(READING, "TURBIDITY"), 1e-9);
        assertTrue(Double.isNaN(WaterLevelStyle.valueOf(READING, "LEAD")));
    }
}
