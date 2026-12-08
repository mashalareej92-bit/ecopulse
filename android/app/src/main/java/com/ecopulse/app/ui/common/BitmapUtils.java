package com.ecopulse.app.ui.common;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Memory-safe bitmap decoding for report photos. Always call off the main thread.
 * Every method returns null instead of throwing when the image cannot be read.
 */
public final class BitmapUtils {

    private BitmapUtils() { }

    /** Decodes a gallery image so its longest side is at most maxSide, upright per its EXIF orientation. */
    @Nullable
    @WorkerThread
    public static Bitmap decodeUri(@NonNull ContentResolver resolver, @NonNull Uri uri, int maxSide) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = resolver.openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = ImageDownscale.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSide);
            Bitmap sampled;
            try (InputStream in = resolver.openInputStream(uri)) {
                if (in == null) return null;
                sampled = BitmapFactory.decodeStream(in, null, options);
            }
            if (sampled == null) return null;
            return rotate(scaleToFit(sampled, maxSide), readRotation(resolver, uri));
        } catch (IOException | SecurityException | OutOfMemoryError e) {
            return null;
        }
    }

    /** Decodes downloaded image bytes so the longest side is at most maxSide. */
    @Nullable
    @WorkerThread
    public static Bitmap decodeBytes(@NonNull byte[] bytes, int maxSide) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = ImageDownscale.calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSide);
            Bitmap sampled = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
            return sampled == null ? null : scaleToFit(sampled, maxSide);
        } catch (OutOfMemoryError e) {
            return null;
        }
    }

    /** The exact final step after inSampleSize: scale so the longest side is at most maxSide. */
    @NonNull
    public static Bitmap scaleToFit(@NonNull Bitmap source, int maxSide) {
        int[] size = ImageDownscale.scaledSize(source.getWidth(), source.getHeight(), maxSide);
        if (size[0] == source.getWidth() && size[1] == source.getHeight()) return source;
        Bitmap scaled = Bitmap.createScaledBitmap(source, size[0], size[1], true);
        if (scaled != source) source.recycle();
        return scaled;
    }

    /**
     * JPEG bytes at the given quality; lowers the quality step by step if the result is still above
     * maxBytes (practically never at 1600 px). Returns the smallest attempt either way.
     */
    @NonNull
    public static byte[] toJpeg(@NonNull Bitmap bitmap, int quality, long maxBytes) {
        byte[] bytes;
        int q = quality;
        do {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out);
            bytes = out.toByteArray();
            q -= 15;
        } while (bytes.length > maxBytes && q >= 40);
        return bytes;
    }

    // Phone cameras often save photos sideways plus an EXIF "rotate" flag that BitmapFactory ignores.
    private static int readRotation(ContentResolver resolver, Uri uri) {
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) return 0;
            int orientation = new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90: return 90;
                case ExifInterface.ORIENTATION_ROTATE_180: return 180;
                case ExifInterface.ORIENTATION_ROTATE_270: return 270;
                default: return 0;
            }
        } catch (IOException | RuntimeException e) {
            return 0; // No EXIF (e.g. PNG) or unreadable: keep as decoded.
        }
    }

    private static Bitmap rotate(Bitmap source, int degrees) {
        if (degrees == 0) return source;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        Bitmap rotated = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
        if (rotated != source) source.recycle();
        return rotated;
    }
}
