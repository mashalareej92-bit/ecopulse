package com.ecopulse.app.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.TextViewCompat;

import com.ecopulse.app.R;

/**
 * A severity label: a dot and a pale pill in the severity colour, with ink text, so it reads the same for
 * every colour and never relies on colour alone. Style: Widget.Ds.StatusChip.
 */
public class StatusChip extends AppCompatTextView {

    public StatusChip(@NonNull Context context) {
        this(context, null);
    }

    public StatusChip(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setTextColor(ContextCompat.getColor(context, R.color.ds_ink));
    }

    public void setStatus(@NonNull CharSequence label, @ColorInt int color) {
        setText(label);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(999));
        pill.setColor(ColorUtils.compositeColors(ColorUtils.setAlphaComponent(color, 36),
                ContextCompat.getColor(getContext(), R.color.ds_surface)));
        pill.setStroke(Math.round(dp(1)), ColorUtils.setAlphaComponent(color, 140));
        int left = getPaddingStart();
        int top = getPaddingTop();
        int right = getPaddingEnd();
        int bottom = getPaddingBottom();
        setBackground(pill);
        setPaddingRelative(left, top, right, bottom);

        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(color);
        dot.setSize(Math.round(dp(8)), Math.round(dp(8)));
        setCompoundDrawablePadding(Math.round(dp(8)));
        setCompoundDrawablesRelativeWithIntrinsicBounds(dot, null, null, null);
        TextViewCompat.setCompoundDrawableTintList(this, (ColorStateList) null);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
