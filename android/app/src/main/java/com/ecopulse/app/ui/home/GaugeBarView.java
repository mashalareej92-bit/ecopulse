package com.ecopulse.app.ui.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.ecopulse.app.R;

/**
 * The air gauge on Home: six rounded segments in the severity colours and a ring marker where the reading
 * sits (see {@link AirGauge}). The colour is never the only cue: the verdict word is next to it, and callers
 * set a contentDescription.
 */
public class GaugeBarView extends View {

    private static final int[] COLORS = {R.color.ds_sev_good, R.color.ds_sev_moderate, R.color.ds_sev_sensitive,
            R.color.ds_sev_unhealthy, R.color.ds_sev_very_unhealthy, R.color.ds_sev_hazardous};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float barHeight;
    private final float gap;
    private final float markerRadius;
    /** 0..1, or NaN for no marker. */
    private float fraction = Float.NaN;

    public GaugeBarView(@NonNull Context context) {
        this(context, null);
    }

    public GaugeBarView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        barHeight = dp(10);
        gap = dp(3);
        markerRadius = dp(9);
    }

    /** Moves the marker; NaN hides it. */
    public void setFraction(float value) {
        fraction = value;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Math.round(markerRadius * 2 + dp(4)));
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        int n = COLORS.length;
        float left = getPaddingLeft() + markerRadius;
        float right = getWidth() - getPaddingRight() - markerRadius;
        float centerY = getHeight() / 2f;
        float segment = (right - left - gap * (n - 1)) / n;
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < n; i++) {
            float x = left + i * (segment + gap);
            rect.set(x, centerY - barHeight / 2f, x + segment, centerY + barHeight / 2f);
            paint.setColor(ContextCompat.getColor(getContext(), COLORS[i]));
            canvas.drawRoundRect(rect, barHeight / 2f, barHeight / 2f, paint);
        }
        if (Float.isNaN(fraction)) return;
        // The fraction runs over the whole bar, gaps included.
        float x = left + Math.max(0f, Math.min(1f, fraction)) * (right - left);
        paint.setColor(ContextCompat.getColor(getContext(), R.color.ds_surface));
        canvas.drawCircle(x, centerY, markerRadius, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(3));
        paint.setColor(ContextCompat.getColor(getContext(), R.color.ds_ink));
        canvas.drawCircle(x, centerY, markerRadius - dp(1.5f), paint);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
