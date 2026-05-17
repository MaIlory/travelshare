package com.example.travelshare;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.travelshare.adapter.FeedPagerAdapter;
import com.example.travelshare.databinding.ActivityMainBinding;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.messages.MessagesActivity;
import com.example.travelshare.view.notifications.NotificationsActivity;
import com.example.travelshare.view.photo.PostPhotoActivity;
import com.google.firebase.auth.FirebaseUser;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private SharedPreferences prefs;
    private static final String PREFS_NAME = Constants.PREFS_NAME;
    private static final String KEY_IS_GUEST = "is_guest";
    
    private FeedPagerAdapter pagerAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        
        setupToolbar();
        setupViewPager();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(true);
        }
        binding.toolbar.setNavigationOnClickListener(v ->
                startActivity(new Intent(this, NotificationsActivity.class))
        );
    }
    
    private void setupViewPager() {
        pagerAdapter = new FeedPagerAdapter(this);
        binding.viewPager.setAdapter(pagerAdapter);

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == R.id.nav_following) {
                binding.viewPager.setCurrentItem(0, true);
                return true;
            }
            if (itemId == R.id.nav_discovery) {
                binding.viewPager.setCurrentItem(1, true);
                return true;
            }
            if (itemId == R.id.nav_add) {
                openPostPhoto();
                return false;
            }
            if (itemId == R.id.nav_search) {
                binding.viewPager.setCurrentItem(2, true);
                return true;
            }
            if (itemId == R.id.nav_profile) {
                binding.viewPager.setCurrentItem(3, true);
                return true;
            }
            return false;
        });

        binding.viewPager.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                if (position == 0) {
                    binding.bottomNavigation.setSelectedItemId(R.id.nav_following);
                } else if (position == 1) {
                    binding.bottomNavigation.setSelectedItemId(R.id.nav_discovery);
                } else if (position == 2) {
                    binding.bottomNavigation.setSelectedItemId(R.id.nav_search);
                } else if (position == 3) {
                    binding.bottomNavigation.setSelectedItemId(R.id.nav_profile);
                }
            }
        });

        binding.bottomNavigation.setSelectedItemId(R.id.nav_following);
        binding.viewPager.setCurrentItem(0, false);
    }

    private void openPostPhoto() {
        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, R.string.sign_in_to_post_photos, Toast.LENGTH_SHORT).show();
            navigateToLogin();
            return;
        }
        Intent intent = new Intent(MainActivity.this, PostPhotoActivity.class);
        startActivity(intent);
    }

    private void navigateToLogin() {
        // Clear guest flag when navigating to login
        prefs.edit().putBoolean(KEY_IS_GUEST, false).apply();
        
        Intent intent = new Intent(MainActivity.this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (item.getItemId() == R.id.action_messages) {
            startActivity(new Intent(this, MessagesActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
