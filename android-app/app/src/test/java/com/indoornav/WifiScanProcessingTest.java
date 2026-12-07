package com.indoornav;

import com.indoornav.model.WifiScanSample;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class WifiScanProcessingTest {

    @Test
    public void testRssiSignalLevelPercentage() {
        WifiScanSample s1 = new WifiScanSample("00:11:22:33:44:01", -30, 2412, "AP1", System.currentTimeMillis(), true);
        assertEquals(100, s1.getSignalLevelPercent()); // Maximum signal

        WifiScanSample s2 = new WifiScanSample("00:11:22:33:44:02", -100, 2437, "AP2", System.currentTimeMillis(), true);
        assertEquals(0, s2.getSignalLevelPercent()); // Minimum floor signal

        WifiScanSample s3 = new WifiScanSample("00:11:22:33:44:03", -65, 5180, "AP3", System.currentTimeMillis(), true);
        assertEquals(70, s3.getSignalLevelPercent()); // Typical indoor signal
    }

    @Test
    public void testSortByRssiDescending() {
        List<WifiScanSample> list = new ArrayList<>();
        list.add(new WifiScanSample("AP1", -80, 2412, "AP1", 1000L, true));
        list.add(new WifiScanSample("AP2", -45, 2437, "AP2", 1000L, true));
        list.add(new WifiScanSample("AP3", -60, 5180, "AP3", 1000L, true));

        list.sort((a, b) -> Integer.compare(b.getRssi(), a.getRssi()));

        assertEquals("AP2", list.get(0).getBssid()); // -45 dBm
        assertEquals("AP3", list.get(1).getBssid()); // -60 dBm
        assertEquals("AP1", list.get(2).getBssid()); // -80 dBm
    }
}
