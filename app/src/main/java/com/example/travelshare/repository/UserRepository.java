package com.example.travelshare.repository;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.travelshare.model.User;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UserRepository {
    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;
    private final MutableLiveData<User> currentUserLiveData;
    private final NotificationRepository notificationRepository;

    public UserRepository() {
        this.firebaseAuth = FirebaseUtil.getAuth();
        this.firestore = FirebaseUtil.getFirestore();
        this.currentUserLiveData = new MutableLiveData<>();
        this.notificationRepository = new NotificationRepository();
    }

    public LiveData<User> getCurrentUser() {
        return currentUserLiveData;
    }

    public void loadCurrentUser() {
        FirebaseUser firebaseUser = firebaseAuth.getCurrentUser();
        if (firebaseUser != null) {
            getUserById(firebaseUser.getUid(), new UserCallback() {
                @Override
                public void onSuccess(User user) {
                    currentUserLiveData.postValue(user);
                }

                @Override
                public void onError(Exception e) {
                    currentUserLiveData.postValue(null);
                }
            });
        } else {
            currentUserLiveData.postValue(null);
        }
    }

    public void registerUser(String email, String password, String displayName, AuthCallback callback) {
        firebaseAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        // Update Firebase Auth profile with display name
                        com.google.firebase.auth.UserProfileChangeRequest profileUpdates = 
                            new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                .setDisplayName(displayName)
                                .build();
                        
                        firebaseUser.updateProfile(profileUpdates)
                                .addOnSuccessListener(aVoid -> {
                                    // Now create Firestore document
                                    User user = new User(firebaseUser.getUid(), email, displayName);
                                    createUserDocument(user, callback);
                                })
                                .addOnFailureListener(e -> {
                                    // Even if profile update fails, try to create Firestore document
                                    User user = new User(firebaseUser.getUid(), email, displayName);
                                    createUserDocument(user, callback);
                                });
                    } else {
                        callback.onError(new Exception("User creation failed"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void loginUser(String email, String password, AuthCallback callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser != null) {
                        // Load user data from Firestore
                        getUserById(firebaseUser.getUid(), new UserCallback() {
                            @Override
                            public void onSuccess(User user) {
                                // Update Firebase Auth profile if displayName is different
                                if (user.getDisplayName() != null && 
                                    !user.getDisplayName().equals(firebaseUser.getDisplayName())) {
                                    com.google.firebase.auth.UserProfileChangeRequest profileUpdates = 
                                        new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                            .setDisplayName(user.getDisplayName())
                                            .build();
                                    
                                    firebaseUser.updateProfile(profileUpdates)
                                            .addOnCompleteListener(task -> {
                                                currentUserLiveData.postValue(user);
                                                callback.onSuccess();
                                            });
                                } else {
                                    currentUserLiveData.postValue(user);
                                    callback.onSuccess();
                                }
                            }

                            @Override
                            public void onError(Exception e) {
                                // If Firestore user doesn't exist, create it from Firebase Auth
                                User newUser = new User(firebaseUser.getUid(), 
                                                       firebaseUser.getEmail(), 
                                                       firebaseUser.getDisplayName());
                                createUserDocument(newUser, callback);
                            }
                        });
                    } else {
                        callback.onError(new Exception("Login failed"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void sendPasswordResetEmail(String email, AuthCallback callback) {
        if (email == null || email.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Email is required"));
            return;
        }

        firebaseAuth.sendPasswordResetEmail(email.trim())
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }

    public void logoutUser() {
        firebaseAuth.signOut();
        currentUserLiveData.postValue(null);
    }

    public boolean isUserLoggedIn() {
        return firebaseAuth.getCurrentUser() != null;
    }

    public String getCurrentUserId() {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    private void createUserDocument(User user, AuthCallback callback) {
        firestore.collection(Constants.COLLECTION_USERS)
                .document(user.getUserId())
                .set(user)
                .addOnSuccessListener(aVoid -> {
                    currentUserLiveData.postValue(user);
                    callback.onSuccess();
                })
                .addOnFailureListener(callback::onError);
    }

    public void getUserById(String userId, UserCallback callback) {
        firestore.collection(Constants.COLLECTION_USERS)
                .document(userId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        User user = documentSnapshot.toObject(User.class);
                        callback.onSuccess(user);
                    } else {
                        callback.onError(new Exception("User not found"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public void getAllUsers(int limit, UserListCallback callback) {
        int safeLimit = limit <= 0 ? 100 : Math.min(limit, 300);

        Query orderedQuery = firestore.collection(Constants.COLLECTION_USERS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit);

        Query fallbackQuery = firestore.collection(Constants.COLLECTION_USERS)
                .limit(safeLimit);

        orderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots ->
                        callback.onSuccess(parseUsers(queryDocumentSnapshots.getDocuments()))
                )
                .addOnFailureListener(e -> fallbackQuery.get()
                        .addOnSuccessListener(queryDocumentSnapshots ->
                                callback.onSuccess(parseUsers(queryDocumentSnapshots.getDocuments()))
                        )
                        .addOnFailureListener(callback::onError));
    }

    public void updateUser(User user, UpdateCallback callback) {
        firestore.collection(Constants.COLLECTION_USERS)
                .document(user.getUserId())
                .set(user)
                .addOnSuccessListener(aVoid -> {
                    currentUserLiveData.postValue(user);
                    callback.onSuccess();
                })
                .addOnFailureListener(callback::onError);
    }

    public void updateUserProfile(String displayName, String bio, UpdateCallback callback) {
        String userId = getCurrentUserId();
        if (userId == null) {
            callback.onError(new Exception("User not logged in"));
            return;
        }

        firestore.collection(Constants.COLLECTION_USERS)
                .document(userId)
                .update("displayName", displayName, "bio", bio)
                .addOnSuccessListener(aVoid -> {
                    loadCurrentUser();
                    callback.onSuccess();
                })
                .addOnFailureListener(callback::onError);
    }

    public void isFollowing(String followerId, String followingId, FollowStatusCallback callback) {
        if (followerId == null || followingId == null) {
            callback.onSuccess(false);
            return;
        }

        String followId = followerId + "_" + followingId;
        firestore.collection(Constants.COLLECTION_FOLLOWS)
                .document(followId)
                .get()
                .addOnSuccessListener(documentSnapshot -> callback.onSuccess(documentSnapshot.exists()))
                .addOnFailureListener(callback::onError);
    }

    public void followUser(String followerId, String followingId, FollowActionCallback callback) {
        if (followerId == null || followerId.trim().isEmpty() || followingId == null || followingId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid user IDs"));
            return;
        }
        if (followerId.equals(followingId)) {
            callback.onError(new IllegalArgumentException("Cannot follow yourself"));
            return;
        }

        String followId = followerId + "_" + followingId;
        Map<String, Object> followData = new HashMap<>();
        followData.put("followId", followId);
        followData.put("followerId", followerId);
        followData.put("followingId", followingId);
        followData.put("createdAt", Timestamp.now());

        firestore.collection(Constants.COLLECTION_FOLLOWS)
                .document(followId)
                .set(followData)
                .addOnSuccessListener(unused -> {
                    String fromUserName = "Someone";
                    FirebaseUser currentUser = firebaseAuth.getCurrentUser();
                    if (currentUser != null) {
                        if (currentUser.getDisplayName() != null && !currentUser.getDisplayName().trim().isEmpty()) {
                            fromUserName = currentUser.getDisplayName();
                        } else if (currentUser.getEmail() != null) {
                            fromUserName = currentUser.getEmail();
                        }
                    }
                    String message = fromUserName + " started following you";
                    notificationRepository.createNotification(
                            followingId,
                            Constants.NOTIFICATION_TYPE_NEW_FOLLOWER,
                            followerId,
                            fromUserName,
                            null,
                            message,
                            new NotificationRepository.ActionCallback() {
                                @Override
                                public void onSuccess() {
                                    callback.onSuccess(true);
                                }

                                @Override
                                public void onError(Exception e) {
                                    callback.onSuccess(true);
                                }
                            }
                    );
                })
                .addOnFailureListener(callback::onError);
    }

    public void unfollowUser(String followerId, String followingId, FollowActionCallback callback) {
        if (followerId == null || followerId.trim().isEmpty() || followingId == null || followingId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid user IDs"));
            return;
        }

        String followId = followerId + "_" + followingId;
        firestore.collection(Constants.COLLECTION_FOLLOWS)
                .document(followId)
                .delete()
                .addOnSuccessListener(unused -> callback.onSuccess(false))
                .addOnFailureListener(callback::onError);
    }

    public interface FollowStatusCallback {
        void onSuccess(boolean isFollowing);
        void onError(Exception e);
    }

    public interface FollowActionCallback {
        void onSuccess(boolean isFollowing);
        void onError(Exception e);
    }

    public interface AuthCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public interface UserCallback {
        void onSuccess(User user);
        void onError(Exception e);
    }

    public interface UserListCallback {
        void onSuccess(List<User> users);
        void onError(Exception e);
    }

    public interface UpdateCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private List<User> parseUsers(List<DocumentSnapshot> documents) {
        List<User> users = new ArrayList<>();
        for (DocumentSnapshot snapshot : documents) {
            User user = snapshot.toObject(User.class);
            if (user == null) {
                continue;
            }
            if (user.getUserId() == null || user.getUserId().trim().isEmpty()) {
                user.setUserId(snapshot.getId());
            }
            users.add(user);
        }
        return users;
    }
}
