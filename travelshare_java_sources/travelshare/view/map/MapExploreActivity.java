package com.example.travelshare.view.map;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.travelshare.R;
import com.example.travelshare.databinding.ActivityMapExploreBinding;
import com.example.travelshare.model.Photo;
import com.example.travelshare.repository.PhotoRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.view.feed.PhotoDetailActivity;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import java.util.List;

public class MapExploreActivity extends AppCompatActivity implements OnMapReadyCallback {

    private ActivityMapExploreBinding binding;
    private PhotoRepository photoRepository;
    private GoogleMap googleMap;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMapExploreBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        photoRepository = new PhotoRepository();
        setupToolbar();
        setupMap();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupMap() {
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.mapFragment);
        if (mapFragment == null) {
            Toast.makeText(this, R.string.error_map_unavailable, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        mapFragment.getMapAsync(this);
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.setOnInfoWindowClickListener(this::openPhotoDetail);
        loadMarkers();
    }

    private void loadMarkers() {
        binding.progressLoading.setVisibility(View.VISIBLE);
        photoRepository.getPublicPhotosForMap(new PhotoRepository.SimplePhotoListCallback() {
            @Override
            public void onSuccess(List<Photo> photos) {
                binding.progressLoading.setVisibility(View.GONE);
                if (googleMap == null) {
                    return;
                }
                if (photos == null || photos.isEmpty()) {
                    Toast.makeText(MapExploreActivity.this, R.string.no_map_photos, Toast.LENGTH_SHORT).show();
                    return;
                }

                LatLng first = null;
                for (Photo photo : photos) {
                    if (photo.getLocation() == null) {
                        continue;
                    }
                    LatLng latLng = new LatLng(photo.getLocation().getLatitude(), photo.getLocation().getLongitude());
                    if (first == null) {
                        first = latLng;
                    }
                    String title = photo.getLocationName() != null && !photo.getLocationName().trim().isEmpty()
                            ? photo.getLocationName()
                            : getString(R.string.untitled_location);
                    String snippet = photo.getAuthorName() != null ? photo.getAuthorName() : "";
                    Marker marker = googleMap.addMarker(new MarkerOptions().position(latLng).title(title).snippet(snippet));
                    if (marker != null) {
                        marker.setTag(photo.getPhotoId());
                    }
                }
                if (first != null) {
                    googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(first, 5f));
                }
            }

            @Override
            public void onError(Exception e) {
                binding.progressLoading.setVisibility(View.GONE);
                Toast.makeText(MapExploreActivity.this, R.string.error_load_map_photos, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void openPhotoDetail(Marker marker) {
        Object tag = marker.getTag();
        if (!(tag instanceof String)) {
            return;
        }
        String photoId = (String) tag;
        if (photoId.trim().isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, PhotoDetailActivity.class);
        intent.putExtra(Constants.EXTRA_PHOTO_ID, photoId);
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
