package com.example.travelshare.view.feed;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.travelshare.R;

public class DiscoveryFeedFragment extends FeedFragment {
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        // Set empty state text for discovery feed
        updateEmptyStateText(
            getString(R.string.empty_discovery_title),
            getString(R.string.empty_discovery_message)
        );
        binding.layoutDiscoveryFilters.setVisibility(View.GONE);
    }
    
    @Override
    protected void loadFeed(boolean refresh) {
        // Load public photos from repository
        viewModel.loadPublicPhotos(refresh);
    }
}
