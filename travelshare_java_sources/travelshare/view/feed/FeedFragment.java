package com.example.travelshare.view.feed;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.travelshare.R;
import com.example.travelshare.adapter.PhotoFeedAdapter;
import com.example.travelshare.databinding.FragmentFeedBinding;
import com.example.travelshare.model.Photo;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.profile.UserProfileActivity;
import com.example.travelshare.viewmodel.FeedViewModel;

public abstract class FeedFragment extends Fragment implements PhotoFeedAdapter.OnPhotoClickListener {
    
    protected FragmentFeedBinding binding;
    protected FeedViewModel viewModel;
    protected PhotoFeedAdapter adapter;
    
    private boolean isLoadingMore = false;
    
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentFeedBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        viewModel = new ViewModelProvider(this).get(FeedViewModel.class);
        
        setupRecyclerView();
        setupSwipeRefresh();
        setupObservers();
        
        // Load initial data
        loadFeed(false);
    }
    
    private void setupRecyclerView() {
        adapter = new PhotoFeedAdapter(this);
        
        LinearLayoutManager layoutManager = new LinearLayoutManager(requireContext());
        binding.recyclerPhotos.setLayoutManager(layoutManager);
        binding.recyclerPhotos.setAdapter(adapter);
        
        // Setup pagination scroll listener
        binding.recyclerPhotos.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                super.onScrolled(recyclerView, dx, dy);
                
                if (dy <= 0) return; // Only trigger on scroll down
                
                LinearLayoutManager layoutManager = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (layoutManager == null) return;
                
                int visibleItemCount = layoutManager.getChildCount();
                int totalItemCount = layoutManager.getItemCount();
                int firstVisibleItemPosition = layoutManager.findFirstVisibleItemPosition();
                
                // Load more when reaching bottom (5 items before end)
                Boolean hasMore = viewModel.getHasMore().getValue();
                if (!isLoadingMore && hasMore != null && hasMore) {
                    if ((visibleItemCount + firstVisibleItemPosition) >= totalItemCount - 5) {
                        isLoadingMore = true;
                        loadFeed(false);
                    }
                }
            }
        });
    }
    
    private void setupSwipeRefresh() {
        binding.swipeRefresh.setOnRefreshListener(() -> {
            isLoadingMore = false;
            loadFeed(true);
        });
    }
    
    private void setupObservers() {
        // Observe feed state
        viewModel.getFeedState().observe(getViewLifecycleOwner(), state -> {
            switch (state) {
                case LOADING:
                    showLoading(true);
                    showEmptyState(false);
                    binding.swipeRefresh.setRefreshing(false);
                    isLoadingMore = false;
                    break;
                    
                case REFRESHING:
                    binding.swipeRefresh.setRefreshing(true);
                    showEmptyState(false);
                    isLoadingMore = false;
                    break;
                    
                case LOAD_MORE:
                    // Loading more - keep current state, just add progress at bottom
                    showLoading(false);
                    binding.swipeRefresh.setRefreshing(false);
                    break;
                    
                case IDLE:
                    showLoading(false);
                    binding.swipeRefresh.setRefreshing(false);
                    isLoadingMore = false;
                    break;
                    
                case ERROR:
                    showLoading(false);
                    binding.swipeRefresh.setRefreshing(false);
                    isLoadingMore = false;
                    break;
            }
        });
        
        // Observe photos
        viewModel.getPhotos().observe(getViewLifecycleOwner(), photos -> {
            if (photos != null) {
                adapter.setPhotos(photos);
                
                // Show empty state if no photos
                if (photos.isEmpty()) {
                    showEmptyState(true);
                } else {
                    showEmptyState(false);
                }
            }
        });
        
        // Observe errors
        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), errorMessage -> {
            if (errorMessage != null && !errorMessage.isEmpty()) {
                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_SHORT).show();
                
                // Show empty state with retry button on error
                if (adapter.getItemCount() == 0) {
                    showEmptyState(true);
                    binding.buttonRetry.setVisibility(View.VISIBLE);
                    binding.buttonRetry.setOnClickListener(v -> {
                        binding.buttonRetry.setVisibility(View.GONE);
                        loadFeed(true);
                    });
                }
            }
        });
        
        // Observe has more
        viewModel.getHasMore().observe(getViewLifecycleOwner(), hasMore -> {
            // Handle pagination state if needed
        });
    }
    
    private void showLoading(boolean show) {
        binding.progressLoading.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.recyclerPhotos.setVisibility(show ? View.GONE : View.VISIBLE);
    }
    
    private void showEmptyState(boolean show) {
        binding.layoutEmptyState.setVisibility(show ? View.VISIBLE : View.GONE);
        binding.recyclerPhotos.setVisibility(show ? View.GONE : View.VISIBLE);
    }
    
    protected void updateEmptyStateText(String title, String message) {
        binding.textEmptyTitle.setText(title);
        binding.textEmptyMessage.setText(message);
    }
    
    // Abstract method to be implemented by subclasses
    protected abstract void loadFeed(boolean refresh);
    
    @Override
    public void onPhotoClick(Photo photo, int position) {
        // Navigate to PhotoDetailActivity
        Intent intent = new Intent(requireContext(), PhotoDetailActivity.class);
        intent.putExtra(Constants.EXTRA_PHOTO_ID, photo.getPhotoId());
        startActivity(intent);
    }
    
    @Override
    public void onLikeClick(Photo photo, int position) {
        // Check if user is authenticated
        if (!FirebaseUtil.isUserAuthenticated()) {
            Toast.makeText(requireContext(), R.string.sign_in_to_like, Toast.LENGTH_SHORT).show();
            
            // Redirect to login
            Intent intent = new Intent(requireContext(), LoginActivity.class);
            startActivity(intent);
            return;
        }
        
        // Toggle like
        viewModel.toggleLike(photo.getPhotoId(), position);
    }
    
    @Override
    public void onAuthorClick(Photo photo) {
        if (photo.getAuthorId() == null || photo.getAuthorId().isEmpty()) {
            Toast.makeText(requireContext(), R.string.user_not_available, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(requireContext(), UserProfileActivity.class);
        intent.putExtra(Constants.EXTRA_USER_ID, photo.getAuthorId());
        startActivity(intent);
    }
    
    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
