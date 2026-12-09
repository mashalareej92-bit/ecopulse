package com.ecopulse.app.ui.map;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.ecopulse.app.R;
import com.ecopulse.app.ui.common.ReportCategoryIcons;

import java.util.HashMap;
import java.util.Map;

/**
 * Report markers: an ink pin with the category icon in white. The chosen one is larger, tide blue and ringed in
 * amber, so it stands out without relying on colour alone. Drawn once per category and state.
 */
final class MapPins {

    private static final int SIZE_DP = 40;
    private static final int SELECTED_SIZE_DP = 52;

    private final Context context;
    private final Resources resources;
    private final Map<String, Drawable> cache = new HashMap<>();

    MapPins(@NonNull Context context) {
        this.context = context.getApplicationContext();
        this.resources = this.context.getResources();
    }

    @NonNull
    Drawable pin(@Nullable String category, boolean selected) {
        String key = category + (selected ? "#selected" : "");
        Drawable cached = cache.get(key);
        if (cached != null) return cached;
        Drawable drawn = draw(category, selected);
        cache.put(key, drawn);
        return drawn;
    }

    private Drawable draw(@Nullable String category, boolean selected) {
        float density = resources.getDisplayMetrics().density;
        int size = Math.round((selected ? SELECTED_SIZE_DP : SIZE_DP) * density);
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float ring = selected ? 3 * density : 1.5f * density;
        float radius = size * 0.5f - ring;
        float cx = size / 2f;
        float cy = radius + ring;
        float tipY = size - 1;

        // Teardrop: a circle with a point at the bottom.
        Path path = new Path();
        path.addCircle(cx, cy, radius, Path.Direction.CW);
        Path tip = new Path();
        tip.moveTo(cx - radius * 0.62f, cy + radius * 0.78f);
        tip.lineTo(cx, tipY);
        tip.lineTo(cx + radius * 0.62f, cy + radius * 0.78f);
        tip.close();
        path.op(tip, Path.Op.UNION);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ContextCompat.getColor(context, selected ? R.color.ds_tide : R.color.ds_ink));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ring);
        paint.setColor(ContextCompat.getColor(context, selected ? R.color.ds_amber : R.color.ds_surface));
        canvas.drawPath(path, paint);

        Drawable icon = ContextCompat.getDrawable(context, ReportCategoryIcons.of(category));
        if (icon != null) {
            icon = DrawableCompat.wrap(icon.mutate());
            DrawableCompat.setTint(icon, ContextCompat.getColor(context, R.color.ds_surface));
            int half = Math.round(radius * 0.58f);
            icon.setBounds(Math.round(cx) - half, Math.round(cy) - half, Math.round(cx) + half, Math.round(cy) + half);
            icon.draw(canvas);
        }
        return new BitmapDrawable(resources, bitmap);
    }
}
