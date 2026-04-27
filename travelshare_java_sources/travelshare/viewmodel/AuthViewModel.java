package com.example.travelshare.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.travelshare.model.User;
import com.example.travelshare.repository.UserRepository;

public class AuthViewModel extends ViewModel {
    private final UserRepository userRepository;
    private final MutableLiveData<AuthState> authStateLiveData;
    private final MutableLiveData<String> errorMessageLiveData;
    private final MutableLiveData<String> successMessageLiveData;

    public AuthViewModel() {
        this.userRepository = new UserRepository();
        this.authStateLiveData = new MutableLiveData<>(AuthState.IDLE);
        this.errorMessageLiveData = new MutableLiveData<>();
        this.successMessageLiveData = new MutableLiveData<>();
    }

    public LiveData<AuthState> getAuthState() {
        return authStateLiveData;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessageLiveData;
    }

    public LiveData<String> getSuccessMessage() {
        return successMessageLiveData;
    }

    public LiveData<User> getCurrentUser() {
        return userRepository.getCurrentUser();
    }

    public void register(String email, String password, String displayName) {
        if (!validateRegistration(email, password, displayName)) {
            return;
        }

        authStateLiveData.setValue(AuthState.LOADING);
        userRepository.registerUser(email, password, displayName, new UserRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                authStateLiveData.postValue(AuthState.AUTHENTICATED);
            }

            @Override
            public void onError(Exception e) {
                authStateLiveData.postValue(AuthState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    public void login(String email, String password) {
        if (!validateLogin(email, password)) {
            return;
        }

        authStateLiveData.setValue(AuthState.LOADING);
        userRepository.loginUser(email, password, new UserRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                authStateLiveData.postValue(AuthState.AUTHENTICATED);
            }

            @Override
            public void onError(Exception e) {
                authStateLiveData.postValue(AuthState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    public void logout() {
        userRepository.logoutUser();
        authStateLiveData.setValue(AuthState.UNAUTHENTICATED);
    }

    public void checkAuthStatus() {
        if (userRepository.isUserLoggedIn()) {
            userRepository.loadCurrentUser();
            authStateLiveData.setValue(AuthState.AUTHENTICATED);
        } else {
            authStateLiveData.setValue(AuthState.UNAUTHENTICATED);
        }
    }

    public void continueAsGuest() {
        authStateLiveData.setValue(AuthState.ANONYMOUS);
    }

    public void sendPasswordResetEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Email is required");
            return;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Invalid email format");
            return;
        }

        authStateLiveData.setValue(AuthState.LOADING);
        userRepository.sendPasswordResetEmail(email, new UserRepository.AuthCallback() {
            @Override
            public void onSuccess() {
                authStateLiveData.postValue(AuthState.IDLE);
                successMessageLiveData.postValue("Password reset email sent");
            }

            @Override
            public void onError(Exception e) {
                authStateLiveData.postValue(AuthState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    private boolean validateRegistration(String email, String password, String displayName) {
        if (displayName == null || displayName.trim().isEmpty()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Display name is required");
            return false;
        }
        
        if (email == null || email.trim().isEmpty()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Email is required");
            return false;
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Invalid email format");
            return false;
        }

        if (password == null || password.length() < 6) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Password must be at least 6 characters");
            return false;
        }

        return true;
    }

    private boolean validateLogin(String email, String password) {
        if (email == null || email.trim().isEmpty()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Email is required");
            return false;
        }

        if (password == null || password.trim().isEmpty()) {
            authStateLiveData.setValue(AuthState.ERROR);
            errorMessageLiveData.setValue("Password is required");
            return false;
        }

        return true;
    }

    private String getErrorMessage(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return "An error occurred";
        }

        if (message.contains("email address is already in use")) {
            return "This email is already registered";
        } else if (message.contains("password is invalid")) {
            return "Invalid password";
        } else if (message.contains("no user record")) {
            return "No account found with this email";
        } else if (message.contains("network error")) {
            return "Network error. Please check your connection";
        } else {
            return message;
        }
    }

    public enum AuthState {
        IDLE,
        LOADING,
        AUTHENTICATED,
        UNAUTHENTICATED,
        ANONYMOUS,
        ERROR
    }
}
