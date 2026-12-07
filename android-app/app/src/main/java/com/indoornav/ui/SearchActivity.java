package com.indoornav.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.indoornav.R;
import com.indoornav.model.Room;
import com.indoornav.util.Constants;
import com.indoornav.viewmodel.SearchViewModel;

public class SearchActivity extends AppCompatActivity {

    private SearchViewModel viewModel;
    private EditText etSearch;
    private ImageButton btnClear;
    private ChipGroup chipGroup;
    private RecyclerView rvRooms;
    private TextView tvEmpty;
    private RoomAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        viewModel = new ViewModelProvider(this).get(SearchViewModel.class);

        initViews();
        setupListeners();
        observeViewModel();
    }

    private void initViews() {
        etSearch = findViewById(R.id.etSearchRoom);
        btnClear = findViewById(R.id.btnClearSearch);
        chipGroup = findViewById(R.id.chipGroupCategories);
        rvRooms = findViewById(R.id.rvRooms);
        tvEmpty = findViewById(R.id.tvEmptyRooms);

        rvRooms.setLayoutManager(new LinearLayoutManager(this));
        adapter = new RoomAdapter(room -> {
            Intent intent = new Intent(this, NavigationActivity.class);
            intent.putExtra(Constants.EXTRA_DESTINATION_ROOM_ID, room.getId());
            intent.putExtra(Constants.EXTRA_DESTINATION_NAME, room.getRoomName());
            startActivity(intent);
        });
        rvRooms.setAdapter(adapter);
    }

    private void setupListeners() {
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int count, int after) {
                String q = s.toString();
                btnClear.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                viewModel.filterByQuery(q);
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        btnClear.setOnClickListener(v -> etSearch.setText(""));

        chipGroup.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.chipAll) {
                viewModel.filterByCategory("ALL");
            } else if (checkedId == R.id.chipClassrooms) {
                viewModel.filterByCategory("CLASSROOM");
            } else if (checkedId == R.id.chipOffices) {
                viewModel.filterByCategory("OFFICE");
            } else if (checkedId == R.id.chipLabs) {
                viewModel.filterByCategory("LAB");
            } else if (checkedId == R.id.chipExits) {
                viewModel.filterByCategory("STAIRS");
            }
        });
    }

    private void observeViewModel() {
        String emptyMessage = tvEmpty.getText().toString();
        viewModel.getErrorMessage().observe(this, message ->
                tvEmpty.setText(message == null ? emptyMessage : message));
        viewModel.getFilteredRooms().observe(this, list -> {
            adapter.setRooms(list);
            tvEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
    }
}
