package com.ecopulse.app.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.ecopulse.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A small line chart drawn on a Canvas (no chart library), the line version of {@link BarChartView}:
 * one or more series over the same x positions, round-number gridlines on the y axis ({@link ChartScale})
 * and the x labels given by the caller (empty labels are skipped). NaN values leave a gap in the line.
 * Callers set a contentDescription, because screen readers cannot read the drawing.
 */
public class LineChartView extends View {

    /** One line: its colour and one value per x position. */
    public static final class Series {
        final int color;
        final float[] values;

        public Series(@ColorInt int color, @NonNull float[] values) {
            this.color = color;
            this.values = values.clone();
        }
    }

    /** Above this many points the dots are left out, so long histories stay a clean line. */
    private static final int MAX_POINTS_WITH_DOTS = 48;

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final List<Series> series = new ArrayList<>();
    private final List<String> xLabels = new ArrayList<>();
    private final float gap;
    private final float dotRadius;
    private final int defaultHeight;
    private ChartScale scale = ChartScale.of(Float.NaN, Float.NaN);
    private int pointCount;
    /** Real-time mode: x position (0..1) of each point and the labelled clock times; null in index mode. */
    @Nullable private float[] xFractions;
    private final List<TimeAxis.Tick> timeTicks = new ArrayList<>();

    public LineChartView(Context context) {
        this(context, null);
    }

    public LineChartView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LineChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        gap = dp(4);
        dotRadius = dp(2.5f);
        defaultHeight = Math.round(dp(200));

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2));
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        gridPaint.setColor(ContextCompat.getColor(context, R.color.ds_hairline));
        gridPaint.setStrokeWidth(dp(1));
        labelPaint.setColor(ContextCompat.getColor(context, R.color.ds_ink_soft));
        labelPaint.setTextSize(sp(12));
    }

    /**
     * Like {@link #setData}, but each point sits at its real time: {@code fractions} is its position from 0
     * (first reading) to 1 (last), and {@code ticks} are the round clock times that get a label.
     */
    public void setTimedData(@NonNull float[] fractions, @NonNull List<TimeAxis.Tick> ticks,
                             @NonNull List<Series> newSeries) {
        setData(java.util.Collections.<String>emptyList(), newSeries);
        xFractions = fractions.clone();
        timeTicks.clear();
        timeTicks.addAll(ticks);
        pointCount = fractions.length;
        invalidate();
    }

    /** Replaces the data. Every series should have one value per x label. */
    public void setData(@NonNull List<String> labels, @NonNull List<Series> newSeries) {
        xFractions = null;
        timeTicks.clear();
        xLabels.clear();
        xLabels.addAll(labels);
        series.clear();
        series.addAll(newSeries);
        pointCount = labels.size();
        float[][] all = new float[series.size()][];
        for (int i = 0; i < series.size(); i++) {
            all[i] = series.get(i).values;
            pointCount = Math.max(pointCount, series.get(i).values.length);
        }
        float[] range = ReadingFormat.range(all);
        scale = ChartScale.of(range[0], range[1]);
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
        if (pointCount == 0) return;
        Locale locale = Locale.getDefault();

        // Left margin wide enough for the widest gridline label.
        int ticks = scale.tickCount();
        float labelWidth = 0f;
        for (int i = 0; i < ticks; i++) {
            labelWidth = Math.max(labelWidth, labelPaint.measureText(scale.label(scale.tick(i), locale)));
        }
        float left = getPaddingLeft() + labelWidth + gap * 2;
        float right = getWidth() - getPaddingRight() - gap;
        float top = getPaddingTop() + labelPaint.getFontSpacing() / 2f;
        float bottom = getHeight() - getPaddingBottom() - labelPaint.getFontSpacing() - gap;
        if (right <= left || bottom <= top) return;
        float span = scale.max - scale.min;

        // Gridlines with their labels.
        labelPaint.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i < ticks; i++) {
            float value = scale.tick(i);
            float y = bottom - (value - scale.min) / span * (bottom - top);
            canvas.drawLine(left, y, right, y, gridPaint);
            canvas.drawText(scale.label(value, locale), left - gap,
                    y - (labelPaint.ascent() + labelPaint.descent()) / 2f, labelPaint);
        }

        // x labels, kept inside the view at both ends.
        float stepX = pointCount > 1 ? (right - left) / (pointCount - 1) : 0f;
        if (xFractions != null) {
            for (TimeAxis.Tick tick : timeTicks) {
                float x = left + tick.fraction * (right - left);
                float half = labelPaint.measureText(tick.label) / 2f;
                x = Math.max(left + half, Math.min(right - half, x));
                canvas.drawLine(left + tick.fraction * (right - left), bottom, left + tick.fraction * (right - left),
                        bottom + gap / 2f, gridPaint);
                labelPaint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText(tick.label, x, getHeight() - getPaddingBottom() - labelPaint.descent(), labelPaint);
            }
        }
        for (int i = 0; xFractions == null && i < xLabels.size(); i++) {
            String label = xLabels.get(i);
            if (label == null || label.isEmpty()) continue;
            float x = pointCount > 1 ? left + stepX * i : (left + right) / 2f;
            float half = labelPaint.measureText(label) / 2f;
            x = Math.max(left + half, Math.min(right - half, x));
            labelPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(label, x, getHeight() - getPaddingBottom() - labelPaint.descent(), labelPaint);
        }

        boolean dots = pointCount <= MAX_POINTS_WITH_DOTS;
        for (Series s : series) {
            linePaint.setColor(s.color);
            dotPaint.setColor(s.color);
            path.reset();
            boolean penDown = false;
            for (int i = 0; i < s.values.length; i++) {
                float v = s.values[i];
                if (Float.isNaN(v) || Float.isInfinite(v)) {
                    penDown = false;
                    continue;
                }
                float x = pointCount > 1 ? left + stepX * i : (left + right) / 2f;
                if (xFractions != null) {
                    float f = i < xFractions.length ? xFractions[i] : Float.NaN;
                    if (Float.isNaN(f)) {
                        penDown = false;
                        continue;
                    }
                    x = left + f * (right - left);
                }
                float y = bottom - (v - scale.min) / span * (bottom - top);
                if (penDown) path.lineTo(x, y); else path.moveTo(x, y);
                penDown = true;
                // A single point (or one between gaps) is invisible as a path, so always dot it then.
                boolean alone = (i == 0 || Float.isNaN(s.values[i - 1]))
                        && (i == s.values.length - 1 || Float.isNaN(s.values[i + 1]));
                if (dots || alone) canvas.drawCircle(x, y, dotRadius, dotPaint);
            }
            canvas.drawPath(path, linePaint);
        }
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    private float sp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, getResources().getDisplayMetrics());
    }
}
