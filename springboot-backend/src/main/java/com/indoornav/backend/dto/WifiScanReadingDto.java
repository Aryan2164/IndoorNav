package com.indoornav.backend.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class WifiScanReadingDto {

    @NotBlank(message = "BSSID is required")
    @Pattern(regexp = "^([0-9A-Fa-f]{2}[:-]){5}([0-9A-Fa-f]{2})$", message = "Invalid BSSID MAC format")
    private String bssid;

    @Min(value = -110, message = "RSSI must be >= -110 dBm")
    @Max(value = -15, message = "RSSI must be <= -15 dBm")
    private int rssi;

    private Integer frequencyMhz;
    @Size(max = 255)
    private String ssid;
    private Long observedAtMillis;
    private long timestampMillis;
    private String scanUuid;

    public WifiScanReadingDto() {}

    public WifiScanReadingDto(String bssid, int rssi, Integer frequencyMhz, String ssid) {
        this.bssid = bssid;
        this.rssi = rssi;
        this.frequencyMhz = frequencyMhz;
        this.ssid = ssid;
    }

    public String getBssid() { return bssid; }
    public void setBssid(String bssid) { this.bssid = bssid; }

    public int getRssi() { return rssi; }
    public void setRssi(int rssi) { this.rssi = rssi; }

    public Integer getFrequencyMhz() { return frequencyMhz; }
    public void setFrequencyMhz(Integer frequencyMhz) { this.frequencyMhz = frequencyMhz; }

    public String getSsid() { return ssid; }
    public void setSsid(String ssid) { this.ssid = ssid; }

    public Long getObservedAtMillis() { return observedAtMillis; }
    public void setObservedAtMillis(Long value) { observedAtMillis = value; }
    public long getTimestampMillis() { return timestampMillis; }
    public void setTimestampMillis(long timestampMillis) { this.timestampMillis = timestampMillis; }

    public String getScanUuid() { return scanUuid; }
    public void setScanUuid(String scanUuid) { this.scanUuid = scanUuid; }
}
