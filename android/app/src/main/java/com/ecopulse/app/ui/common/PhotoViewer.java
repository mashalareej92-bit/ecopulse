package com.ecopulse.app.ui.common;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.widget.ImageView;

import androidx.annotation.NonNull;

/** A full-screen look at a photo; a tap closes it. */
public final class PhotoViewer {

    private PhotoViewer() { }

    public static void show(@NonNull Context context, @NonNull Bitmap bitmap, @NonNull CharSequence description) {
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView image = new ImageView(context);
        image.setImageBitmap(bitmap);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setContentDescription(description);
        image.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(image);
        dialog.show();
    }
}
