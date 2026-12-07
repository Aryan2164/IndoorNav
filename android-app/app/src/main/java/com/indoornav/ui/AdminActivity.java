package com.indoornav.ui;

import android.content.Intent;
import android.view.View;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import androidx.appcompat.app.AlertDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.indoornav.R;
import com.indoornav.IndoorNavApp;
import com.indoornav.viewmodel.AdminViewModel;

import java.util.Locale;
import java.util.Map;

public class AdminActivity extends AppCompatActivity {

    private AdminViewModel viewModel;
    private TextView tvModelStatus, tvModelDetails;
    private TextView tvAccuracy, tvMeanError, tvMedianError, tvP90Error;
    private Button btnRetrain, btnAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);

        viewModel = new ViewModelProvider(this).get(AdminViewModel.class);

        initViews();
        setupListeners();
        observeViewModel();
    }

    private void initViews() {
        tvModelStatus = findViewById(R.id.tvMlModelStatus);
        tvModelDetails = findViewById(R.id.tvMlModelDetails);
        tvAccuracy = findViewById(R.id.tvMetricAccuracy);
        tvMeanError = findViewById(R.id.tvMetricMeanError);
        tvMedianError = findViewById(R.id.tvMetricMedianError);
        tvP90Error = findViewById(R.id.tvMetricP90Error);
        btnRetrain = findViewById(R.id.btnRetrainModel);
        btnAccount = findViewById(R.id.btnSurveyAccount);

    }

    private void setupListeners() {
        btnAccount.setOnClickListener(v -> showSignIn());
        findViewById(R.id.btnSurveySignOut).setOnClickListener(v -> viewModel.signOut());
        btnRetrain.setOnClickListener(v -> viewModel.triggerRetraining());

        findViewById(R.id.cardOpenSurvey).setOnClickListener(v -> {
            startActivity(new Intent(this, DataCollectionActivity.class));
        });
    }

    private void observeViewModel() {
        IndoorNavApp app = IndoorNavApp.getInstance();
        TextView accountStatus = findViewById(R.id.tvSurveyAccountStatus);
        View signOut = findViewById(R.id.btnSurveySignOut);
        viewModel.getAccountStatus().observe(this, message -> {
            accountStatus.setText(message);
            boolean signedIn = !app.getAuthUsername().isEmpty();
            btnAccount.setVisibility(signedIn ? View.GONE : View.VISIBLE);
            signOut.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        });
        viewModel.getSigningIn().observe(this, busy -> btnAccount.setEnabled(!busy));
        Button download = findViewById(R.id.btnDownloadOfflineModel);
        TextView offlineStatus = findViewById(R.id.tvOfflineModelStatus);
        download.setOnClickListener(v -> viewModel.downloadOfflineModel());
        Button floorDownload = findViewById(R.id.btnDownloadOfflineFloor);
        TextView floorStatus = findViewById(R.id.tvOfflineFloorStatus);
        floorDownload.setOnClickListener(v -> viewModel.downloadOfflineFloor());
        viewModel.getOfflineFloorStatus().observe(this, floorStatus::setText);
        app.observeSelectedFloor().observe(this, floor -> {
            download.setEnabled(floor != null && !Boolean.TRUE.equals(viewModel.getDownloadingOfflineModel().getValue()));
            floorDownload.setEnabled(floor != null);
            viewModel.refreshOfflineFloor();
            viewModel.refreshOfflineModel();
        });
        viewModel.getDownloadingOfflineModel().observe(this, pending ->
                download.setEnabled(!Boolean.TRUE.equals(pending) && app.getSelectedFloor() != null));
        viewModel.getOfflineStatus().observe(this, offlineStatus::setText);

        viewModel.getMlStatus().observe(this, status -> {
            if (status != null && Boolean.TRUE.equals(status.get("model_loaded"))) {
                tvModelStatus.setText("Model: K-Nearest Neighbors (KNN, k=" + status.get("k_neighbors") + ")");
                tvModelDetails.setText("Features: " + status.get("total_known_bssids") + " Known APs • " +
                        status.get("total_reference_points") + " Calibration Points");
            } else {
                tvModelStatus.setText("No active model for selected floor");
                tvModelDetails.setText("Select a floor and train its model, or check the service connection.");
            }
        });

        viewModel.getMlMetrics().observe(this, metrics -> {
            tvAccuracy.setText(formatMetric(metrics, "accuracy", "%.1f%%", 100));
            tvMeanError.setText(formatMetric(metrics, "mean_error_meters", "%.2f m", 1));
            tvMedianError.setText(formatMetric(metrics, "median_error_meters", "%.2f m", 1));
            tvP90Error.setText(formatMetric(metrics, "p90_error_meters", "%.2f m", 1));
            if (metrics != null && metrics.get("evaluation_limitation") instanceof String explanation) {
                tvModelDetails.setText(explanation);
            }
        });

        viewModel.getIsTraining().observe(this, isTraining -> {
            btnRetrain.setEnabled(!isTraining);
            btnRetrain.setText(isTraining ? "Retraining in progress..." : "Retrain KNN Positioning Model");
        });

        viewModel.getActionMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private String formatMetric(Map<String, Object> metrics, String name, String pattern, double scale) {
        Object value = metrics == null ? null : metrics.get(name);
        return value instanceof Number ? String.format(Locale.US, pattern, ((Number) value).doubleValue() * scale) : "?";
    }

    private void showSignIn() {
        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.VERTICAL);
        EditText username = new EditText(this);
        username.setHint("Username");
        username.setSingleLine();
        EditText password = new EditText(this);
        password.setHint("Password");
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        fields.addView(username);
        fields.addView(password);
        new AlertDialog.Builder(this).setTitle("IndoorNav account").setView(fields)
                .setPositiveButton("Sign In", (dialog, which) -> viewModel.signIn(
                        username.getText().toString().trim(), password.getText().toString()))
                .setNegativeButton("Cancel", null).show();
    }
}