package com.indoornav.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class AccelStepDetectorTest {
    @Test public void stationaryNoiseDoesNotCountAsWalking() {
        AccelStepDetector detector = new AccelStepDetector();
        for (int i = 1; i <= 500; i++) {
            assertEquals(-1, detector.sample(i * 20_000_000L, 9.81 + .15 * Math.sin(i)));
        }
    }

    @Test public void detectsWalkingPeaksAndUsesTimestampedHeadingAcrossTurn() {
        AccelStepDetector detector = new AccelStepDetector();
        PdrTrack track = new PdrTrack();
        track.start(0, .70);
        long turn = 3_000_000_000L;
        for (int i = 1; i < 300; i++) {
            long time = i * 20_000_000L;
            track.heading(time, time < turn ? 0 : 90);
            double magnitude = i < 50 ? 9.81 : 9.81 + 2.4 * Math.sin((i - 50) * 2 * Math.PI / 28);
            long peak = detector.sample(time, magnitude);
            if (peak > 0) track.liveStep(peak, (timestamp, x, y) -> {});
        }
        assertTrue(track.steps() >= 8 && track.steps() <= 9);
        assertTrue("northbound before turn", track.y() >= 2.1);
        assertTrue("eastbound after turn", track.x() >= 2.8);
        assertEquals(0, track.unplaced());
        assertFalse(track.liveStep(1, (time, x, y) -> fail("Duplicate movement")));
    }

    @Test public void interpolatesHeadingAcrossNorthAtTheStepTimestamp() {
        PdrTrack track = new PdrTrack();
        track.start(0, .7);
        track.heading(100_000_000, 350);
        track.heading(300_000_000, 10);
        assertTrue(track.liveStep(200_000_000, (time, x, y) -> {}));
        assertEquals(0, track.x(), .000001);
        assertEquals(.7, track.y(), .000001);
    }
}
