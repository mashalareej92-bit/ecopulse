package com.ecopulse.app.ui.splash;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.ecopulse.app.R;

/**
 * The splash scene, drawn on a Canvas in the app palette: a sun rising behind generic hills and a generic city
 * skyline (no real landmark), soft air-flow lines drifting by, then a water droplet that falls and a leaf that
 * grows. {@link #setProgress} (0 to 1) is the only input, so the scene is a pure function of time and a static
 * final frame is simply progress 1. See {@link SplashTimeline} for what happens when.
 */
public class SplashSceneView extends View {

    /** Building widths and heights of the skyline, as fractions of its span and of the screen height. */
    private static final float[] BUILDING_W = {0.07f, 0.05f, 0.08f, 0.06f, 0.09f, 0.05f, 0.07f, 0.06f, 0.08f, 0.05f, 0.07f};
    private static final float[] BUILDING_H = {0.045f, 0.075f, 0.055f, 0.100f, 0.065f, 0.038f, 0.085f, 0.052f, 0.070f, 0.042f, 0.058f};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private float progress;

    public SplashSceneView(@NonNull Context context) {
        this(context, null);
    }

    public SplashSceneView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setProgress(float value) {
        progress = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    @ColorInt
    private int color(int res) {
        return ContextCompat.getColor(getContext(), res);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) return;
        float ground = h * SplashTimeline.GROUND;

        float dawn = SplashTimeline.sunrise(progress);
        float landscape = SplashTimeline.landscape(progress);
        float skyline = SplashTimeline.skyline(progress);

        // Sky: lichen at the top into paper at the horizon, a little darker before sunrise.
        paint.setShader(new LinearGradient(0, 0, 0, ground, color(R.color.ds_lichen), color(R.color.ds_paper),
                Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRect(0, 0, w, ground, paint);
        paint.setShader(null);
        paint.setColor(ColorUtils.setAlphaComponent(color(R.color.ds_ink), Math.round(46 * (1f - dawn))));
        canvas.drawRect(0, 0, w, ground, paint);

        drawSun(canvas, w, h, ground, dawn);
        drawFlow(canvas, w, ground);
        drawHills(canvas, w, ground, landscape);
        drawSkyline(canvas, w, h, ground, skyline);

        // Ground: paper, so the bases of the hills and buildings sit on a calm line.
        paint.setColor(color(R.color.ds_paper));
        canvas.drawRect(0, ground, w, h, paint);
        paint.setColor(color(R.color.ds_hairline));
        canvas.drawRect(0, ground, w, ground + dp(1), paint);

        drawSprout(canvas, w, h, ground);
    }

    private void drawSun(Canvas canvas, float w, float h, float ground, float t) {
        float radius = w * 0.15f;
        float restY = h * 0.36f;
        float cy = ground + radius * 1.1f + (restY - ground - radius * 1.1f) * t;
        float cx = w * 0.5f;
        int amber = color(R.color.ds_amber);
        paint.setShader(new RadialGradient(cx, cy, radius * 2.6f,
                ColorUtils.setAlphaComponent(amber, Math.round(90 * t)), ColorUtils.setAlphaComponent(amber, 0),
                Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius * 2.6f, paint);
        paint.setShader(null);
        paint.setColor(amber);
        canvas.drawCircle(cx, cy, radius, paint);
    }

    /** Three soft lines that drift sideways, fading in early and staying faint. */
    private void drawFlow(Canvas canvas, float w, float ground) {
        float alpha = SplashTimeline.flow(progress);
        if (alpha <= 0f) return;
        float drift = SplashTimeline.drift(progress) * w;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(dp(2));
        float[] ys = {0.16f, 0.27f, 0.40f};
        float[] amp = {dp(10), dp(14), dp(8)};
        float[] speed = {1f, 0.7f, 1.3f};
        for (int i = 0; i < ys.length; i++) {
            float y = ground * ys[i];
            float shift = (drift * speed[i]) % w;
            paint.setColor(ColorUtils.setAlphaComponent(i == 1 ? color(R.color.ds_tide) : color(R.color.ds_surface),
                    Math.round((i == 1 ? 70 : 150) * alpha)));
            path.reset();
            float x0 = -w * 0.2f + shift;
            path.moveTo(x0, y);
            for (int k = 0; k < 4; k++) {
                float seg = w * 0.35f;
                path.rQuadTo(seg / 2f, k % 2 == 0 ? -amp[i] : amp[i], seg, 0);
            }
            canvas.drawPath(path, paint);
            // The same line one screen to the left, so the drift never leaves a gap.
            canvas.save();
            canvas.translate(-w, 0);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
        paint.setStyle(Paint.Style.FILL);
    }

    private void drawHills(Canvas canvas, float w, float ground, float t) {
        float rise = (1f - t) * dp(28);
        drawHillLayer(canvas, w, ground + rise, ground * 0.085f, 0.0f, color(R.color.ds_tide), 70f * t);
        drawHillLayer(canvas, w, ground + rise * 1.4f, ground * 0.060f, 1.7f, color(R.color.ds_tide_deep), 120f * t);
    }

    private void drawHillLayer(Canvas canvas, float w, float base, float height, float phase, @ColorInt int c,
                               float alpha) {
        paint.setColor(ColorUtils.setAlphaComponent(c, Math.round(alpha)));
        path.reset();
        path.moveTo(0, base);
        int steps = 24;
        for (int i = 0; i <= steps; i++) {
            float x = w * i / steps;
            float y = base - height * (1.2f + (float) (Math.sin(i * 0.5 + phase) * 0.55
                    + Math.sin(i * 0.23 + phase * 2) * 0.35));
            path.lineTo(x, y);
        }
        path.lineTo(w, base);
        path.close();
        canvas.drawPath(path, paint);
    }

    /** A generic skyline of plain blocks that rises from the horizon. */
    private void drawSkyline(Canvas canvas, float w, float h, float ground, float t) {
        if (t <= 0f) return;
        paint.setColor(ColorUtils.setAlphaComponent(color(R.color.ds_ink), Math.round(225 * t)));
        float span = w * 0.84f;
        float total = 0f;
        for (float bw : BUILDING_W) total += bw;
        float x = (w - span) / 2f;
        for (int i = 0; i < BUILDING_W.length; i++) {
            float bw = span * BUILDING_W[i] / total;
            float bh = h * BUILDING_H[i] * t;
            canvas.drawRect(x, ground - bh, x + bw - dp(1.5f), ground + dp(2), paint);
            x += bw;
        }
    }

    /** A droplet falls onto the soil, a ripple spreads, and a stem with a leaf grows from the spot. */
    private void drawSprout(Canvas canvas, float w, float h, float ground) {
        float cx = w * 0.5f;
        float soil = h * SplashTimeline.SOIL;
        float fall = SplashTimeline.droplet(progress);
        float ripple = SplashTimeline.ripple(progress);
        float grow = SplashTimeline.sprout(progress);

        if (fall > 0f && fall < 1f) {
            float y = ground - h * 0.02f + (soil - ground + h * 0.02f) * fall;
            drawDrop(canvas, cx, y, dp(7), color(R.color.ds_tide));
        }
        if (ripple > 0f && ripple < 1f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(ColorUtils.setAlphaComponent(color(R.color.ds_tide), Math.round(150 * (1f - ripple))));
            canvas.drawOval(cx - dp(34) * ripple, soil - dp(8) * ripple, cx + dp(34) * ripple,
                    soil + dp(8) * ripple, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        if (grow > 0f) {
            float stemHeight = dp(40) * grow;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(dp(3));
            paint.setColor(color(R.color.ds_tide_deep));
            canvas.drawLine(cx, soil, cx, soil - stemHeight, paint);
            paint.setStyle(Paint.Style.FILL);
            drawLeaf(canvas, cx, soil - stemHeight * 0.85f, dp(30) * grow, -1f, color(R.color.ds_sev_good));
            if (grow > 0.55f) {
                drawLeaf(canvas, cx, soil - stemHeight * 0.55f, dp(22) * (grow - 0.55f) / 0.45f, 1f,
                        color(R.color.ds_tide_deep));
            }
        }
    }

    private void drawDrop(Canvas canvas, float cx, float cy, float r, @ColorInt int c) {
        paint.setColor(c);
        path.reset();
        path.moveTo(cx, cy - r * 2.2f);
        path.cubicTo(cx + r * 0.2f, cy - r * 1.3f, cx + r, cy - r * 0.6f, cx + r, cy);
        path.arcTo(cx - r, cy - r, cx + r, cy + r, 0f, 180f, false);
        path.cubicTo(cx - r, cy - r * 0.6f, cx - r * 0.2f, cy - r * 1.3f, cx, cy - r * 2.2f);
        path.close();
        canvas.drawPath(path, paint);
    }

    /** A pointed leaf leaning to one side ({@code side} -1 left, +1 right), growing from its stem end. */
    private void drawLeaf(Canvas canvas, float x, float y, float size, float side, @ColorInt int c) {
        if (size <= 0f) return;
        paint.setColor(c);
        path.reset();
        path.moveTo(x, y);
        path.cubicTo(x + side * size * 0.15f, y - size * 0.7f, x + side * size * 0.9f, y - size * 0.85f,
                x + side * size, y - size * 0.55f);
        path.cubicTo(x + side * size * 0.85f, y - size * 0.1f, x + side * size * 0.4f, y + size * 0.1f, x, y);
        path.close();
        canvas.drawPath(path, paint);
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }
}
