package com.ecopulse.app.ui.plantation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.ecopulse.app.network.dto.RainOutlookDto;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.ui.common.AdviceStrings;
import com.google.gson.Gson;

import org.junit.Test;

/** Plain JVM test: the Plantation rain tip, checked against the real res/values/strings_advice.xml. */
public class RainTipTest {

    private static final String[] TIPS = AdviceStrings.array(AdviceStrings.arrayName(RainTip.TIPS_ARRAY));

    private static RainOutlookDto outlook(String level) {
        return new Gson().fromJson("{\"level\":\"" + level + "\",\"totalRainMm7d\":12.5}", RainOutlookDto.class);
    }

    @Test
    public void tipsArray_isAdviceRainOutlook_withOneTipPerLevel() {
        assertEquals("advice_rain_outlook", AdviceStrings.arrayName(RainTip.TIPS_ARRAY));
        assertNotNull(TIPS);
        assertEquals(RainTip.LEVELS.size(), TIPS.length);
    }

    @Test
    public void eachLevel_mapsToItsTip() {
        assertEquals("Rain is expected this week: a good time to plant, the soil will stay moist.",
                RainTip.of(outlook("WET"), TIPS));
        assertEquals("Some rain is expected this week: water new saplings if the soil dries out.",
                RainTip.of(outlook("MODERATE"), TIPS));
        assertEquals("Little rain is expected this week: water new saplings regularly.",
                RainTip.of(outlook("DRY"), TIPS));
    }

    @Test
    public void noOutlookOrUnknownLevel_noTip() {
        assertNull(RainTip.of(null, TIPS));
        assertNull(RainTip.of(new RainOutlookDto(), TIPS));   // level missing
        assertNull(RainTip.of(outlook("STORMY"), TIPS));
        assertNull(RainTip.of(outlook("wet"), TIPS));        // API values are upper case
        assertNull(RainTip.of(outlook("WET"), new String[0]));
    }

    @Test
    public void recommendations_parseRainOutlook_orNullWhenAbsentOrNull() {
        Gson gson = new Gson();
        RecommendationsDto wet = gson.fromJson("{\"region\":\"SINDH\",\"species\":[],"
                + "\"rainOutlook\":{\"level\":\"WET\",\"totalRainMm7d\":12.50}}", RecommendationsDto.class);
        assertNotNull(wet.getRainOutlook());
        assertEquals("WET", wet.getRainOutlook().getLevel());
        assertEquals(12.5, wet.getRainOutlook().getTotalRainMm7d(), 0.0001);

        RecommendationsDto none = gson.fromJson("{\"region\":\"SINDH\",\"rainOutlook\":null}",
                RecommendationsDto.class);
        assertNull(none.getRainOutlook());
        assertNull(RainTip.of(none.getRainOutlook(), TIPS));

        // An older server that does not send the field at all.
        assertNull(gson.fromJson("{\"region\":\"SINDH\"}", RecommendationsDto.class).getRainOutlook());
    }
}
