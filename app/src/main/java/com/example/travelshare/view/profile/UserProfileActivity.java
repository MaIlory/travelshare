package com.example.travelshare.view.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.adapter.PhotoFeedAdapter;
import com.example.travelshare.databinding.ActivityUserProfileBinding;
import com.example.travelshare.model.Photo;
import com.example.travelshare.model.User;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.feed.PhotoDetailActivity;
import com.example.travelshare.viewmodel.UserProfileViewModel;

import java.util.ArrayList;
import java.util.List;

public class UserProfileActivity extends AppCompatActivity implements PhotoFeedAdapter.OnPhotoClickListener {

    private ActivityUserProfileBinding binding;
    private UserProfileViewModel viewModel;
    private PhotoFeedAdapter photoFeedAdapter;
    private String userId;
    private List<Photo> profilePhotos = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityUserProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        userId = getIntent().getStringExtra(Constants.EXTRA_USER_ID);
        if (userId == null || userId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_invalid_user_id, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        viewModel = new ViewModelProvider(this).get(UserProfileViewModel.class);
        setupToolbar();
        setupRecyclerView();
        setupObservers();
        setupActions();

        binding.swipeRefresh.setOnRefreshListener(() -> viewModel.refreshProfile(userId));
        viewModel.loadProfile(userId);
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupRecyclerView() {
        photoFeedAdapter = new PhotoFeedAdapter(this);
        binding.recyclerPhotos.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerPhotos.setAdapter(photoFeedAdapter);
    }

    private void setupObservers() {
        viewModel.getProfileState().observe(this, state -> {
            switch (state) {
                case LOADING:
                    binding.progressLoading.setVisibility(View.VISIBLE);
                    break;
                case IDLE:
                case ERROR:
                    binding.progressLoading.setVisibility(View.GONE);
                    break;
            }
            binding.swipeRefresh.setRefreshing(false);
        });

        viewModel.getUser().observe(this, this::bindUser);

        viewModel.getPhotos().observe(this, photos -> {
            profilePhotos = photos == null ? new ArrayList<>() : new ArrayList<>(photos);
            photoFeedAdapter.setPhotos(profilePhotos);
            binding.textPhotoCount.setText(getString(R.string.photos_count, profilePhotos.size()));
            binding.textNoPhotos.setVisibility(profilePhotos.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getErrorMessage().observe(this, error -> {
            if (error != null && !error.isEmpty()) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getIsOwnProfile().observe(this, isOwnProfile -> {
            if (Boolean.TRUE.equals(isOwnProfile)) {
                binding.buttonFollow.setVisibility(View.GONE);
            } else {
                binding.buttonFollow.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getIsFollowing().observe(this, isFollowing ->
                binding.buttonFollow.setText(Boolean.TRUE.equals(isFollowing) ? R.string.unfollow : R.string.follow)
        );

        viewModel.getFollowActionLoading().observe(this, loading ->
                binding.buttonFollow.setEnabled(!Boolean.TRUE.equals(loading))
        );
    }

    private void setupActions() {
        binding.buttonFollow.setOnClickListener(v -> {
            if (!FirebaseUtil.isUserAuthenticated()) {
                Toast.makeText(this, R.string.sign_in_to_follow_action, Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, LoginActivity.class));
                return;
            }
            viewModel.toggleFollow(userId);
        });
    }

    private void bindUser(User user) {
        if (user == null) {
            return;
        }

        binding.textDisplayName.setText(user.getDisplayName());
        binding.textEmail.setText(user.getEmail());

        if (user.getBio() != null && !user.getBio().trim().isEmpty()) {
            binding.textBio.setText(user.getBio());
        } else {
            binding.textBio.setText(R.string.no_bio_yet);
        }

        Glide.with(this)
                .load(user.getPhotoUrl())
                .placeholder(android.R.drawable.ic_menu_myplaces)
                .error(android.R.drawable.ic_menu_myplaces)
                .circleCrop()
                .into(binding.imageAvatar);
    }

    @Override
    public void onPhotoClick(Photo photo, int position) {
        Intent intent = new Intent(this, PhotoDetailActivity.class);
        intent.putExtra(Constants.EXTRA_PHOTO_ID, photo.getPhotoId());
        startActivity(intent);
    }

    @Override
    public void onLikeClick(Photo photo, int position) {
        Toast.makeText(this, R.string.like_from_feed_hint, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onAuthorClick(Photo photo) {
        // Already on author profile
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
