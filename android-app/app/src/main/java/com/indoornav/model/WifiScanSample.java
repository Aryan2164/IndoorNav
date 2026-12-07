package com.indoornav.model;

import java.io.Serializable;

public class WifiScanSample implements Serializable {
    private String bssid;
    private int rssi;
    private Integer frequencyMhz;
    private String ssid;
    private long timestampMillis;
    private boolean isFresh;
    private String scanUuid;
    private long observedAtMillis;

    public WifiScanSample() {}

    public WifiScanSample(String bssid, int rssi, Integer frequencyMhz, String ssid, long timestampMillis, boolean isFresh) {
        this.bssid = bssid;
        this.rssi = rssi;
        this.frequencyMhz = frequencyMhz;
        this.ssid = ssid;
        this.timestampMillis = timestampMillis;
        this.isFresh = isFresh;
    }

    public String getBssid() { return bssid; }
    public void setBssid(String bssid) { this.bssid = bssid; }
    public int getRssi() { return rssi; }
    public void setRssi(int rssi) { this.rssi = rssi; }
    public Integer getFrequencyMhz() { return frequencyMhz; }
    public void setFrequencyMhz(Integer frequencyMhz) { this.frequencyMhz = frequencyMhz; }
    public String getSsid() { return ssid; }
    public void setSsid(String ssid) { this.ssid = ssid; }
    public long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(long timestampMillis) { this.timestampMillis = timestampMillis; }
    public boolean isFresh() { return isFresh; }
    public void setFresh(boolean fresh) { isFresh = fresh; }

    public String getScanUuid() { return scanUuid; }
    public void setScanUuid(String value) { scanUuid = value; }
    public long getObservedAtMillis() { return observedAtMillis; }
    public void setObservedAtMillis(long value) { observedAtMillis = value; }

    public int getSignalLevelPercent() {
        // Map RSSI (-100 dBm to -30 dBm) to 0..100%
        return Math.max(0, Math.min(100, 2 * (rssi + 100)));
    }
}
