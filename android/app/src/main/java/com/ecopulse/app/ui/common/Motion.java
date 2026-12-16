package com.ecopulse.app.ui.common;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.ecopulse.app.R;

import java.util.function.DoubleFunction;

/**
 * The few animations of the design system. All of them do nothing when the user has turned animations off
 * in the system settings.
 */
public final class Motion {

    private static final long ENTER_MS = 240;
    private static final long COUNT_MS = 600;

    private Motion() { }

    /** Fade in and rise a little; for content appearing the first time. */
    public static void enter(@NonNull View view, int order) {
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        view.setAlpha(0f);
        view.setTranslationY(view.getResources().getDimension(R.dimen.ds_space_3));
        view.animate().alpha(1f).translationY(0f).setDuration(ENTER_MS).setStartDelay(order * 40L)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Counts up to the value; the final text is set at once when animations are off. */
    public static void countUp(@NonNull TextView view, double value, @NonNull DoubleFunction<String> format) {
        view.setText(format.apply(value));
        if (!ValueAnimator.areAnimatorsEnabled()) return;
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(COUNT_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> view.setText(format.apply(value * (float) a.getAnimatedValue())));
        animator.start();
    }

    /** The gentle pulse of a loading skeleton while it is visible. */
    public static void pulse(@NonNull View skeleton, boolean visible) {
        skeleton.setVisibility(visible ? View.VISIBLE : View.GONE);
        Object running = skeleton.getTag(R.id.ds_pulse);
        if (!visible) {
            if (running != null) ((ObjectAnimator) running).cancel();
            skeleton.setTag(R.id.ds_pulse, null);
            skeleton.setAlpha(1f);
            return;
        }
        if (running != null || !ValueAnimator.areAnimatorsEnabled()) return;
        ObjectAnimator pulse = ObjectAnimator.ofFloat(skeleton, View.ALPHA, 1f, 0.45f);
        pulse.setDuration(800);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.start();
        skeleton.setTag(R.id.ds_pulse, pulse);
    }
}
