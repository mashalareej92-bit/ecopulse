package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Plain JVM test: API values, dropdown positions and labels, including unknown values. */
public class ReportCategoryLabelsTest {

    // Same order and text as R.array.report_category_labels.
    private static final String[] LABELS =
            {"Smoke", "Waste burning", "Garbage dumping", "Water pollution", "Industrial", "Other"};

    @Test
    public void codesAreTheContractValuesInOrder() {
        assertEquals(java.util.Arrays.asList("SMOKE", "WASTE_BURNING", "GARBAGE_DUMPING",
                "WATER_POLLUTION", "INDUSTRIAL", "OTHER"), ReportCategoryLabels.CODES);
        assertEquals(LABELS.length, ReportCategoryLabels.CODES.size());
    }

    @Test
    public void everyCode_mapsToItsLabel_andRoundTripsThroughThePosition() {
        for (int i = 0; i < LABELS.length; i++) {
            String code = ReportCategoryLabels.CODES.get(i);
            assertEquals(LABELS[i], ReportCategoryLabels.label(code, LABELS));
            assertEquals(i, ReportCategoryLabels.indexOf(code));
            assertEquals(code, ReportCategoryLabels.codeAt(i));
        }
    }

    @Test
    public void unknownCode_isShownReadably_notCrashing() {
        assertEquals("Noise pollution", ReportCategoryLabels.label("NOISE_POLLUTION", LABELS));
        assertEquals("Dust", ReportCategoryLabels.label("DUST", LABELS));
        assertEquals(-1, ReportCategoryLabels.indexOf("NOISE_POLLUTION"));
    }

    @Test
    public void nullOrBlankCode_showsOther() {
        assertEquals("Other", ReportCategoryLabels.label(null, LABELS));
        assertEquals("Other", ReportCategoryLabels.label("  ", LABELS));
        assertEquals(-1, ReportCategoryLabels.indexOf(null));
    }

    @Test
    public void lowercaseOrLabelText_isNotAnApiValue() {
        assertEquals(-1, ReportCategoryLabels.indexOf("smoke"));
        assertEquals(-1, ReportCategoryLabels.indexOf("Waste burning"));
    }

    @Test
    public void positionsOutOfRange_giveNull() {
        assertNull(ReportCategoryLabels.codeAt(-1));
        assertNull(ReportCategoryLabels.codeAt(6));
    }

    @Test
    public void tooFewLabels_fallsBackToReadableText() {
        // A translation missing entries must not crash the list.
        String[] shortLabels = {"Smoke"};
        assertEquals("Smoke", ReportCategoryLabels.label("SMOKE", shortLabels));
        assertEquals("Industrial", ReportCategoryLabels.label("INDUSTRIAL", shortLabels));
        assertEquals("Other", ReportCategoryLabels.label(null, new String[0]));
    }
}
