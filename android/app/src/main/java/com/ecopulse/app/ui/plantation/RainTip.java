package com.ecopulse.app.ui.plantation;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;
import com.ecopulse.app.network.dto.RainOutlookDto;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The rain tip on the Plantation screen, from P2's rainOutlook. Plain Java, unit tested. */
public final class RainTip {

    /** API values of rainOutlook.level; same order as the items of R.array.advice_rain_outlook. */
    public static final List<String> LEVELS = Collections.unmodifiableList(Arrays.asList(
            "WET", "MODERATE", "DRY"));

    /** One tip per level, in LEVELS order (res/values/strings_advice.xml). */
    public static final int TIPS_ARRAY = R.array.advice_rain_outlook;

    private RainTip() { }

    /** The tip for this outlook, or null (show nothing) when there is no outlook or the level is unknown. */
    @Nullable
    public static String of(@Nullable RainOutlookDto outlook, @NonNull String[] tips) {
        if (outlook == null || outlook.getLevel() == null) return null;
        int i = LEVELS.indexOf(outlook.getLevel());
        return i >= 0 && i < tips.length ? tips[i] : null;
    }
}
