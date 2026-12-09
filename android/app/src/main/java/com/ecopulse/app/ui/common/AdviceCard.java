package com.ecopulse.app.ui.common;

import android.content.res.Resources;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.databinding.CardAdviceBinding;

/** Fills the advice card (layout/card_advice.xml) shared by the Air and Water screens. */
public final class AdviceCard {

    private AdviceCard() { }

    /** Reads the advice arrays (AirCategoryStyle / WaterLevelStyle.ADVICE_ARRAYS) once, in the same order. */
    @NonNull
    public static String[][] load(@NonNull Resources res, @NonNull int[] arrayIds) {
        String[][] out = new String[arrayIds.length][];
        for (int i = 0; i < arrayIds.length; i++) out[i] = res.getStringArray(arrayIds[i]);
        return out;
    }

    /** Shows the card with the advice, or hides it when there is none (no reading yet, unknown category). */
    public static void show(@NonNull CardAdviceBinding card, @Nullable ReadingAdvice advice) {
        card.getRoot().setVisibility(advice == null ? View.GONE : View.VISIBLE);
        if (advice == null) return;
        card.adviceHeadline.setText(advice.headline);
        card.adviceTips.setText(ReadingFormat.bullets(advice.tips));
    }
}
