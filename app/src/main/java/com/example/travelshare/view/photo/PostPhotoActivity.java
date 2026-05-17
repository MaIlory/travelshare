package com.example.travelshare.view.photo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.location.Address;
import android.location.Geocoder;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.adapter.GroupSelectAdapter;
import com.example.travelshare.databinding.ActivityPostPhotoBinding;
import com.example.travelshare.model.Group;
import com.example.travelshare.model.Photo;
import com.example.travelshare.repository.GroupRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.utils.ImageUtil;
import com.example.travelshare.utils.PermissionUtil;
import com.example.travelshare.viewmodel.PhotoViewModel;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.GeoPoint;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PostPhotoActivity extends AppCompatActivity {
    
    private ActivityPostPhotoBinding binding;
    private PhotoViewModel viewModel;
    private Uri selectedImageUri;
    private byte[] compressedImageBytes;
    private byte[] thumbnailBytes;
    
    private GeoPoint selectedLocation;
    private String locationName;
    private String locationAddress;
    
    private List<String> tags = new ArrayList<>();
    private List<String> selectedGroupIds = new ArrayList<>();
    private List<Group> availableGroups = new ArrayList<>();
    
    private FusedLocationProviderClient fusedLocationClient;
    private Uri cameraImageUri;
    private GroupRepository groupRepository;
    private GroupSelectAdapter groupSelectAdapter;
    
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<Intent> galleryLauncher;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPostPhotoBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        
        viewModel = new ViewModelProvider(this).get(PhotoViewModel.class);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        groupRepository = new GroupRepository();
        
        setupToolbar();
        setupActivityResultLaunchers();
        setupLocationTypeSpinner();
        setupGroupsSection();
        setupListeners();
        setupObservers();
        loadUserGroups();
    }
    
    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }
    
    private void setupActivityResultLaunchers() {
        cameraLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK) {
                    selectedImageUri = cameraImageUri;
                    processSelectedImage();
                }
            }
        );
        
        galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    selectedImageUri = result.getData().getData();
                    processSelectedImage();
                }
            }
        );
    }
    
    private void setupLocationTypeSpinner() {
        String[] locationTypes = {
            getString(R.string.location_type_nature),
            getString(R.string.location_type_museum),
            getString(R.string.location_type_street),
            getString(R.string.location_type_shop),
            getString(R.string.location_type_restaurant),
            getString(R.string.location_type_monument),
            getString(R.string.location_type_other)
        };
        
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
            this,
            android.R.layout.simple_spinner_item,
            locationTypes
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerLocationType.setAdapter(adapter);
    }

    private void setupGroupsSection() {
        groupSelectAdapter = new GroupSelectAdapter((groupId, selected) -> {
            if (selected) {
                if (!selectedGroupIds.contains(groupId)) {
                    selectedGroupIds.add(groupId);
                }
            } else {
                selectedGroupIds.remove(groupId);
            }
        });
        binding.recyclerGroups.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerGroups.setAdapter(groupSelectAdapter);
        groupSelectAdapter.setSelectedGroupIds(selectedGroupIds);
        updateGroupsVisibility();
    }

    private void loadUserGroups() {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            availableGroups = new ArrayList<>();
            updateGroupsVisibility();
            return;
        }

        groupRepository.getUserGroups(currentUserId, new GroupRepository.GroupListCallback() {
            @Override
            public void onSuccess(List<Group> groups) {
                availableGroups = groups == null ? new ArrayList<>() : new ArrayList<>(groups);
                groupSelectAdapter.setGroups(availableGroups);
                updateGroupsVisibility();
            }

            @Override
            public void onError(Exception e) {
                availableGroups = new ArrayList<>();
                groupSelectAdapter.setGroups(availableGroups);
                updateGroupsVisibility();
                Toast.makeText(PostPhotoActivity.this, getString(R.string.error_load_groups), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateGroupsVisibility() {
        boolean hasGroups = availableGroups != null && !availableGroups.isEmpty();
        binding.recyclerGroups.setVisibility(hasGroups ? View.VISIBLE : View.GONE);
        binding.textNoGroups.setVisibility(hasGroups ? View.GONE : View.VISIBLE);
    }
    
    private void setupListeners() {
        binding.buttonChoosePhoto.setOnClickListener(v -> showImagePickerDialog());
        binding.cardLocation.setOnClickListener(v -> showLocationPickerDialog());
        binding.chipAddTag.setOnClickListener(v -> showAddTagDialog());
        binding.buttonPost.setOnClickListener(v -> uploadPhoto());
        
        binding.editDescription.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                updatePostButtonState();
            }
            
            @Override
            public void afterTextChanged(Editable s) {}
        });
    }
    
    private void setupObservers() {
        viewModel.getPhotoState().observe(this, state -> {
            switch (state) {
                case IDLE:
                    showLoading(false);
                    break;
                case UPLOADING:
                    showLoading(true);
                    binding.buttonPost.setEnabled(false);
                    binding.progressUpload.setVisibility(View.VISIBLE);
                    break;
                case UPLOAD_SUCCESS:
                    showLoading(false);
                    binding.progressUpload.setVisibility(View.GONE);
                    finish();
                    break;
                case ERROR:
                    showLoading(false);
                    binding.buttonPost.setEnabled(true);
                    binding.progressUpload.setVisibility(View.GONE);
                    break;
            }
        });
        
        viewModel.getUploadProgress().observe(this, progress -> {
            if (progress != null) {
                binding.progressUpload.setProgress(progress);
            }
        });
        
        viewModel.getErrorMessage().observe(this, errorMessage -> {
            if (errorMessage != null && !errorMessage.isEmpty()) {
                Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
        
        viewModel.getSuccessMessage().observe(this, successMessage -> {
            if (successMessage != null && !successMessage.isEmpty()) {
                Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }
    
    private void showImagePickerDialog() {
        String[] options = {getString(R.string.take_photo), getString(R.string.from_gallery), getString(R.string.cancel)};
        
        new MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.choose_photo))
            .setItems(options, (dialog, which) -> {
                if (which == 0) {
                    openCamera();
                } else if (which == 1) {
                    openGallery();
                }
            })
            .show();
    }
    
    private void openCamera() {
        if (!PermissionUtil.hasCameraPermission(this)) {
            if (PermissionUtil.shouldShowCameraRationale(this)) {
                showPermissionRationaleDialog(
                    getString(R.string.permission_camera_title),
                    getString(R.string.permission_camera_rationale),
                    () -> PermissionUtil.requestCameraPermission(this, Constants.REQUEST_CAMERA_PERMISSION)
                );
            } else {
                PermissionUtil.requestCameraPermission(this, Constants.REQUEST_CAMERA_PERMISSION);
            }
            return;
        }
        
        Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (cameraIntent.resolveActivity(getPackageManager()) != null) {
            try {
                File photoFile = File.createTempFile("photo_", ".jpg", getCacheDir());
                cameraImageUri = FileProvider.getUriForFile(
                    this,
                    getApplicationContext().getPackageName() + ".fileprovider",
                    photoFile
                );
                cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri);
                cameraLauncher.launch(cameraIntent);
            } catch (IOException e) {
                Toast.makeText(this, getString(R.string.error_generic), Toast.LENGTH_SHORT).show();
            }
        }
    }
    
    private void openGallery() {
        if (!PermissionUtil.hasStoragePermission(this)) {
            if (PermissionUtil.shouldShowStorageRationale(this)) {
                showPermissionRationaleDialog(
                    getString(R.string.permission_storage_title),
                    getString(R.string.permission_storage_rationale),
                    () -> PermissionUtil.requestStoragePermission(this, Constants.REQUEST_STORAGE_PERMISSION)
                );
            } else {
                PermissionUtil.requestStoragePermission(this, Constants.REQUEST_STORAGE_PERMISSION);
            }
            return;
        }
        
        Intent galleryIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        galleryLauncher.launch(galleryIntent);
    }
    
    private void processSelectedImage() {
        if (selectedImageUri == null) return;
        
        showLoading(true);
        binding.textLoadingMessage.setText(getString(R.string.processing_image));
        
        new Thread(() -> {
            try {
                byte[] originalBytes = readBytesFromUri(selectedImageUri);
                compressedImageBytes = ImageUtil.compressImage(
                        originalBytes,
                        ImageUtil.MAX_IMAGE_WIDTH,
                        ImageUtil.MAX_IMAGE_HEIGHT
                );
                thumbnailBytes = ImageUtil.createThumbnail(originalBytes);
                
                runOnUiThread(() -> {
                    showLoading(false);
                    displaySelectedImage();
                    updatePostButtonState();
                });
            } catch (IOException e) {
                runOnUiThread(() -> {
                    showLoading(false);
                    Toast.makeText(this, getString(R.string.error_image_invalid), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private byte[] readBytesFromUri(Uri uri) throws IOException {
        try (InputStream inputStream = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            if (inputStream == null) {
                throw new IOException("Failed to open image stream");
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, read);
            }
            return outputStream.toByteArray();
        }
    }
    
    private void displaySelectedImage() {
        binding.buttonChoosePhoto.setVisibility(View.GONE);
        Glide.with(this)
            .load(selectedImageUri)
            .centerCrop()
            .into(binding.imagePreview);
        
        binding.imagePreview.setOnClickListener(v -> showImagePickerDialog());
    }
    
    private void showLocationPickerDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_location_picker, null);
        builder.setView(dialogView);
        
        AlertDialog dialog = builder.create();
        
        EditText editLocationName = dialogView.findViewById(R.id.editLocationName);
        EditText editLocationAddress = dialogView.findViewById(R.id.editLocationAddress);
        
        if (locationName != null) {
            editLocationName.setText(locationName);
        }
        if (locationAddress != null) {
            editLocationAddress.setText(locationAddress);
        }
        
        dialogView.findViewById(R.id.buttonUseGps).setOnClickListener(v -> {
            if (!PermissionUtil.hasLocationPermission(this)) {
                PermissionUtil.requestLocationPermission(this, Constants.REQUEST_LOCATION_PERMISSION);
                dialog.dismiss();
                return;
            }
            
            getCurrentLocation(editLocationName, editLocationAddress);
        });
        
        dialogView.findViewById(R.id.buttonConfirm).setOnClickListener(v -> {
            String name = editLocationName.getText().toString().trim();
            String address = editLocationAddress.getText().toString().trim();
            
            if (!name.isEmpty()) {
                locationName = name;
                locationAddress = address;
                updateLocationDisplay();
            }
            dialog.dismiss();
        });
        
        dialogView.findViewById(R.id.buttonCancel).setOnClickListener(v -> dialog.dismiss());
        
        dialog.show();
    }
    
    private void getCurrentLocation(EditText editLocationName, EditText editLocationAddress) {
        if (!PermissionUtil.hasLocationPermission(this)) {
            Toast.makeText(this, getString(R.string.permission_location_rationale), Toast.LENGTH_SHORT).show();
            return;
        }
        
        Toast.makeText(this, getString(R.string.getting_location), Toast.LENGTH_SHORT).show();
        
        try {
            fusedLocationClient.getLastLocation()
                .addOnSuccessListener(location -> {
                    if (location != null) {
                        selectedLocation = new GeoPoint(location.getLatitude(), location.getLongitude());
                        if (Geocoder.isPresent()) {
                            try {
                                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                                List<Address> addresses = geocoder.getFromLocation(
                                        location.getLatitude(),
                                        location.getLongitude(),
                                        1
                                );

                                if (addresses != null && !addresses.isEmpty()) {
                                    Address address = addresses.get(0);
                                    String city = address.getLocality();
                                    if (city == null || city.trim().isEmpty()) {
                                        city = address.getSubAdminArea();
                                    }
                                    if (city == null || city.trim().isEmpty()) {
                                        city = address.getAdminArea();
                                    }

                                    if (city != null && !city.trim().isEmpty()) {
                                        editLocationName.setText(city);
                                    } else {
                                        Toast.makeText(this, getString(R.string.location_not_available), Toast.LENGTH_SHORT).show();
                                    }

                                    String fullAddress = address.getAddressLine(0);
                                    if (fullAddress != null && !fullAddress.trim().isEmpty()) {
                                        editLocationAddress.setText(fullAddress);
                                    }
                                    return;
                                }
                            } catch (IOException ignored) {
                                // fall through to generic error toast below
                            }
                        }
                        Toast.makeText(this, getString(R.string.location_not_available), Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, getString(R.string.location_not_available), Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e -> 
                    Toast.makeText(this, getString(R.string.location_not_available), Toast.LENGTH_SHORT).show()
                );
        } catch (SecurityException e) {
            Toast.makeText(this, getString(R.string.permission_location_rationale), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void updateLocationDisplay() {
        if (locationName != null && !locationName.isEmpty()) {
            binding.textLocationName.setText(locationName);
            binding.textLocationName.setTextColor(getColor(android.R.color.black));
            
            if (locationAddress != null && !locationAddress.isEmpty()) {
                binding.textLocationAddress.setText(locationAddress);
                binding.textLocationAddress.setVisibility(View.VISIBLE);
            } else {
                binding.textLocationAddress.setVisibility(View.GONE);
            }
        }
    }
    
    private void showAddTagDialog() {
        if (tags.size() >= 10) {
            Toast.makeText(this, getString(R.string.error_too_many_tags), Toast.LENGTH_SHORT).show();
            return;
        }
        
        EditText editText = new EditText(this);
        editText.setHint(getString(R.string.tag_hint));
        editText.setSingleLine(true);
        
        new MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.add_tags))
            .setView(editText)
            .setPositiveButton(getString(R.string.confirm), (dialog, which) -> {
                String tag = editText.getText().toString().trim();
                if (!tag.isEmpty()) {
                    if (tag.length() > 30) {
                        Toast.makeText(this, getString(R.string.error_tag_too_long), Toast.LENGTH_SHORT).show();
                    } else if (!tags.contains(tag)) {
                        tags.add(tag);
                        addTagChip(tag);
                    }
                }
            })
            .setNegativeButton(getString(R.string.cancel), null)
            .show();
    }
    
    private void addTagChip(String tag) {
        Chip chip = new Chip(this);
        chip.setText(tag);
        chip.setCloseIconVisible(true);
        chip.setOnCloseIconClickListener(v -> {
            binding.chipGroupTags.removeView(chip);
            tags.remove(tag);
        });
        
        int index = binding.chipGroupTags.getChildCount() - 1;
        binding.chipGroupTags.addView(chip, index);
    }
    
    private void uploadPhoto() {
        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, R.string.sign_in_to_post_photos, Toast.LENGTH_SHORT).show();
            return;
        }
        
        String description = binding.editDescription.getText().toString().trim();
        if (description.isEmpty()) {
            Toast.makeText(this, getString(R.string.error_description_required), Toast.LENGTH_SHORT).show();
            return;
        }
        
        if (compressedImageBytes == null || thumbnailBytes == null) {
            Toast.makeText(this, getString(R.string.error_image_required), Toast.LENGTH_SHORT).show();
            return;
        }
        
        // Create Photo object
        Photo photo = new Photo();
        photo.setAuthorId(currentUser.getUid());
        photo.setAuthorName(currentUser.getDisplayName() != null ? currentUser.getDisplayName() : currentUser.getEmail());
        photo.setDescription(description);
        photo.setLocation(selectedLocation);
        photo.setLocationName(locationName);
        photo.setLocationAddress(locationAddress);
        photo.setLocationType(getSelectedLocationType());
        photo.setTags(new ArrayList<>(tags));
        photo.setPublic(binding.switchPublic.isChecked());
        photo.setGroupIds(new ArrayList<>(selectedGroupIds));
        photo.setCreatedAt(Timestamp.now());
        photo.setLikesCount(0);
        photo.setCommentsCount(0);
        
        viewModel.uploadPhoto(photo, compressedImageBytes, thumbnailBytes);
    }
    
    private String getSelectedLocationType() {
        int position = binding.spinnerLocationType.getSelectedItemPosition();
        String[] types = {
            Constants.LOCATION_TYPE_NATURE,
            Constants.LOCATION_TYPE_MUSEUM,
            Constants.LOCATION_TYPE_STREET,
            Constants.LOCATION_TYPE_SHOP,
            Constants.LOCATION_TYPE_RESTAURANT,
            Constants.LOCATION_TYPE_MONUMENT,
            Constants.LOCATION_TYPE_OTHER
        };
        return types[position];
    }
    
    private void updatePostButtonState() {
        boolean hasImage = compressedImageBytes != null;
        boolean hasDescription = binding.editDescription.getText().toString().trim().length() > 0;
        binding.buttonPost.setEnabled(hasImage && hasDescription);
    }
    
    private void showLoading(boolean show) {
        binding.loadingOverlay.setVisibility(show ? View.VISIBLE : View.GONE);
    }
    
    private void showPermissionRationaleDialog(String title, String message, Runnable onPositive) {
        new MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK", (dialog, which) -> onPositive.run())
            .setNegativeButton(getString(R.string.cancel), null)
            .show();
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (PermissionUtil.isPermissionGranted(grantResults)) {
            if (requestCode == Constants.REQUEST_CAMERA_PERMISSION) {
                openCamera();
            } else if (requestCode == Constants.REQUEST_STORAGE_PERMISSION) {
                openGallery();
            } else if (requestCode == Constants.REQUEST_LOCATION_PERMISSION) {
                showLocationPickerDialog();
            }
        } else {
            if (requestCode == Constants.REQUEST_CAMERA_PERMISSION || 
                requestCode == Constants.REQUEST_STORAGE_PERMISSION ||
                requestCode == Constants.REQUEST_LOCATION_PERMISSION) {
                
                new MaterialAlertDialogBuilder(this)
                    .setTitle(getString(R.string.permission_denied))
                    .setMessage(getString(R.string.permission_camera_rationale))
                    .setPositiveButton(getString(R.string.permission_settings), (dialog, which) -> 
                        PermissionUtil.openAppSettings(this)
                    )
                    .setNegativeButton(getString(R.string.cancel), null)
                    .show();
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
