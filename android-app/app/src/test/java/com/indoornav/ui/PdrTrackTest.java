package com.indoornav.ui;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class PdrTrackTest {
    private static final long SECOND = 1_000_000_000L;
    private final PdrTrack track = new PdrTrack();

    @Test public void placesBatchedStepsUsingHistoricalHeadings() {
        track.counter(100, 0, (x, y) -> {});
        track.heading(SECOND, 90);
        track.heading(2 * SECOND, 0);
        track.stepDetected(SECOND);
        track.stepDetected(2 * SECOND);
        track.start(0, 0.7);
        List<double[]> path = new ArrayList<>();
        assertTrue(track.counter(102, 2 * SECOND, (x, y) -> path.add(new double[]{x, y})));
        assertEquals(2, track.steps());
        assertEquals(1.4, track.distance(), 0.0001);
        assertArrayEquals(new double[]{0.7, 0}, path.get(0), 0.0001);
        assertArrayEquals(new double[]{0.7, 0.7}, path.get(1), 0.0001);
        assertFalse(track.counter(102, 2 * SECOND, (x, y) -> fail()));
        assertFalse(track.counter(101, SECOND, (x, y) -> fail()));
    }

    @Test public void rebasesAndAcceptsOnlyDelayedEventsWithinTrackingWindow() {
        track.counter(100, 0, (x, y) -> {});
        track.start(SECOND, 1);
        track.heading(SECOND, 180);
        assertFalse(track.counter(1, 2 * SECOND, (x, y) -> fail()));
        track.finishAt(3 * SECOND);
        assertTrue(track.counter(2, 3 * SECOND, (x, y) -> {}));
        assertFalse(track.counter(3, 4 * SECOND, (x, y) -> fail()));
        assertEquals(1, track.steps());
        assertEquals(-1, track.y(), 0.0001);
        track.reset();
        assertEquals(0, track.steps());
        assertEquals(0, track.distance(), 0);
        assertEquals(0, track.y(), 0);
    }

    @Test public void countsDistanceWithoutInventingHeading() {
        track.counter(10, 0, (x, y) -> {});
        track.start(0, 1);
        track.heading(0, 45);
        assertTrue(track.counter(11, 3 * SECOND, (x, y) -> fail()));
        assertEquals(1, track.unplaced());
        assertEquals(1, track.distance(), 0);
        assertEquals(0, track.x(), 0);
    }
    @Test public void delayedBatchUsesDetectorTimesAcrossTurnAndIgnoresDuplicates() {
        track.counter(10, 0, (x, y) -> {});
        track.start(0, .9);
        track.heading(8 * SECOND, 0);
        track.heading(9 * SECOND, 90);
        track.stepDetected(8 * SECOND);
        track.stepDetected(8 * SECOND);
        track.stepDetected(9 * SECOND);
        assertTrue(track.counter(12, 9 * SECOND, (x, y) -> {}));
        assertFalse(track.counter(12, 9 * SECOND, (x, y) -> fail()));
        assertEquals(2, track.steps());
        assertEquals(.9, track.y(), .0001);
        assertEquals(.9, track.x(), .0001);
    }

    @Test public void fallbackDoesNotAssignBatchToIdleHeading() {
        track.counter(10, 0, (x, y) -> {});
        track.start(0, 1);
        track.heading(1 * SECOND, 180);
        track.heading(7 * SECOND, 0);
        track.heading(9 * SECOND, 0);
        track.counter(12, 10 * SECOND, (x, y) -> {});
        assertEquals(2, track.y(), .0001);
        assertEquals(0, track.unplaced());
    }
}
