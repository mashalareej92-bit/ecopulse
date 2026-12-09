package com.ecopulse.app.ui.common;

import android.content.Context;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.widget.ImageViewCompat;
import androidx.core.content.ContextCompat;

import com.ecopulse.app.R;
import com.google.android.material.card.MaterialCardView;

/**
 * A selectable tile: optional icon above a label, hairline border, tide border and lichen fill when chosen.
 * The chosen state is also announced to screen readers (a tile is a radio button for them).
 */
public class ChoiceTile extends MaterialCardView {

    private final TextView title;
    @Nullable private final TextView detail;
    @Nullable private final ImageView icon;

    public ChoiceTile(@NonNull Context context, @DrawableRes int iconRes, @NonNull CharSequence label,
                      @Nullable CharSequence caption) {
        super(context, null, com.google.android.material.R.attr.materialCardViewStyle);
        // Same look as Widget.Ds.ChoiceTile, set in code because tiles are built from data.
        setCardBackgroundColor(ContextCompat.getColorStateList(context, R.color.ds_tile_background));
        setStrokeColor(ContextCompat.getColorStateList(context, R.color.ds_tile_stroke));
        setStrokeWidth(dp(1));
        setCardElevation(0);
        setRadius(getResources().getDimension(R.dimen.ds_radius));
        setCheckable(true);
        setClickable(true);
        setFocusable(true);
        setCheckedIcon(null);
        setMinimumHeight(dp(56));

        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(12);
        box.setPadding(pad, pad, pad, pad);

        if (iconRes != 0) {
            icon = new ImageView(context);
            icon.setImageResource(iconRes);
            icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            ImageViewCompat.setImageTintList(icon, ContextCompat.getColorStateList(context, R.color.ds_tide));
            box.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));
        } else {
            icon = null;
        }

        title = new TextView(context);
        title.setTextAppearance(R.style.TextAppearance_Ds_Subtitle);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        titleParams.topMargin = icon == null ? 0 : dp(8);
        title.setText(label);
        box.addView(title, titleParams);

        if (caption != null) {
            detail = new TextView(context);
            detail.setTextAppearance(R.style.TextAppearance_Ds_Caption);
            detail.setGravity(Gravity.CENTER);
            detail.setText(caption);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            p.topMargin = dp(4);
            box.addView(detail, p);
        } else {
            detail = null;
        }
        addView(box);
        setContentDescription(caption == null ? label : label + ". " + caption);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
