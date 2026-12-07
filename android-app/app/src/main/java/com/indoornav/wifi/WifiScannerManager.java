package com.indoornav.wifi;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.core.content.ContextCompat;

import com.indoornav.IndoorNavApp;
import com.indoornav.model.WifiScanSample;
import com.indoornav.util.PermissionHelper;

import java.util.*;

public class WifiScannerManager {

    private static final long TIMEOUT_MS = 12_000L;
    private static WifiScannerManager activeRequest;
    private static long lastAcceptedObservationMicros;
    private long requestedAtMicros;
    private boolean simulatedRequest;
    private final Runnable timeout = () -> {
        reportError("Wi-Fi scan timed out. Try again when Android permits another scan.");
    };

    public interface ScanListener {
        void onScanSuccess(List<WifiScanSample> scanResults, boolean isSimulated);
        void onScanThrottled(String message, List<WifiScanSample> cachedResults);
        void onScanError(String errorMessage);
    }

    private final Context context;
    private final WifiManager wifiManager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ScanListener listener;
    private boolean isReceiverRegistered = false;

    // Simulated Access Points for Demo Mode (matches backend demo building APs)
    private static final List<SimulatedAP> DEMO_APS = Arrays.asList(
            new SimulatedAP("00:11:22:33:44:01", "IndoorNav-AP1-Entrance", 2412, 5.0, 20.0),
            new SimulatedAP("00:11:22:33:44:02", "IndoorNav-AP2-West", 2437, 22.0, 20.0),
            new SimulatedAP("00:11:22:33:44:03", "IndoorNav-AP3-Center", 5180, 36.0, 20.0),
            new SimulatedAP("00:11:22:33:44:04", "IndoorNav-AP4-East", 5240, 50.0, 20.0),
            new SimulatedAP("00:11:22:33:44:05", "IndoorNav-AP5-Seminar", 2462, 22.0, 30.0),
            new SimulatedAP("00:11:22:33:44:06", "IndoorNav-AP6-Lab", 5745, 50.0, 30.0)
    );

    private static class SimulatedAP {
        final String bssid;
        final String ssid;
        final int freq;
        final double x;
        final double y;
        SimulatedAP(String b, String s, int f, double x, double y) {
            this.bssid = b; this.ssid = s; this.freq = f; this.x = x; this.y = y;
        }
    }

    private final BroadcastReceiver wifiScanReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            boolean success = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false);
            handleScanResultsAvailable(success);
        }
    };

    public WifiScannerManager(Context context) {
        this.context = context.getApplicationContext();
        this.wifiManager = (WifiManager) this.context.getSystemService(Context.WIFI_SERVICE);
    }

    public void setScanListener(ScanListener listener) {
        this.listener = listener;
    }

    private void register() {
        if (!isReceiverRegistered) {
            ContextCompat.registerReceiver(context, wifiScanReceiver,
                    new IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION), ContextCompat.RECEIVER_EXPORTED);
            isReceiverRegistered = true;
        }
    }

    public void unregister() {
        if (activeRequest == this) finishRequest();
        handler.removeCallbacksAndMessages(null);
    }

    private void finishRequest() {
        handler.removeCallbacks(timeout);
        if (activeRequest == this) activeRequest = null;
        if (isReceiverRegistered) {
            context.unregisterReceiver(wifiScanReceiver);
            isReceiverRegistered = false;
        }
    }

    public boolean isScanning() { return activeRequest == this; }

    @SuppressLint("MissingPermission")
    public void startScan() {
        if (activeRequest != null) {
            if (listener != null) listener.onScanThrottled("A scan is already running.", Collections.emptyList());
            return;
        }
        simulatedRequest = IndoorNavApp.getInstance().isDemoMode();
        if (simulatedRequest) {
            activeRequest = this;
            simulateDemoScan(22.0, 20.0);
            return;
        }
        if (!PermissionHelper.hasAllWifiPermissions(context)) {
            reportError("Grant Location and Nearby Wi-Fi permissions before scanning.");
            return;
        }
        if (!PermissionHelper.isLocationServiceEnabled(context)) {
            reportError("Enable Location Services before scanning.");
            return;
        }
        if (wifiManager == null || !wifiManager.isWifiEnabled()) {
            reportError("Enable Wi-Fi before scanning.");
            return;
        }
        activeRequest = this;
        requestedAtMicros = SystemClock.elapsedRealtimeNanos() / 1000L;
        try {
            register();
            if (wifiManager.startScan()) {
                handler.postDelayed(timeout, TIMEOUT_MS);
            } else {
                handleScanResultsAvailable(false);
            }
        } catch (SecurityException error) {
            reportError("Android denied the Wi-Fi scan. Check app permissions.");
        }
    }

    private void reportError(String message) {
        finishRequest();
        if (listener != null) listener.onScanError(message);
    }

    static boolean isFreshObservation(long observation, long requested, long lastAccepted, long now) {
        return observation >= requested && observation > lastAccepted && observation <= now;
    }

    @SuppressLint("MissingPermission")
    private void handleScanResultsAvailable(boolean isUpdated) {
        if (activeRequest != this || simulatedRequest) return;
        if (IndoorNavApp.getInstance().isDemoMode()) {
            finishRequest();
            return;
        }
        List<ScanResult> results;
        try {
            results = wifiManager.getScanResults();
        } catch (SecurityException error) {
            reportError("Android denied access to Wi-Fi scan results.");
            return;
        }
        long nowMicros = SystemClock.elapsedRealtimeNanos() / 1000L;
        long scanTime = System.currentTimeMillis();
        String scanId = UUID.randomUUID().toString();
        Map<String, WifiScanSample> samplesByAp = new HashMap<>();
        long newest = lastAcceptedObservationMicros;
        if (results != null) for (ScanResult result : results) {
            if (result.BSSID == null || result.level < -110 || result.level > -15) continue;
            String bssid = result.BSSID.trim().toLowerCase(Locale.ROOT);
            if (!bssid.matches("(?:[0-9a-f]{2}:){5}[0-9a-f]{2}")) continue;
            boolean fresh = isUpdated && isFreshObservation(result.timestamp, requestedAtMicros,
                    lastAcceptedObservationMicros, nowMicros);
            if (isUpdated && !fresh) continue;
            WifiScanSample sample = new WifiScanSample(
                    bssid, result.level, result.frequency, result.SSID == null ? "" : result.SSID, scanTime, fresh
            );
            sample.setScanUuid(scanId);
            if (result.timestamp > 0 && result.timestamp <= nowMicros) {
                sample.setObservedAtMillis(scanTime - (nowMicros - result.timestamp) / 1000L);
            }
            samplesByAp.merge(bssid, sample, (first, second) -> first.getRssi() >= second.getRssi() ? first : second);
            if (fresh) newest = Math.max(newest, result.timestamp);
        }
        List<WifiScanSample> samples = new ArrayList<>(samplesByAp.values());
        samples.sort(Comparator.comparingInt(WifiScanSample::getRssi).reversed());
        finishRequest();
        if (listener == null) return;
        if (!isUpdated) listener.onScanThrottled("Android did not refresh Wi-Fi results. Cached readings are diagnostic only.", samples);
        else if (samples.isEmpty()) listener.onScanError("No new Wi-Fi observations were received.");
        else {
            lastAcceptedObservationMicros = newest;
            listener.onScanSuccess(samples, false);
        }
    }

    private void simulateDemoScan(double userX, double userY) {
        handler.postDelayed(() -> {
            if (activeRequest != this) return;
            finishRequest();
            if (!IndoorNavApp.getInstance().isDemoMode()) return;
            String scanId = UUID.randomUUID().toString();
            long scanTime = System.currentTimeMillis();
            Random random = new Random();
            List<WifiScanSample> samples = new ArrayList<>();

            for (SimulatedAP ap : DEMO_APS) {
                double dist = Math.sqrt(Math.pow(userX - ap.x, 2) + Math.pow(userY - ap.y, 2));
                if (dist < 0.5) dist = 0.5;

                // Log-distance model: P(d) = P0 - 10*n*log10(d) + noise
                double p0 = -36.0;
                double n = 2.4;
                double wallLoss = (userY > 22 || userY < 18) != (ap.y > 22 || ap.y < 18) ? 6.0 : 0.0;
                double noise = random.nextGaussian() * 2.0;
                int rssi = (int) Math.round(p0 - (10.0 * n * Math.log10(dist)) - wallLoss + noise);
                rssi = Math.max(-95, Math.min(-30, rssi));

                WifiScanSample sample = new WifiScanSample(
                        ap.bssid,
                        rssi,
                        ap.freq,
                        ap.ssid,
                        scanTime, true
                );
                sample.setScanUuid(scanId);
                samples.add(sample);
            }

            samples.sort((a, b) -> Integer.compare(b.getRssi(), a.getRssi()));

            if (listener != null) {
                listener.onScanSuccess(samples, true);
            }
        }, 300);
    }
}
