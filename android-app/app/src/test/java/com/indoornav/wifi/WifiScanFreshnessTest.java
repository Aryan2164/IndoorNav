package com.indoornav.wifi;

import org.junit.Test;
import static org.junit.Assert.*;

public class WifiScanFreshnessTest {
    @Test public void requiresObservationFromCurrentRequest() {
        assertFalse(WifiScannerManager.isFreshObservation(8_000, 9_000, 7_000, 10_000));
        assertTrue(WifiScannerManager.isFreshObservation(9_100, 9_000, 7_000, 10_000));
    }

    @Test public void rejectsCachedDuplicateAndFutureObservation() {
        assertFalse(WifiScannerManager.isFreshObservation(9_100, 9_000, 9_100, 10_000));
        assertFalse(WifiScannerManager.isFreshObservation(10_001, 9_000, 9_100, 10_000));
    }
}
