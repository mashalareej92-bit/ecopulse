package com.ecopulse.app.ui.map;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.ReportDto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the reports heatmap on the device (the server-side M5 is not built in v1): reports are
 * grouped into square grid cells of {@code cellSizeDeg} degrees, and each cell gets a count and
 * an intensity. Plain Java (no Android classes), so it is unit-tested on the JVM.
 */
public final class HeatmapAggregator {

    /** About 1.1 km north-south; a bit less east-west at Pakistan's latitudes. */
    public static final double DEFAULT_CELL_SIZE_DEG = 0.01;

    /**
     * Guards against floating-point error at cell borders: 33.69 / 0.01 is 3368.9999999999995, and
     * without this 33.69 would land in the cell *below* its border. Far smaller than any real GPS step.
     */
    private static final double BORDER_EPSILON = 1e-9;

    /** LOW = 1 report, MEDIUM = 2-3, HIGH = 4 or more. */
    public enum Intensity {
        LOW, MEDIUM, HIGH;

        @NonNull
        public static Intensity forCount(int count) {
            if (count >= 4) return HIGH;
            if (count >= 2) return MEDIUM;
            return LOW;
        }
    }

    /** One position to aggregate. */
    public static final class Point {
        final double lat;
        final double lon;

        public Point(double lat, double lon) {
            this.lat = lat;
            this.lon = lon;
        }
    }

    /** One grid cell with at least one report. */
    public static final class Cell {
        private final double centerLat;
        private final double centerLon;
        private final int count;
        private final Intensity intensity;

        Cell(double centerLat, double centerLon, int count) {
            this.centerLat = centerLat;
            this.centerLon = centerLon;
            this.count = count;
            this.intensity = Intensity.forCount(count);
        }

        public double getCenterLat() { return centerLat; }
        public double getCenterLon() { return centerLon; }
        public int getCount() { return count; }
        @NonNull public Intensity getIntensity() { return intensity; }
    }

    private HeatmapAggregator() { }

    /** Reports to cells with the default 0.01° grid. */
    @NonNull
    public static List<Cell> fromReports(@NonNull List<ReportDto> reports) {
        return aggregate(toPoints(reports), DEFAULT_CELL_SIZE_DEG);
    }

    /**
     * Cells for the points, sorted by count (lowest first, so the busiest cells are drawn on top),
     * then by row and column so the order is always the same. Points with NaN or infinite
     * coordinates are skipped.
     */
    @NonNull
    public static List<Cell> aggregate(@NonNull List<Point> points, double cellSizeDeg) {
        if (!(cellSizeDeg > 0) || Double.isInfinite(cellSizeDeg)) {
            throw new IllegalArgumentException("cellSizeDeg must be a positive number");
        }
        Map<CellKey, Integer> counts = new HashMap<>();
        for (Point p : points) {
            if (!isFinite(p.lat) || !isFinite(p.lon)) continue;
            CellKey key = new CellKey(index(p.lat, cellSizeDeg), index(p.lon, cellSizeDeg));
            Integer current = counts.get(key);
            counts.put(key, current == null ? 1 : current + 1);
        }

        List<Map.Entry<CellKey, Integer>> entries = new ArrayList<>(counts.entrySet());
        Collections.sort(entries, Comparator
                .comparingInt((Map.Entry<CellKey, Integer> e) -> e.getValue())
                .thenComparingLong(e -> e.getKey().row)
                .thenComparingLong(e -> e.getKey().col));

        List<Cell> cells = new ArrayList<>(entries.size());
        for (Map.Entry<CellKey, Integer> e : entries) {
            cells.add(new Cell((e.getKey().row + 0.5) * cellSizeDeg,
                    (e.getKey().col + 0.5) * cellSizeDeg, e.getValue()));
        }
        return cells;
    }

    /** Plain average of the positions ({lat, lon}), or null when there are none. Used to centre the map. */
    @Nullable
    public static double[] averageCenter(@NonNull List<Point> points) {
        double lat = 0;
        double lon = 0;
        int n = 0;
        for (Point p : points) {
            if (!isFinite(p.lat) || !isFinite(p.lon)) continue;
            lat += p.lat;
            lon += p.lon;
            n++;
        }
        return n == 0 ? null : new double[]{lat / n, lon / n};
    }

    @NonNull
    public static List<Point> toPoints(@NonNull List<ReportDto> reports) {
        List<Point> points = new ArrayList<>(reports.size());
        for (ReportDto r : reports) points.add(new Point(r.getLatitude(), r.getLongitude()));
        return points;
    }

    /** floor(value / size): negative coordinates get negative indexes, so cells never overlap at 0. */
    static long index(double value, double size) {
        return (long) Math.floor(value / size + BORDER_EPSILON);
    }

    private static boolean isFinite(double v) {
        return !Double.isNaN(v) && !Double.isInfinite(v);
    }

    private static final class CellKey {
        final long row;
        final long col;

        CellKey(long row, long col) {
            this.row = row;
            this.col = col;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof CellKey)) return false;
            CellKey k = (CellKey) o;
            return row == k.row && col == k.col;
        }

        @Override
        public int hashCode() {
            return 31 * Long.hashCode(row) + Long.hashCode(col);
        }
    }
}
