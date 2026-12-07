package com.indoornav.ui;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.indoornav.R;
import com.indoornav.model.ReferencePoint;
import com.indoornav.model.WifiScanSample;
import com.indoornav.viewmodel.FingerprintCollectorViewModel;
import com.indoornav.wifi.WifiScannerManager;

import java.util.List;

public class DataCollectionActivity extends AppCompatActivity {

    private FingerprintCollectorViewModel viewModel;
    private WifiScannerManager wifiScanner;

    private Spinner spinnerRefPoints;
    private TextView tvSampleCounter, tvCollectorStatus;
    private EditText targetInput;
    private ReferencePoint scanPoint;
    private int scanTarget = 25;
    private ProgressBar pbProgress;
    private Button btnScanOnce, btnUploadBatch;
    private RecyclerView rvScans;
    private WifiScanAdapter scanAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_data_collection);

        viewModel = new ViewModelProvider(this).get(FingerprintCollectorViewModel.class);
        wifiScanner = new WifiScannerManager(this);

        initViews();
        if (savedInstanceState != null) targetInput.setText(savedInstanceState.getString("scan_target"));
        setupListeners();
        observeViewModel();
    }

    private void initViews() {
        rvScans = findViewById(R.id.rvWifiScans);
        rvScans.setLayoutManager(new LinearLayoutManager(this));
        View controls = getLayoutInflater().inflate(R.layout.item_wifi_survey_controls, rvScans, false);
        spinnerRefPoints = controls.findViewById(R.id.spinnerRefPoints);
        tvSampleCounter = controls.findViewById(R.id.tvSampleCounter);
        tvCollectorStatus = controls.findViewById(R.id.tvCollectorStatus);
        pbProgress = controls.findViewById(R.id.pbSampleProgress);
        btnScanOnce = controls.findViewById(R.id.btnScanOnce);
        btnUploadBatch = controls.findViewById(R.id.btnUploadBatch);
        controls.findViewById(R.id.btnClearBatch).setOnClickListener(v -> confirmClearBatch());
        targetInput = controls.findViewById(R.id.editSampleTarget);

        RecyclerView.Adapter<RecyclerView.ViewHolder> header = new RecyclerView.Adapter<>() {
            @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
                return new RecyclerView.ViewHolder(controls) {};
            }

            @Override public void onBindViewHolder(RecyclerView.ViewHolder holder, int position) {}

            @Override public int getItemCount() { return 1; }
        };
        scanAdapter = new WifiScanAdapter();
        rvScans.setAdapter(new ConcatAdapter(header, scanAdapter));
    }

    private void confirmClearBatch() {
        ReferencePoint point = viewModel.getSelectedPoint().getValue();
        if (point == null) {
            tvCollectorStatus.setText("Choose a reference point first.");
            return;
        }
        if (wifiScanner.isScanning()) {
            tvCollectorStatus.setText("Wait for the current scan to finish.");
            return;
        }
        if (Boolean.TRUE.equals(viewModel.getIsUploading().getValue())) {
            tvCollectorStatus.setText("Wait for upload confirmation before clearing this batch.");
            return;
        }
        new AlertDialog.Builder(this)
                .setMessage("Delete all unsent scans for this reference point?")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (dialog, which) -> viewModel.clearBatch(point))
                .show();
    }

    private void setupListeners() {
        btnScanOnce.setOnClickListener(v -> {
            if (wifiScanner.isScanning()) return;
            scanPoint = viewModel.getSelectedPoint().getValue();
            if (scanPoint == null) {
                tvCollectorStatus.setText("Choose a reference point first.");
                return;
            }
            try {
                scanTarget = Integer.parseInt(targetInput.getText().toString());
            } catch (NumberFormatException error) {
                scanTarget = 25;
            }
            tvCollectorStatus.setText("Scanning Wi-Fi access points...");
            wifiScanner.startScan();
        });

        btnUploadBatch.setOnClickListener(v -> {
            viewModel.uploadAccumulatedReadings();
        });

        wifiScanner.setScanListener(new WifiScannerManager.ScanListener() {
            @Override
            public void onScanSuccess(List<WifiScanSample> scanResults, boolean isSimulated) {
                viewModel.addScanSample(scanPoint, scanResults, isSimulated, scanTarget);
            }

            @Override
            public void onScanThrottled(String message, List<WifiScanSample> cachedResults) {
                Toast.makeText(DataCollectionActivity.this, message, Toast.LENGTH_SHORT).show();
                viewModel.showDiagnosticScans(cachedResults);
            }

            @Override
            public void onScanError(String errorMessage) {
                tvCollectorStatus.setText("Error: " + errorMessage);
                Toast.makeText(DataCollectionActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });

        spinnerRefPoints.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                ReferencePoint p = (ReferencePoint) parent.getItemAtPosition(position);
                if (p != null) {
                    if (wifiScanner.isScanning() && p != scanPoint) wifiScanner.unregister();
                    viewModel.selectReferencePoint(p);
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void observeViewModel() {
        viewModel.getReferencePoints().observe(this, points -> {
            ArrayAdapter<ReferencePoint> adapter = new ArrayAdapter<>(this, R.layout.spinner_selection, points);
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            spinnerRefPoints.setAdapter(adapter);
        });

        viewModel.getLatestScanResults().observe(this, scans -> {
            scanAdapter.setSamples(scans);
        });

        viewModel.getCollectedSampleCount().observe(this, count -> {
            tvSampleCounter.setText("Fresh scans collected: " + count + " / " + pbProgress.getMax());
            pbProgress.setProgress(count != null ? count : 0);
        });

        viewModel.getTargetScans().observe(this, target -> {
            pbProgress.setMax(target);
            Integer count = viewModel.getCollectedSampleCount().getValue();
            if (count != null) tvSampleCounter.setText("Fresh scans collected: " + count + " / " + target);
        });
        viewModel.getStatusMessage().observe(this, msg -> {
            if (msg != null) tvCollectorStatus.setText(msg);
        });

        viewModel.getIsUploading().observe(this, isUploading -> {
            btnUploadBatch.setEnabled(!isUploading);
            btnUploadBatch.setText(isUploading ? "Uploading..." : "Upload Batch");
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("scan_target", targetInput.getText().toString());
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.refreshProgress();
    }

    @Override
    protected void onStop() {
        wifiScanner.unregister();
        super.onStop();
    }
}
