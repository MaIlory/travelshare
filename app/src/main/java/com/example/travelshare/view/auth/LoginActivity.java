package com.example.travelshare.view.auth;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.EditText;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.example.travelshare.MainActivity;
import com.example.travelshare.R;
import com.example.travelshare.databinding.ActivityLoginBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.example.travelshare.viewmodel.AuthViewModel;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding binding;
    private AuthViewModel authViewModel;
    private SharedPreferences prefs;
    private static final String PREFS_NAME = "TravelSharePrefs";
    private static final String KEY_IS_GUEST = "is_guest";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);

        setupObservers();
        setupClickListeners();
        
        // Check if user is already logged in
        authViewModel.checkAuthStatus();
    }

    private void setupObservers() {
        authViewModel.getAuthState().observe(this, authState -> {
            switch (authState) {
                case LOADING:
                    showLoading(true);
                    break;
                case AUTHENTICATED:
                    showLoading(false);
                    // Clear guest flag when user authenticates
                    prefs.edit().putBoolean(KEY_IS_GUEST, false).apply();
                    navigateToMain();
                    break;
                case ANONYMOUS:
                    showLoading(false);
                    // Set guest flag
                    prefs.edit().putBoolean(KEY_IS_GUEST, true).apply();
                    navigateToMain();
                    break;
                case ERROR:
                    showLoading(false);
                    break;
                case UNAUTHENTICATED:
                case IDLE:
                    showLoading(false);
                    break;
            }
        });

        authViewModel.getErrorMessage().observe(this, errorMessage -> {
            if (errorMessage != null && !errorMessage.isEmpty()) {
                Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });

        authViewModel.getSuccessMessage().observe(this, successMessage -> {
            if (successMessage != null && !successMessage.isEmpty()) {
                Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setupClickListeners() {
        binding.buttonSignIn.setOnClickListener(v -> handleSignIn());
        
        binding.buttonContinueAsGuest.setOnClickListener(v -> {
            authViewModel.continueAsGuest();
        });

        binding.textViewSignUp.setOnClickListener(v -> {
            Intent intent = new Intent(LoginActivity.this, RegisterActivity.class);
            startActivity(intent);
        });

        binding.textViewForgotPassword.setOnClickListener(v -> {
            showForgotPasswordDialog();
        });
    }

    private void showForgotPasswordDialog() {
        EditText emailInput = new EditText(this);
        emailInput.setHint(getString(R.string.email_address));
        emailInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        String currentEmail = binding.editTextEmail.getText() != null
                ? binding.editTextEmail.getText().toString().trim()
                : "";
        if (!currentEmail.isEmpty()) {
            emailInput.setText(currentEmail);
            emailInput.setSelection(currentEmail.length());
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.forgot_password)
                .setMessage(R.string.forgot_password_dialog_message)
                .setView(emailInput)
                .setPositiveButton(R.string.send_reset_link, (dialog, which) -> {
                    String email = emailInput.getText() == null ? "" : emailInput.getText().toString().trim();
                    authViewModel.sendPasswordResetEmail(email);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void handleSignIn() {
        String email = binding.editTextEmail.getText().toString().trim();
        String password = binding.editTextPassword.getText().toString();

        authViewModel.login(email, password);
    }

    private void showLoading(boolean isLoading) {
        if (isLoading) {
            binding.progressBar.setVisibility(View.VISIBLE);
            binding.buttonSignIn.setEnabled(false);
            binding.buttonContinueAsGuest.setEnabled(false);
        } else {
            binding.progressBar.setVisibility(View.GONE);
            binding.buttonSignIn.setEnabled(true);
            binding.buttonContinueAsGuest.setEnabled(true);
        }
    }

    private void navigateToMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
