package com.example.travelshare.view.feed;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.travelshare.R;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class FollowingFeedFragment extends FeedFragment {
    
    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        
        // Set empty state text for following feed
        updateEmptyStateText(
            getString(R.string.empty_following_title),
            getString(R.string.empty_following_message)
        );
    }
    
    @Override
    protected void loadFeed(boolean refresh) {
        // Check if user is authenticated
        if (!FirebaseUtil.isUserAuthenticated()) {
            // Show empty state prompting to sign in
            updateEmptyStateText(
                getString(R.string.sign_in_required),
                getString(R.string.sign_in_to_follow)
            );
            
            if (binding != null) {
                binding.layoutEmptyState.setVisibility(View.VISIBLE);
                binding.recyclerPhotos.setVisibility(View.GONE);
                binding.buttonRetry.setVisibility(View.VISIBLE);
                binding.buttonRetry.setText(R.string.sign_in);
                binding.buttonRetry.setOnClickListener(v -> {
                    Intent intent = new Intent(requireContext(), LoginActivity.class);
                    startActivity(intent);
                });
            }
            return;
        }
        
        // Get list of users that current user follows
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) return;
        
        FirebaseFirestore db = FirebaseUtil.getFirestore();
        db.collection(Constants.COLLECTION_FOLLOWS)
                .whereEqualTo("followerId", currentUserId)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<String> followingIds = new ArrayList<>();
                    querySnapshot.forEach(doc -> {
                        String followingId = doc.getString("followingId");
                        if (followingId != null) {
                            followingIds.add(followingId);
                        }
                    });
                    
                    if (followingIds.isEmpty()) {
                        // No one to follow, show empty state
                        if (binding != null) {
                            binding.layoutEmptyState.setVisibility(View.VISIBLE);
                            binding.recyclerPhotos.setVisibility(View.GONE);
                        }
                    } else {
                        // Load photos from following users
                        viewModel.loadFollowingPhotos(followingIds, refresh);
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(requireContext(), R.string.error_load_following, Toast.LENGTH_SHORT).show();
                });
    }
}
