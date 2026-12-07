package com.indoornav.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.indoornav.R;
import com.indoornav.model.WifiScanSample;

import java.util.ArrayList;
import java.util.List;

public class WifiScanAdapter extends RecyclerView.Adapter<WifiScanAdapter.WifiScanViewHolder> {

    private List<WifiScanSample> samples = new ArrayList<>();

    public void setSamples(List<WifiScanSample> samples) {
        this.samples = samples != null ? samples : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public WifiScanViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_wifi_scan, parent, false);
        return new WifiScanViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull WifiScanViewHolder holder, int position) {
        WifiScanSample s = samples.get(position);
        holder.tvSsid.setText(s.getSsid().isEmpty() ? "(Hidden Network)" : s.getSsid());
        holder.tvBssid.setText("BSSID: " + s.getBssid());
        String freshStr = s.isFresh() ? "Fresh Scan" : "Cached";
        holder.tvFreq.setText("Freq: " + (s.getFrequencyMhz() != null ? s.getFrequencyMhz() : 0) + " MHz • " + freshStr);
        holder.tvRssi.setText(s.getRssi() + " dBm");
        holder.pbSignal.setProgress(s.getSignalLevelPercent());
    }

    @Override
    public int getItemCount() {
        return samples.size();
    }

    static class WifiScanViewHolder extends RecyclerView.ViewHolder {
        final TextView tvSsid, tvBssid, tvFreq, tvRssi;
        final ProgressBar pbSignal;

        WifiScanViewHolder(@NonNull View itemView) {
            super(itemView);
            tvSsid = itemView.findViewById(R.id.itemWifiSsid);
            tvBssid = itemView.findViewById(R.id.itemWifiBssid);
            tvFreq = itemView.findViewById(R.id.itemWifiFreq);
            tvRssi = itemView.findViewById(R.id.itemWifiRssi);
            pbSignal = itemView.findViewById(R.id.itemWifiSignalProgress);
        }
    }
}
