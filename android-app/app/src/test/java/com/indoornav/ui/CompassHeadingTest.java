package com.indoornav.ui;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class CompassHeadingTest {
    @Test public void smoothsAcrossNorthInBothDirections() {
        assertEquals(359.4, CompassHeading.smooth(359, 1), 0.0001);
        assertEquals(0.6, CompassHeading.smooth(1, 359), 0.0001);
        assertEquals(359, CompassHeading.smooth(Double.NaN, -1), 0);
    }

    @Test public void wrapsAndLabelsMagneticHeadings() {
        assertEquals(0, CompassHeading.normalize(360), 0);
        assertEquals("N", CompassHeading.cardinal(359));
        assertEquals("NE", CompassHeading.cardinal(45));
        assertEquals("E", CompassHeading.cardinal(90));
        assertEquals("S", CompassHeading.cardinal(180));
        assertEquals("W", CompassHeading.cardinal(-90));
    }
}
