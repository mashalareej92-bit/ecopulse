package com.ecopulse.app.ui.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The time axis of the 24 h charts: where each reading sits on the axis (by its real time, so unevenly spaced
 * readings are not stretched) and which round clock times get a label. Pakistan time. Plain Java, unit tested.
 */
public final class TimeAxis {

    /** A label at a position along the axis, 0 = first reading, 1 = last. */
    public static final class Tick {
        public final float fraction;
        @NonNull public final String label;

        Tick(float fraction, @NonNull String label) {
            this.fraction = fraction;
            this.label = label;
        }
    }

    private static final long HOUR = 3_600_000L;
    private static final long[] STEPS_HOURS = {1, 2, 3, 4, 6, 12, 24};
    private static final int MAX_TICKS = 5;

    private TimeAxis() { }

    /** ISO-8601 UTC text to epoch millis; Long.MIN_VALUE when missing or unreadable. */
    public static long millis(@Nullable String isoUtc) {
        if (isoUtc == null) return Long.MIN_VALUE;
        try {
            return Instant.parse(isoUtc).toEpochMilli();
        } catch (DateTimeParseException e) {
            return Long.MIN_VALUE;
        }
    }

    /**
     * Position of each time between the earliest and the latest usable one. A time that cannot be read gets
     * NaN (its point is left out of the line). With one usable time, or all the same, the point is in the middle.
     */
    @NonNull
    public static float[] fractions(@NonNull long[] times) {
        long min = Long.MAX_VALUE;
        long max = Long.MIN_VALUE;
        for (long t : times) {
            if (t == Long.MIN_VALUE) continue;
            min = Math.min(min, t);
            max = Math.max(max, t);
        }
        float[] out = new float[times.length];
        for (int i = 0; i < times.length; i++) {
            if (times[i] == Long.MIN_VALUE) out[i] = Float.NaN;
            else if (max == min) out[i] = 0.5f;
            else out[i] = (float) ((double) (times[i] - min) / (double) (max - min));
        }
        return out;
    }

    /**
     * Round clock labels ("3 PM", or "9 Dec" when a step is a day) inside [first, last]: the smallest step of
     * 1, 2, 3, 4, 6, 12 or 24 hours that gives at most five labels. A span under an hour (or a single time)
     * gets its start and end instead, as "h:mm a".
     */
    @NonNull
    public static List<Tick> ticks(@NonNull long[] times, @NonNull Locale locale) {
        long first = Long.MAX_VALUE;
        long last = Long.MIN_VALUE;
        for (long t : times) {
            if (t == Long.MIN_VALUE) continue;
            first = Math.min(first, t);
            last = Math.max(last, t);
        }
        List<Tick> ticks = new ArrayList<>();
        if (last == Long.MIN_VALUE) return ticks;
        long span = last - first;
        if (span < HOUR) {
            DateTimeFormatter exact = DateTimeFormatter.ofPattern(ReadingFormat.CHART_TIME, locale)
                    .withZone(PakistanTime.ZONE);
            ticks.add(new Tick(span == 0 ? 0.5f : 0f, exact.format(Instant.ofEpochMilli(first))));
            if (span > 0) ticks.add(new Tick(1f, exact.format(Instant.ofEpochMilli(last))));
            return ticks;
        }
        long stepHours = STEPS_HOURS[STEPS_HOURS.length - 1];
        for (long candidate : STEPS_HOURS) {
            if (span / (candidate * HOUR) + 1 <= MAX_TICKS) {
                stepHours = candidate;
                break;
            }
        }
        long step = stepHours * HOUR;
        long offset = PakistanTime.ZONE.getRules().getOffset(Instant.ofEpochMilli(first)).getTotalSeconds() * 1000L;
        // First round local time at or after the first reading (Pakistan has no daylight saving).
        long local = first + offset;
        long alignedLocal = ((local + step - 1) / step) * step;
        DateTimeFormatter hour = DateTimeFormatter.ofPattern(stepHours >= 24 ? "d MMM" : "h a", locale)
                .withZone(PakistanTime.ZONE);
        for (long t = alignedLocal - offset; t <= last; t += step) {
            ticks.add(new Tick((float) ((double) (t - first) / (double) span), hour.format(Instant.ofEpochMilli(t))));
        }
        return ticks;
    }

    /**
     * Which of {@code count} points to keep so at most {@code max} remain, spread evenly and always including
     * the first and the last. All of them when there are few enough.
     */
    @NonNull
    public static int[] thin(int count, int max) {
        if (count <= max || max < 2) {
            int[] all = new int[count];
            for (int i = 0; i < count; i++) all[i] = i;
            return all;
        }
        int[] kept = new int[max];
        for (int i = 0; i < max; i++) kept[i] = (int) Math.round((double) i * (count - 1) / (max - 1));
        return kept;
    }
}
