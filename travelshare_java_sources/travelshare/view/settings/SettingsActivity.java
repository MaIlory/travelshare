package com.example.travelshare.view.settings;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.travelshare.R;
import com.example.travelshare.databinding.ActivitySettingsBinding;
import com.example.travelshare.utils.AppSettingsUtil;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;

public class SettingsActivity extends AppCompatActivity {

    private ActivitySettingsBinding binding;
    private SharedPreferences preferences;

    private final String[] themeValues = new String[]{
            AppSettingsUtil.THEME_SYSTEM,
            AppSettingsUtil.THEME_LIGHT,
            AppSettingsUtil.THEME_DARK
    };
    private final String[] languageValues = new String[]{
            "",
            "en",
            "fr"
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        AppSettingsUtil.applySavedSettings(this);
        super.onCreate(savedInstanceState);
        binding = ActivitySettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        preferences = getSharedPreferences(Constants.PREFS_NAME, MODE_PRIVATE);

        setupToolbar();
        setupSelectors();
        setupActions();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupSelectors() {
        String[] themeLabels = new String[]{
                getString(R.string.theme_system),
                getString(R.string.theme_light),
                getString(R.string.theme_dark)
        };
        ArrayAdapter<String> themeAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                themeLabels
        );
        themeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerTheme.setAdapter(themeAdapter);

        String[] languageLabels = new String[]{
                getString(R.string.language_system_default),
                getString(R.string.language_english),
                getString(R.string.language_french)
        };
        ArrayAdapter<String> languageAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                languageLabels
        );
        languageAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerLanguage.setAdapter(languageAdapter);

        String currentTheme = preferences.getString(Constants.PREF_THEME_MODE, AppSettingsUtil.THEME_SYSTEM);
        binding.spinnerTheme.setSelection(indexOf(themeValues, currentTheme));
        String currentLanguage = preferences.getString(Constants.PREF_LANGUAGE, "");
        binding.spinnerLanguage.setSelection(indexOf(languageValues, currentLanguage));
    }

    private void setupActions() {
        binding.buttonSaveSettings.setOnClickListener(v -> saveAndApplySettings());
        binding.buttonLogout.setOnClickListener(v -> logout());
    }

    private void saveAndApplySettings() {
        String theme = themeValues[binding.spinnerTheme.getSelectedItemPosition()];
        String language = languageValues[binding.spinnerLanguage.getSelectedItemPosition()];

        preferences.edit()
                .putString(Constants.PREF_THEME_MODE, theme)
                .putString(Constants.PREF_LANGUAGE, language)
                .apply();

        AppSettingsUtil.applyTheme(theme);
        AppSettingsUtil.applyLanguage(language);
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
        recreate();
    }

    private void logout() {
        FirebaseUtil.getAuth().signOut();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private int indexOf(String[] values, String selectedValue) {
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(selectedValue)) {
                return i;
            }
        }
        return 0;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
