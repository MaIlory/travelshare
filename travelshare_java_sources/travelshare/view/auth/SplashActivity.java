package com.example.travelshare.view.auth;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.example.travelshare.MainActivity;
import com.example.travelshare.R;
import com.example.travelshare.utils.AppSettingsUtil;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;

public class SplashActivity extends AppCompatActivity {

    private static final int SPLASH_DELAY = 2000; // 2 seconds
    private static final String PREFS_NAME = Constants.PREFS_NAME;
    private static final String KEY_IS_GUEST = "is_guest";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppSettingsUtil.applySavedSettings(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            checkAuthAndNavigate();
        }, SPLASH_DELAY);
    }

    private void checkAuthAndNavigate() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean isGuest = prefs.getBoolean(KEY_IS_GUEST, false);
        
        if (FirebaseUtil.isUserAuthenticated()) {
            // User is authenticated with Firebase, go to main
            startActivity(new Intent(this, MainActivity.class));
        } else if (isGuest) {
            // User previously chose guest mode, go to main
            startActivity(new Intent(this, MainActivity.class));
        } else {
            // User not logged in and not guest, go to login
            startActivity(new Intent(this, LoginActivity.class));
        }
        finish();
    }
}
