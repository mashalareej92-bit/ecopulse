package com.ecopulse.app.ui.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.ecopulse.app.ui.map.HeatmapAggregator.Cell;
import com.ecopulse.app.ui.map.HeatmapAggregator.Intensity;
import com.ecopulse.app.ui.map.HeatmapAggregator.Point;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Plain JVM test of the on-device heatmap grid. */
public class HeatmapAggregatorTest {

    private static final double SIZE = 0.01;
    private static final double EPS = 1e-9;

    private static List<Cell> cells(Point... points) {
        return HeatmapAggregator.aggregate(Arrays.asList(points), SIZE);
    }

    private static Point p(double lat, double lon) {
        return new Point(lat, lon);
    }

    private static List<Point> repeat(Point point, int times) {
        return new ArrayList<>(Collections.nCopies(times, point));
    }

    @Test
    public void emptyList_givesNoCells() {
        assertTrue(HeatmapAggregator.aggregate(Collections.emptyList(), SIZE).isEmpty());
    }

    @Test
    public void oneReport_isOneLowCell_centredInItsCell() {
        List<Cell> result = cells(p(33.6844, 73.0479));

        assertEquals(1, result.size());
        Cell c = result.get(0);
        assertEquals(1, c.getCount());
        assertSame(Intensity.LOW, c.getIntensity());
        assertEquals(33.685, c.getCenterLat(), EPS); // cell 33.68..33.69
        assertEquals(73.045, c.getCenterLon(), EPS); // cell 73.04..73.05
    }

    @Test
    public void twoInTheSameCell_areOneMediumCell() {
        List<Cell> result = cells(p(33.6801, 73.0401), p(33.6899, 73.0499));

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).getCount());
        assertSame(Intensity.MEDIUM, result.get(0).getIntensity());
    }

    @Test
    public void twoOnOppositeSidesOfACellBorder_areTwoCells() {
        // The border between cells is latitude 33.69.
        List<Cell> result = cells(p(33.6899, 73.0450), p(33.6901, 73.0450));

        assertEquals(2, result.size());
        assertEquals(33.685, result.get(0).getCenterLat(), EPS);
        assertEquals(33.695, result.get(1).getCenterLat(), EPS);
        for (Cell c : result) assertEquals(1, c.getCount());
    }

    @Test
    public void pointExactlyOnABorder_belongsToTheCellStartingThere() {
        // 33.69 / 0.01 is 3368.9999999999995 in floating point; it must still be cell 3369.
        List<Cell> result = cells(p(33.69, 73.04), p(33.6950, 73.0450));

        assertEquals(1, result.size());
        assertEquals(2, result.get(0).getCount());
        assertEquals(33.695, result.get(0).getCenterLat(), EPS);
    }

    @Test
    public void negativeCoordinates_useFloor_soCellsDoNotOverlapAtZero() {
        // -0.005 is in cell -1 (-0.01..0), 0.005 in cell 0 (0..0.01).
        List<Cell> result = cells(p(-0.005, -0.005), p(0.005, 0.005), p(-0.001, -0.009));

        assertEquals(2, result.size());
        Cell southWest = result.get(1); // count 2 sorts last
        assertEquals(2, southWest.getCount());
        assertEquals(-0.005, southWest.getCenterLat(), EPS);
        assertEquals(-0.005, southWest.getCenterLon(), EPS);
        Cell northEast = result.get(0);
        assertEquals(0.005, northEast.getCenterLat(), EPS);
        assertEquals(0.005, northEast.getCenterLon(), EPS);
    }

    @Test
    public void negativeCity_southAmericaWestOfGreenwich() {
        // Lima, Peru: both coordinates negative.
        List<Cell> result = cells(p(-12.0464, -77.0428));
        assertEquals(-12.045, result.get(0).getCenterLat(), EPS);
        assertEquals(-77.045, result.get(0).getCenterLon(), EPS);
    }

    @Test
    public void threeInACell_isMedium() {
        List<Cell> result = HeatmapAggregator.aggregate(repeat(p(33.6844, 73.0479), 3), SIZE);
        assertEquals(3, result.get(0).getCount());
        assertSame(Intensity.MEDIUM, result.get(0).getIntensity());
    }

    @Test
    public void exactlyFourInACell_isHigh() {
        List<Cell> result = HeatmapAggregator.aggregate(repeat(p(33.6844, 73.0479), 4), SIZE);
        assertEquals(4, result.get(0).getCount());
        assertSame(Intensity.HIGH, result.get(0).getIntensity());
    }

    @Test
    public void intensityThresholds() {
        assertSame(Intensity.LOW, Intensity.forCount(1));
        assertSame(Intensity.MEDIUM, Intensity.forCount(2));
        assertSame(Intensity.MEDIUM, Intensity.forCount(3));
        assertSame(Intensity.HIGH, Intensity.forCount(4));
        assertSame(Intensity.HIGH, Intensity.forCount(250));
    }

    @Test
    public void cellsAreSortedByCount_soBusiestIsDrawnLast() {
        List<Point> points = new ArrayList<>(repeat(p(24.86, 67.00), 4)); // Karachi x4
        points.add(p(33.6844, 73.0479));                                   // Islamabad x1
        points.addAll(repeat(p(31.5204, 74.3587), 2));                     // Lahore x2

        List<Cell> result = HeatmapAggregator.aggregate(points, SIZE);

        assertEquals(3, result.size());
        assertEquals(1, result.get(0).getCount());
        assertEquals(2, result.get(1).getCount());
        assertEquals(4, result.get(2).getCount());
    }

    @Test
    public void otherCellSize_isRespected() {
        List<Cell> result = HeatmapAggregator.aggregate(
                Arrays.asList(p(33.61, 73.01), p(33.69, 73.09)), 0.1);
        assertEquals(1, result.size());
        assertEquals(33.65, result.get(0).getCenterLat(), EPS);
    }

    @Test
    public void invalidCoordinatesAreSkipped() {
        List<Cell> result = cells(p(Double.NaN, 73.0), p(33.0, Double.POSITIVE_INFINITY), p(33.6844, 73.0479));
        assertEquals(1, result.size());
        assertEquals(1, result.get(0).getCount());
    }

    @Test(expected = IllegalArgumentException.class)
    public void zeroCellSize_isRejected() {
        HeatmapAggregator.aggregate(Collections.singletonList(p(1, 1)), 0);
    }

    @Test
    public void averageCenter() {
        double[] c = HeatmapAggregator.averageCenter(Arrays.asList(p(30, 70), p(34, 74)));
        assertEquals(32, c[0], EPS);
        assertEquals(72, c[1], EPS);
        assertNull(HeatmapAggregator.averageCenter(Collections.emptyList()));
        assertNull(HeatmapAggregator.averageCenter(Collections.singletonList(p(Double.NaN, 1))));
    }
}
