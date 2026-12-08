package com.ecopulse.app.ui.water;

import com.ecopulse.app.ui.common.ReadingAdvice;

/**
 * Plain-language advice for a water `status` (the three API values in {@link WaterLevelStyle#LEVELS}).
 * The text lives in res/values/strings_advice.xml and is passed in, as with WaterLevelStyle.levelLabel.
 * Plain Java, no Android imports, unit tested.
 */
public final class WaterAdvice {

    private WaterAdvice() { }

    /**
     * @param adviceByStatus one {headline, tip, tip, ...} array per status, in LEVELS order
     *                       (the arrays listed in {@link WaterLevelStyle#ADVICE_ARRAYS})
     * @return the advice, or null for a null or unknown status (then no card is shown)
     */
    public static ReadingAdvice of(String status, String[][] adviceByStatus) {
        return ReadingAdvice.forIndex(WaterLevelStyle.levelIndex(status), adviceByStatus);
    }
}
