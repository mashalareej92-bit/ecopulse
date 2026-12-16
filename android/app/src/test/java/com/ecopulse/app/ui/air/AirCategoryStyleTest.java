package com.ecopulse.app.ui.air;

import static org.junit.Assert.assertEquals;

import com.ecopulse.app.R;

import java.util.Arrays;

import org.junit.Test;

/** Plain JVM test: air category labels and colours (docs/thresholds.md section 1). */
public class AirCategoryStyleTest {

    /** Same order as R.array.ui_air_category_labels in strings_ui.xml. */
    private static final String[] LABELS = {"Good", "Moderate", "Unhealthy for sensitive groups",
            "Unhealthy", "Very unhealthy", "Hazardous"};

    @Test
    public void categories_matchTheBackendEnumOrder() {
        assertEquals(Arrays.asList("GOOD", "MODERATE", "UNHEALTHY_SENSITIVE", "UNHEALTHY",
                "VERY_UNHEALTHY", "HAZARDOUS"), AirCategoryStyle.CATEGORIES);
    }

    @Test
    public void label_eachCategory() {
        for (int i = 0; i < LABELS.length; i++) {
            assertEquals(LABELS[i], AirCategoryStyle.label(AirCategoryStyle.CATEGORIES.get(i), LABELS));
        }
    }

    @Test
    public void label_unknownOrMissing_fallsBackToTheRawValue() {
        assertEquals("SMOGGY", AirCategoryStyle.label("SMOGGY", LABELS));
        assertEquals("", AirCategoryStyle.label(null, LABELS));
        assertEquals("GOOD", AirCategoryStyle.label("GOOD", new String[0]));
    }

    @Test
    public void colours_areTheEpaColours_withReadableText() {
        assertEquals(R.color.aqi_good, AirCategoryStyle.color("GOOD"));
        assertEquals(R.color.aqi_moderate, AirCategoryStyle.color("MODERATE"));
        assertEquals(R.color.aqi_unhealthy_sensitive, AirCategoryStyle.color("UNHEALTHY_SENSITIVE"));
        assertEquals(R.color.aqi_unhealthy, AirCategoryStyle.color("UNHEALTHY"));
        assertEquals(R.color.aqi_very_unhealthy, AirCategoryStyle.color("VERY_UNHEALTHY"));
        assertEquals(R.color.aqi_hazardous, AirCategoryStyle.color("HAZARDOUS"));
        assertEquals(R.color.black, AirCategoryStyle.textColor("MODERATE"));
        assertEquals(R.color.white, AirCategoryStyle.textColor("HAZARDOUS"));
    }

    @Test
    public void colours_unknownCategory_isNeutral() {
        assertEquals(R.color.eco_outline, AirCategoryStyle.color("SMOGGY"));
        assertEquals(R.color.eco_outline, AirCategoryStyle.color(null));
        assertEquals(-1, AirCategoryStyle.index(null));
    }
}
