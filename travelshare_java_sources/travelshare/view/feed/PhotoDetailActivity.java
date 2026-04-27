package com.example.travelshare.view.feed;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.adapter.CommentAdapter;
import com.example.travelshare.databinding.ActivityPhotoDetailBinding;
import com.example.travelshare.model.Comment;
import com.example.travelshare.model.Photo;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.utils.TimeUtils;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.profile.UserProfileActivity;
import com.example.travelshare.viewmodel.PhotoViewModel;
import com.google.android.material.chip.Chip;

public class PhotoDetailActivity extends AppCompatActivity {

    private static final int MENU_DELETE_PHOTO = 1001;
    private ActivityPhotoDetailBinding binding;
    private PhotoViewModel viewModel;
    private CommentAdapter commentAdapter;
    private String photoId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPhotoDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(PhotoViewModel.class);
        photoId = getIntent().getStringExtra(Constants.EXTRA_PHOTO_ID);

        if (photoId == null || photoId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_invalid_photo_id, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupToolbar();
        setupCommentsSection();
        setupClickListeners();
        setupObservers();

        viewModel.getPhotoById(photoId);
        viewModel.loadLikeStatus(photoId);
        viewModel.loadComments(photoId);
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupCommentsSection() {
        binding.recyclerComments.setLayoutManager(new LinearLayoutManager(this));
        commentAdapter = new CommentAdapter();
        binding.recyclerComments.setAdapter(commentAdapter);
        binding.textNoComments.setVisibility(View.VISIBLE);
    }

    private void setupClickListeners() {
        binding.buttonLike.setOnClickListener(v -> {
            if (!FirebaseUtil.isUserAuthenticated()) {
                Toast.makeText(this, R.string.sign_in_to_like, Toast.LENGTH_SHORT).show();
                startActivity(new Intent(this, LoginActivity.class));
                return;
            }
            viewModel.toggleLike(photoId);
        });

        binding.buttonShare.setOnClickListener(v -> sharePhoto());
        binding.cardLocation.setOnClickListener(v -> openLocationInMap());
        binding.cardAuthor.setOnClickListener(v -> openAuthorProfile());

        binding.buttonSendComment.setOnClickListener(v -> submitComment());
        binding.editComment.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                submitComment();
                return true;
            }
            return false;
        });
    }

    private void setupObservers() {
        viewModel.getPhotoState().observe(this, state -> {
            switch (state) {
                case LOADING:
                    binding.loadingOverlay.setVisibility(View.VISIBLE);
                    break;
                case IDLE:
                case ERROR:
                case UPLOAD_SUCCESS:
                    binding.loadingOverlay.setVisibility(View.GONE);
                    break;
                case DELETE_SUCCESS:
                    binding.loadingOverlay.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.photo_deleted, Toast.LENGTH_SHORT).show();
                    finish();
                    break;
            }
        });

        viewModel.getPhoto().observe(this, photo -> {
            if (photo != null) {
                bindPhoto(photo);
                invalidateOptionsMenu();
            } else {
                Toast.makeText(this, R.string.photo_not_found, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        viewModel.getIsPhotoLiked().observe(this, isLiked -> {
            if (isLiked != null && isLiked) {
                binding.buttonLike.setText(R.string.unlike);
            } else {
                binding.buttonLike.setText(R.string.like);
            }
        });

        viewModel.getErrorMessage().observe(this, errorMessage -> {
            if (errorMessage != null && !errorMessage.isEmpty()) {
                Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getComments().observe(this, comments -> bindComments(comments));

        viewModel.getCommentSubmitted().observe(this, submitted -> {
            if (Boolean.TRUE.equals(submitted)) {
                binding.editComment.setText("");
                viewModel.consumeCommentSubmittedEvent();
            }
        });
    }

    private void bindPhoto(Photo photo) {
        String imageUrl = photo.getImageUrl() != null ? photo.getImageUrl() : photo.getThumbnailUrl();
        Glide.with(this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_back)
                .error(R.drawable.ic_back)
                .into(binding.imagePhoto);

        binding.textAuthorName.setText(photo.getAuthorName());
        binding.textTimestamp.setText(TimeUtils.getRelativeTimeString(photo.getCreatedAt()));
        binding.textDescription.setText(photo.getDescription());

        if (photo.getLocationName() != null && !photo.getLocationName().isEmpty()) {
            binding.cardLocation.setVisibility(View.VISIBLE);
            binding.textLocationName.setText(photo.getLocationName());
            if (photo.getLocationAddress() != null && !photo.getLocationAddress().isEmpty()) {
                binding.textLocationAddress.setText(photo.getLocationAddress());
                binding.textLocationAddress.setVisibility(View.VISIBLE);
            } else {
                binding.textLocationAddress.setVisibility(View.GONE);
            }
        } else {
            binding.cardLocation.setVisibility(View.GONE);
        }

        if (photo.getTags() != null && !photo.getTags().isEmpty()) {
            binding.scrollTags.setVisibility(View.VISIBLE);
            binding.chipGroupTags.removeAllViews();
            for (String tag : photo.getTags()) {
                Chip chip = new Chip(this);
                chip.setText("#" + tag);
                chip.setClickable(false);
                chip.setCheckable(false);
                binding.chipGroupTags.addView(chip);
            }
        } else {
            binding.scrollTags.setVisibility(View.GONE);
        }
    }

    private void sharePhoto() {
        Photo photo = viewModel.getPhoto().getValue();
        if (photo == null || photo.getImageUrl() == null || photo.getImageUrl().isEmpty()) {
            Toast.makeText(this, R.string.error_share_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, photo.getImageUrl());
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_photo)));
    }

    private void submitComment() {
        if (!FirebaseUtil.isUserAuthenticated()) {
            Toast.makeText(this, R.string.sign_in_to_comment, Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }

        String text = binding.editComment.getText() == null
                ? ""
                : binding.editComment.getText().toString().trim();
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.error_comment_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        viewModel.addComment(photoId, text);
    }

    private void bindComments(java.util.List<Comment> comments) {
        commentAdapter.setComments(comments);
        boolean hasComments = comments != null && !comments.isEmpty();
        binding.textNoComments.setVisibility(hasComments ? View.GONE : View.VISIBLE);
        binding.recyclerComments.setVisibility(hasComments ? View.VISIBLE : View.GONE);
    }

    private void openLocationInMap() {
        Photo photo = viewModel.getPhoto().getValue();
        if (photo == null) {
            return;
        }

        String geoUri;
        if (photo.getLocation() != null) {
            geoUri = "geo:" + photo.getLocation().getLatitude() + "," + photo.getLocation().getLongitude();
        } else if (photo.getLocationName() != null && !photo.getLocationName().isEmpty()) {
            geoUri = "geo:0,0?q=" + Uri.encode(photo.getLocationName());
        } else {
            Toast.makeText(this, R.string.error_location_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri));
        if (mapIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            Toast.makeText(this, R.string.error_location_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    private void openAuthorProfile() {
        Photo photo = viewModel.getPhoto().getValue();
        if (photo == null || photo.getAuthorId() == null || photo.getAuthorId().isEmpty()) {
            Toast.makeText(this, R.string.user_not_available, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(this, UserProfileActivity.class);
        intent.putExtra(Constants.EXTRA_USER_ID, photo.getAuthorId());
        startActivity(intent);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        Photo photo = viewModel != null ? viewModel.getPhoto().getValue() : null;
        String currentUserId = FirebaseUtil.getCurrentUserId();
        boolean isOwner = photo != null && currentUserId != null && currentUserId.equals(photo.getAuthorId());
        if (isOwner) {
            menu.add(Menu.NONE, MENU_DELETE_PHOTO, Menu.NONE, R.string.delete_photo)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
            return true;
        }
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == MENU_DELETE_PHOTO) {
            viewModel.deletePhoto(photoId);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
