package com.ecopulse.app.ui.water;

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

/** Plain JVM test: water advice, checked against the real res/values/strings_advice.xml. */
public class WaterAdviceTest {

    private static final String[][] ADVICE = AdviceStrings.inOrder(WaterLevelStyle.ADVICE_ARRAYS);

    @Test
    public void adviceArrays_oneArrayPerStatus_inStatusOrder() {
        assertEquals(WaterLevelStyle.LEVELS.size(), WaterLevelStyle.ADVICE_ARRAYS.length);
        for (int i = 0; i < WaterLevelStyle.LEVELS.size(); i++) {
            String expected = "advice_water_" + WaterLevelStyle.LEVELS.get(i).toLowerCase(Locale.ROOT);
            assertEquals(expected, AdviceStrings.arrayName(WaterLevelStyle.ADVICE_ARRAYS[i]));
        }
    }

    @Test
    public void everyStatus_hasHeadlineAndAtLeastTwoTips() {
        for (String status : WaterLevelStyle.LEVELS) {
            ReadingAdvice a = WaterAdvice.of(status, ADVICE);
            assertNotNull(status, a);
            assertFalse(status, a.headline.trim().isEmpty());
            assertTrue(status + " has " + a.tips.size() + " tips", a.tips.size() >= 2);
            assertTrue(status + " has " + a.tips.size() + " tips", a.tips.size() <= 3);
            for (String tip : a.tips) assertFalse(status, tip.trim().isEmpty());
        }
    }

    @Test
    public void unknownOrNull_noAdvice() {
        assertNull(WaterAdvice.of(null, ADVICE));
        assertNull(WaterAdvice.of("", ADVICE));
        assertNull(WaterAdvice.of("GOOD", ADVICE));     // not a water status; NORMAL is
        assertNull(WaterAdvice.of("normal", ADVICE));   // API values are upper case
    }

    @Test
    public void normalAndNeedsFurtherTesting_differ() {
        ReadingAdvice normal = WaterAdvice.of("NORMAL", ADVICE);
        ReadingAdvice worst = WaterAdvice.of("NEEDS_FURTHER_TESTING", ADVICE);
        assertNotNull(normal);
        assertNotNull(worst);
        assertFalse(normal.headline.equals(worst.headline));
        Set<String> shared = new HashSet<>(normal.tips);
        shared.retainAll(worst.tips);
        assertTrue("shared tips: " + shared, shared.isEmpty());
    }

    @Test
    public void intent_cautionSuggestsBoilingOrFiltering_worstSaysTestAndDoNotDrinkUntreated() {
        assertTrue(all(WaterAdvice.of("CAUTION", ADVICE)).contains("boil"));
        String worst = all(WaterAdvice.of("NEEDS_FURTHER_TESTING", ADVICE));
        assertTrue(worst.contains("do not drink"));
        assertTrue(worst.contains("tested"));
    }

    private static String all(ReadingAdvice a) {
        return (a.headline + " " + String.join(" ", a.tips)).toLowerCase(Locale.ROOT);
    }
}
