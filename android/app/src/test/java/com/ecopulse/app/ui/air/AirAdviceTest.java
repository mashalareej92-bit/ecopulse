package com.ecopulse.app.ui.air;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.ui.common.AdviceStrings;
import com.ecopulse.app.ui.common.ReadingAdvice;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import org.junit.Test;

/** Plain JVM test: air advice, checked against the real res/values/strings_advice.xml. */
public class AirAdviceTest {

    private static final String[][] ADVICE = AdviceStrings.inOrder(AirCategoryStyle.ADVICE_ARRAYS);

    @Test
    public void adviceArrays_oneArrayPerCategory_inCategoryOrder() {
        assertEquals(AirCategoryStyle.CATEGORIES.size(), AirCategoryStyle.ADVICE_ARRAYS.length);
        for (int i = 0; i < AirCategoryStyle.CATEGORIES.size(); i++) {
            String expected = "advice_air_" + AirCategoryStyle.CATEGORIES.get(i).toLowerCase(Locale.ROOT);
            assertEquals(expected, AdviceStrings.arrayName(AirCategoryStyle.ADVICE_ARRAYS[i]));
        }
    }

    @Test
    public void everyCategory_hasHeadlineAndAtLeastTwoTips() {
        for (String category : AirCategoryStyle.CATEGORIES) {
            ReadingAdvice a = AirAdvice.of(category, ADVICE);
            assertNotNull(category, a);
            assertFalse(category, a.headline.trim().isEmpty());
            assertTrue(category + " has " + a.tips.size() + " tips", a.tips.size() >= 2);
            assertTrue(category + " has " + a.tips.size() + " tips", a.tips.size() <= 3);
            for (String tip : a.tips) assertFalse(category, tip.trim().isEmpty());
        }
    }

    @Test
    public void unknownOrNull_noAdvice() {
        assertNull(AirAdvice.of(null, ADVICE));
        assertNull(AirAdvice.of("", ADVICE));
        assertNull(AirAdvice.of("SMOGGY", ADVICE));
        assertNull(AirAdvice.of("good", ADVICE));   // API values are upper case
    }

    @Test
    public void goodAndHazardous_differ() {
        ReadingAdvice good = AirAdvice.of("GOOD", ADVICE);
        ReadingAdvice hazardous = AirAdvice.of("HAZARDOUS", ADVICE);
        assertNotNull(good);
        assertNotNull(hazardous);
        assertFalse(good.headline.equals(hazardous.headline));
        Set<String> shared = new HashSet<>(good.tips);
        shared.retainAll(hazardous.tips);
        assertTrue("shared tips: " + shared, shared.isEmpty());
    }

    @Test
    public void severeCategories_sayStayIndoors_goodDoesNot() {
        for (String category : new String[]{"VERY_UNHEALTHY", "HAZARDOUS"}) {
            String text = all(AirAdvice.of(category, ADVICE));
            assertTrue(category, text.contains("indoors"));
            assertTrue(category, text.contains("mask"));
        }
        assertFalse(all(AirAdvice.of("GOOD", ADVICE)).contains("mask"));
    }

    private static String all(ReadingAdvice a) {
        return (a.headline + " " + String.join(" ", a.tips)).toLowerCase(Locale.ROOT);
    }
}
