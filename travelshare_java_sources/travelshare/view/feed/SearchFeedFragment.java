package com.example.travelshare.view.feed;

import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.travelshare.R;
import com.example.travelshare.utils.Constants;

public class SearchFeedFragment extends FeedFragment {

    private String[] locationTypeValues;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateEmptyStateText(
                getString(R.string.empty_search_title),
                getString(R.string.empty_search_message)
        );
        setupFilters();
    }

    @Override
    protected void loadFeed(boolean refresh) {
        viewModel.loadPublicPhotos(refresh);
    }

    private void setupFilters() {
        binding.layoutDiscoveryFilters.setVisibility(View.VISIBLE);

        String[] locationTypeLabels = {
                getString(R.string.filter_all_types),
                getString(R.string.location_type_nature),
                getString(R.string.location_type_museum),
                getString(R.string.location_type_street),
                getString(R.string.location_type_shop),
                getString(R.string.location_type_restaurant),
                getString(R.string.location_type_monument),
                getString(R.string.location_type_other)
        };
        locationTypeValues = new String[]{
                "",
                Constants.LOCATION_TYPE_NATURE,
                Constants.LOCATION_TYPE_MUSEUM,
                Constants.LOCATION_TYPE_STREET,
                Constants.LOCATION_TYPE_SHOP,
                Constants.LOCATION_TYPE_RESTAURANT,
                Constants.LOCATION_TYPE_MONUMENT,
                Constants.LOCATION_TYPE_OTHER
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                locationTypeLabels
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerFilterType.setAdapter(adapter);

        binding.buttonApplyFilters.setOnClickListener(v -> applyFilters());
        binding.buttonClearFilters.setOnClickListener(v -> clearFilters());
        binding.editSearchQuery.setOnEditorActionListener((TextView v, int actionId, KeyEvent event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                applyFilters();
                return true;
            }
            return false;
        });
    }

    private void applyFilters() {
        String searchQuery = binding.editSearchQuery.getText() == null
                ? ""
                : binding.editSearchQuery.getText().toString().trim();
        String selectedType = locationTypeValues[binding.spinnerFilterType.getSelectedItemPosition()];
        viewModel.setDiscoveryFilters(searchQuery, selectedType);
        loadFeed(true);
    }

    private void clearFilters() {
        binding.editSearchQuery.setText("");
        binding.spinnerFilterType.setSelection(0);
        viewModel.setDiscoveryFilters("", "");
        loadFeed(true);
    }
}
