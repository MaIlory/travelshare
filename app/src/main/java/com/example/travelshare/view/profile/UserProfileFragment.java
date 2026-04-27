package com.example.travelshare.view.profile;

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

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.adapter.PhotoFeedAdapter;
import com.example.travelshare.databinding.FragmentUserProfileBinding;
import com.example.travelshare.model.Photo;
import com.example.travelshare.model.User;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.feed.PhotoDetailActivity;
import com.example.travelshare.view.settings.SettingsActivity;
import com.example.travelshare.viewmodel.UserProfileViewModel;

import java.util.ArrayList;
import java.util.List;

public class UserProfileFragment extends Fragment implements PhotoFeedAdapter.OnPhotoClickListener {

    private FragmentUserProfileBinding binding;
    private UserProfileViewModel viewModel;
    private PhotoFeedAdapter photoFeedAdapter;
    private final List<Photo> profilePhotos = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentUserProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(UserProfileViewModel.class);
        setupRecyclerView();
        setupObservers();
        setupActions();

        binding.swipeRefresh.setOnRefreshListener(this::loadCurrentProfile);
        loadCurrentProfile();
    }

    private void setupRecyclerView() {
        photoFeedAdapter = new PhotoFeedAdapter(this);
        binding.recyclerPhotos.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerPhotos.setAdapter(photoFeedAdapter);
    }

    private void loadCurrentProfile() {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            binding.swipeRefresh.setRefreshing(false);
            Toast.makeText(requireContext(), R.string.sign_in_to_view_profile, Toast.LENGTH_SHORT).show();
            startActivity(new Intent(requireContext(), LoginActivity.class));
            return;
        }
        viewModel.loadProfile(currentUserId);
    }

    private void setupObservers() {
        viewModel.getProfileState().observe(getViewLifecycleOwner(), state -> {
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

        viewModel.getUser().observe(getViewLifecycleOwner(), this::bindUser);

        viewModel.getPhotos().observe(getViewLifecycleOwner(), photos -> {
            profilePhotos.clear();
            if (photos != null) {
                profilePhotos.addAll(photos);
            }
            photoFeedAdapter.setPhotos(profilePhotos);
            binding.textPhotoCount.setText(getString(R.string.photos_count, profilePhotos.size()));
            binding.textNoPhotos.setVisibility(profilePhotos.isEmpty() ? View.VISIBLE : View.GONE);
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), error -> {
            if (error != null && !error.isEmpty()) {
                Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getIsOwnProfile().observe(getViewLifecycleOwner(), isOwnProfile -> {
            boolean own = Boolean.TRUE.equals(isOwnProfile);
            binding.buttonFollow.setVisibility(own ? View.GONE : View.VISIBLE);
            binding.buttonSettings.setVisibility(own ? View.VISIBLE : View.GONE);
        });

        viewModel.getIsFollowing().observe(getViewLifecycleOwner(), isFollowing ->
                binding.buttonFollow.setText(Boolean.TRUE.equals(isFollowing) ? R.string.unfollow : R.string.follow)
        );

        viewModel.getFollowActionLoading().observe(getViewLifecycleOwner(), loading ->
                binding.buttonFollow.setEnabled(!Boolean.TRUE.equals(loading))
        );
    }

    private void setupActions() {
        binding.buttonFollow.setOnClickListener(v -> {
            if (!FirebaseUtil.isUserAuthenticated()) {
                Toast.makeText(requireContext(), R.string.sign_in_to_follow_action, Toast.LENGTH_SHORT).show();
                startActivity(new Intent(requireContext(), LoginActivity.class));
                return;
            }
            String currentUserId = FirebaseUtil.getCurrentUserId();
            if (currentUserId != null) {
                viewModel.toggleFollow(currentUserId);
            }
        });

        binding.buttonSettings.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class))
        );
    }

    private void bindUser(User user) {
        if (user == null) {
            return;
        }
        binding.textDisplayName.setText(user.getDisplayName());
        binding.textEmail.setText(user.getEmail());
        binding.textBio.setText((user.getBio() != null && !user.getBio().trim().isEmpty())
                ? user.getBio()
                : getString(R.string.no_bio_yet));

        Glide.with(this)
                .load(user.getPhotoUrl())
                .placeholder(android.R.drawable.ic_menu_myplaces)
                .error(android.R.drawable.ic_menu_myplaces)
                .circleCrop()
                .into(binding.imageAvatar);
    }

    @Override
    public void onPhotoClick(Photo photo, int position) {
        Intent intent = new Intent(requireContext(), PhotoDetailActivity.class);
        intent.putExtra(Constants.EXTRA_PHOTO_ID, photo.getPhotoId());
        startActivity(intent);
    }

    @Override
    public void onLikeClick(Photo photo, int position) {
        Toast.makeText(requireContext(), R.string.like_from_feed_hint, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onAuthorClick(Photo photo) {
        // Already on current user profile tab
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
