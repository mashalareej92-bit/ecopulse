package com.ecopulse.app.ui.common;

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

import java.util.ArrayList;
import java.util.List;

/**
 * A small vertical bar chart drawn on a Canvas (no chart library): one bar per item, its value
 * text above the bar and its label below. Heights are relative to the largest value.
 * Callers set a contentDescription, because screen readers cannot read the drawing.
 */
public class BarChartView extends View {

    /** One bar: label under it, value for its height, valueText drawn above it. */
    public static final class Bar {
        final String label;
        final float value;
        final String valueText;

        public Bar(@NonNull String label, float value, @NonNull String valueText) {
            this.label = label;
            this.value = Math.max(0f, value);
            this.valueText = valueText;
        }
    }

    private static final float BAR_WIDTH_SHARE = 0.55f;

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();
    private final List<Bar> bars = new ArrayList<>();
    private final float gap;
    private final float cornerRadius;
    private final int defaultHeight;
    private float maxValue;

    public BarChartView(Context context) {
        this(context, null);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        gap = dp(4);
        cornerRadius = dp(4);
        defaultHeight = Math.round(dp(180));

        barPaint.setColor(ContextCompat.getColor(context, R.color.eco_secondary));
        valuePaint.setColor(ContextCompat.getColor(context, R.color.eco_on_surface));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(sp(11));
        labelPaint.setColor(ContextCompat.getColor(context, R.color.eco_on_surface_variant));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(sp(11));
        axisPaint.setColor(ContextCompat.getColor(context, R.color.eco_outline_variant));
        axisPaint.setStrokeWidth(dp(1));
    }

    public void setBars(@NonNull List<Bar> newBars) {
        bars.clear();
        bars.addAll(newBars);
        maxValue = 0f;
        for (Bar b : bars) maxValue = Math.max(maxValue, b.value);
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = resolveSize(defaultHeight + getPaddingTop() + getPaddingBottom(), heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int count = bars.size();
        if (count == 0) return;

        float left = getPaddingLeft();
        float right = getWidth() - getPaddingRight();
        float bottom = getHeight() - getPaddingBottom();
        // Room for the value text above the tallest bar and the label row below the axis.
        float chartTop = getPaddingTop() + valuePaint.getFontSpacing() + gap;
        float axisY = bottom - labelPaint.getFontSpacing() - gap;
        float usableHeight = Math.max(0f, axisY - chartTop);

        float slot = (right - left) / count;
        float barWidth = slot * BAR_WIDTH_SHARE;
        // All-zero data: no bars, but the values ("0.0") and labels are still drawn.
        float scale = maxValue > 0f ? usableHeight / maxValue : 0f;

        for (int i = 0; i < count; i++) {
            Bar bar = bars.get(i);
            float centerX = left + slot * (i + 0.5f);
            float barTop = axisY - bar.value * scale;

            if (axisY - barTop > 0.5f) {
                barRect.set(centerX - barWidth / 2f, barTop, centerX + barWidth / 2f, axisY);
                canvas.drawRoundRect(barRect, cornerRadius, cornerRadius, barPaint);
            }
            canvas.drawText(bar.valueText, centerX, barTop - gap, valuePaint);
            canvas.drawText(bar.label, centerX, bottom - labelPaint.descent(), labelPaint);
        }
        canvas.drawLine(left, axisY, right, axisY, axisPaint);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
    }
}
