package com.indoornav.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class StepCounterSessionTest {
    @Test public void usesFirstReadingAsBaselineAndAcceptsDelayedBatchesOnce() {
        StepCounterSession session = new StepCounterSession();
        assertFalse(session.hasBaseline());
        session.accept(100, 10);
        assertTrue(session.hasBaseline());
        assertEquals(0, session.steps());
        session.accept(103, 30);
        assertEquals(StepCounterSession.Update.IGNORED, session.accept(102, 20));
        assertEquals(StepCounterSession.Update.IGNORED, session.accept(103, 30));
        assertEquals(3, session.steps());
        session.reset();
        session.accept(105, 40);
        assertEquals(2, session.steps());
    }

    @Test public void rebasesAfterHardwareResetWithoutLosingSessionSteps() {
        StepCounterSession session = new StepCounterSession();
        session.accept(120, 10);
        session.accept(124, 20);
        assertEquals(StepCounterSession.Update.RESET, session.accept(1, 30));
        session.accept(3, 40);
        assertEquals(6, session.steps());
    }

    @Test public void computesLengthOnlyForPositiveDistanceAndSteps() {
        assertEquals(0.75, StepCounterSession.calibratedLength(15, 20), 0);
        assertTrue(Double.isNaN(StepCounterSession.calibratedLength(15, 0)));
        assertTrue(Double.isNaN(StepCounterSession.calibratedLength(-1, 5)));
    }
}
