package com.example.travelshare.utils;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;

public class FirebaseUtil {
    private static FirebaseAuth firebaseAuth;
    private static FirebaseFirestore firestore;
    private static FirebaseStorage storage;

    public static FirebaseAuth getAuth() {
        if (firebaseAuth == null) {
            firebaseAuth = FirebaseAuth.getInstance();
        }
        return firebaseAuth;
    }

    public static FirebaseFirestore getFirestore() {
        if (firestore == null) {
            firestore = FirebaseFirestore.getInstance();
        }
        return firestore;
    }

    public static FirebaseStorage getStorage() {
        if (storage == null) {
            storage = FirebaseStorage.getInstance();
        }
        return storage;
    }

    public static FirebaseUser getCurrentUser() {
        return getAuth().getCurrentUser();
    }

    public static boolean isUserAuthenticated() {
        return getCurrentUser() != null;
    }

    public static String getCurrentUserId() {
        FirebaseUser user = getCurrentUser();
        return user != null ? user.getUid() : null;
    }

    public static StorageReference getPhotosStorageReference() {
        return getStorage().getReference().child("photos");
    }

    public static StorageReference getThumbnailsStorageReference() {
        return getStorage().getReference().child("thumbnails");
    }

    public static StorageReference getProfilePicturesStorageReference() {
        return getStorage().getReference().child("profile_pictures");
    }
}
