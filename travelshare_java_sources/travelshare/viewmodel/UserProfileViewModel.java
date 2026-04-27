package com.example.travelshare.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.travelshare.model.Photo;
import com.example.travelshare.model.User;
import com.example.travelshare.repository.PhotoRepository;
import com.example.travelshare.repository.UserRepository;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class UserProfileViewModel extends ViewModel {

    public enum ProfileState {
        IDLE,
        LOADING,
        ERROR
    }

    private final UserRepository userRepository;
    private final PhotoRepository photoRepository;

    private final MutableLiveData<ProfileState> profileStateLiveData = new MutableLiveData<>(ProfileState.IDLE);
    private final MutableLiveData<User> userLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Photo>> photosLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<String> errorMessageLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isFollowingLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isOwnProfileLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> followActionLoadingLiveData = new MutableLiveData<>(false);

    public UserProfileViewModel() {
        this.userRepository = new UserRepository();
        this.photoRepository = new PhotoRepository();
    }

    public LiveData<ProfileState> getProfileState() {
        return profileStateLiveData;
    }

    public LiveData<User> getUser() {
        return userLiveData;
    }

    public LiveData<List<Photo>> getPhotos() {
        return photosLiveData;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessageLiveData;
    }

    public LiveData<Boolean> getIsFollowing() {
        return isFollowingLiveData;
    }

    public LiveData<Boolean> getIsOwnProfile() {
        return isOwnProfileLiveData;
    }

    public LiveData<Boolean> getFollowActionLoading() {
        return followActionLoadingLiveData;
    }

    public void loadProfile(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            profileStateLiveData.setValue(ProfileState.ERROR);
            errorMessageLiveData.setValue("Invalid user ID");
            return;
        }

        profileStateLiveData.setValue(ProfileState.LOADING);
        String currentUserId = FirebaseUtil.getCurrentUserId();
        boolean isOwnProfile = currentUserId != null && currentUserId.equals(userId);
        isOwnProfileLiveData.setValue(isOwnProfile);
        if (!isOwnProfile && currentUserId != null) {
            userRepository.isFollowing(currentUserId, userId, new UserRepository.FollowStatusCallback() {
                @Override
                public void onSuccess(boolean isFollowing) {
                    isFollowingLiveData.postValue(isFollowing);
                }

                @Override
                public void onError(Exception e) {
                    isFollowingLiveData.postValue(false);
                }
            });
        } else {
            isFollowingLiveData.setValue(false);
        }

        userRepository.getUserById(userId, new UserRepository.UserCallback() {
            @Override
            public void onSuccess(User user) {
                userLiveData.postValue(user);
                loadUserPhotos(userId, isOwnProfile);
            }

            @Override
            public void onError(Exception e) {
                profileStateLiveData.postValue(ProfileState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    public void refreshProfile(String userId) {
        loadProfile(userId);
    }

    public void toggleFollow(String targetUserId) {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            errorMessageLiveData.setValue("Please sign in to follow users");
            return;
        }
        if (targetUserId == null || targetUserId.trim().isEmpty()) {
            errorMessageLiveData.setValue("Invalid user ID");
            return;
        }
        if (currentUserId.equals(targetUserId)) {
            return;
        }

        boolean currentlyFollowing = Boolean.TRUE.equals(isFollowingLiveData.getValue());
        followActionLoadingLiveData.setValue(true);
        UserRepository.FollowActionCallback callback = new UserRepository.FollowActionCallback() {
            @Override
            public void onSuccess(boolean isFollowing) {
                followActionLoadingLiveData.postValue(false);
                isFollowingLiveData.postValue(isFollowing);
            }

            @Override
            public void onError(Exception e) {
                followActionLoadingLiveData.postValue(false);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        };

        if (currentlyFollowing) {
            userRepository.unfollowUser(currentUserId, targetUserId, callback);
        } else {
            userRepository.followUser(currentUserId, targetUserId, callback);
        }
    }

    private void loadUserPhotos(String userId, boolean isOwnProfile) {
        photoRepository.getUserPhotos(userId, null, !isOwnProfile, new PhotoRepository.PhotoListCallback() {
            @Override
            public void onSuccess(List<Photo> photos, DocumentSnapshot lastDocument) {
                photosLiveData.postValue(photos);
                profileStateLiveData.postValue(ProfileState.IDLE);
            }

            @Override
            public void onError(Exception e) {
                photosLiveData.postValue(new ArrayList<>());
                profileStateLiveData.postValue(ProfileState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    private String getErrorMessage(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return "An error occurred. Please try again";
        }
        if (message.contains("User not found")) {
            return "User not found";
        }
        if (message.contains("network error") || message.contains("Unable to resolve host")) {
            return "Network error. Please check your connection";
        }
        return message;
    }
}
