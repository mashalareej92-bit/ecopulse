package com.ecopulse.app.ui.air;

import com.ecopulse.app.ui.common.ReadingAdvice;

/**
 * Plain-language advice for an air `category` (the six API values in {@link AirCategoryStyle#CATEGORIES}).
 * The text lives in res/values/strings_advice.xml and is passed in, as with AirCategoryStyle.label.
 * Plain Java, no Android imports, unit tested.
 */
public final class AirAdvice {

    private AirAdvice() { }

    /**
     * @param adviceByCategory one {headline, tip, tip, ...} array per category, in CATEGORIES order
     *                         (the arrays listed in {@link AirCategoryStyle#ADVICE_ARRAYS})
     * @return the advice, or null for a null or unknown category (then no card is shown)
     */
    public static ReadingAdvice of(String category, String[][] adviceByCategory) {
        return ReadingAdvice.forIndex(AirCategoryStyle.index(category), adviceByCategory);
    }
}
