package com.ecopulse.app.ui.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.util.Arrays;

import org.junit.Test;

/** Plain JVM test: building advice from {headline, tip, ...} lines. */
public class ReadingAdviceTest {

    @Test
    public void fromLines_headlineAndTips() {
        ReadingAdvice a = ReadingAdvice.fromLines(new String[]{" Headline ", "Tip one", " Tip two "});
        assertNotNull(a);
        assertEquals("Headline", a.headline);
        assertEquals(Arrays.asList("Tip one", "Tip two"), a.tips);
    }

    @Test
    public void fromLines_blankTipsSkipped() {
        ReadingAdvice a = ReadingAdvice.fromLines(new String[]{"Headline", "", null, "  ", "Tip"});
        assertNotNull(a);
        assertEquals(Arrays.asList("Tip"), a.tips);
    }

    @Test
    public void fromLines_nothingToShow_isNull() {
        assertNull(ReadingAdvice.fromLines(null));
        assertNull(ReadingAdvice.fromLines(new String[0]));
        assertNull(ReadingAdvice.fromLines(new String[]{"  ", "Tip"}));
        assertNull(ReadingAdvice.fromLines(new String[]{null, "Tip"}));
        assertNull(ReadingAdvice.fromLines(new String[]{"Headline only"}));
        assertNull(ReadingAdvice.fromLines(new String[]{"Headline", " "}));
    }

    @Test
    public void forIndex_outOfRangeOrMissing_isNull() {
        String[][] advice = {{"A", "a1", "a2"}, null};
        assertNotNull(ReadingAdvice.forIndex(0, advice));
        assertNull(ReadingAdvice.forIndex(-1, advice));   // unknown category
        assertNull(ReadingAdvice.forIndex(2, advice));
        assertNull(ReadingAdvice.forIndex(1, advice));
        assertNull(ReadingAdvice.forIndex(0, null));
    }
}
