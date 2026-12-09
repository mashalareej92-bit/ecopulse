package com.ecopulse.app.ui.plantation;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.ecopulse.app.R;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Words and colours for the area-aware planting advice (P2 fit, reasons, planting places, soil). Plain Java, unit
 * tested. Unknown codes from a newer server give 0 / null, so the screen simply leaves that part out.
 */
public final class FitText {

    /** The soils a user can pick, in chip order; null is "not sure". */
    public static final List<String> SOILS = Collections.unmodifiableList(Arrays.asList(null, "SANDY", "LOAMY", "CLAY"));

    /** API values, in the order of R.array.plantation_context_labels. */
    public static final List<String> CONTEXTS = Collections.unmodifiableList(Arrays.asList(
            "ROADSIDE", "HOME_GARDEN", "PARK", "WATERSIDE"));

    private FitText() { }

    @StringRes
    public static int verdictLabel(@Nullable String fit) {
        if (fit == null) return 0;
        switch (fit) {
            case "GOOD_FIT": return R.string.plantation_fit_good;
            case "POSSIBLE": return R.string.plantation_fit_possible;
            case "NOT_RECOMMENDED_NOW": return R.string.plantation_fit_not_now;
            default: return 0;
        }
    }

    /** The chip colour: green, amber, red (the same as the water levels); 0 if unknown. */
    @ColorRes
    public static int verdictColor(@Nullable String fit) {
        if (fit == null) return 0;
        switch (fit) {
            case "GOOD_FIT": return R.color.water_normal;
            case "POSSIBLE": return R.color.water_caution;
            case "NOT_RECOMMENDED_NOW": return R.color.water_needs_testing;
            default: return 0;
        }
    }

    /** Text colour on that chip, for contrast. */
    @ColorRes
    public static int verdictTextColor(@Nullable String fit) {
        return "POSSIBLE".equals(fit) ? R.color.black : R.color.white;
    }

    @StringRes
    public static int reason(@Nullable String code) {
        if (code == null) return 0;
        switch (code) {
            case "SEASON_NOW": return R.string.plantation_reason_season_now;
            case "PLAN_AHEAD": return R.string.plantation_reason_plan_ahead;
            case "TOLERATES_POLLUTION": return R.string.plantation_reason_tolerates_pollution;
            case "SENSITIVE_TO_POLLUTION": return R.string.plantation_reason_sensitive_pollution;
            case "SUITS_SOIL": return R.string.plantation_reason_suits_soil;
            case "POOR_SOIL_MATCH": return R.string.plantation_reason_poor_soil;
            case "NEEDS_WATER_DRY_WEEK": return R.string.plantation_reason_needs_water_dry;
            case "DROUGHT_HARDY": return R.string.plantation_reason_drought_hardy;
            case "RAIN_EXPECTED": return R.string.plantation_reason_rain_expected;
            default: return 0;
        }
    }

    /** The string resources of the reasons we know, in the order given; unknown codes are left out. */
    @NonNull
    public static List<Integer> reasonStrings(@Nullable List<String> codes) {
        List<Integer> out = new ArrayList<>();
        if (codes == null) return out;
        for (String code : codes) {
            int res = reason(code);
            if (res != 0) out.add(res);
        }
        return out;
    }

    /** "Roadside, Home garden" from the codes and R.array.plantation_context_labels; unknown codes are left out. */
    @NonNull
    public static String contexts(@Nullable List<String> codes, @NonNull String[] labels) {
        if (codes == null) return "";
        List<String> names = new ArrayList<>();
        for (String code : codes) {
            int i = code == null ? -1 : CONTEXTS.indexOf(code);
            if (i >= 0 && i < labels.length) names.add(labels[i]);
        }
        return String.join(", ", names);
    }
}
