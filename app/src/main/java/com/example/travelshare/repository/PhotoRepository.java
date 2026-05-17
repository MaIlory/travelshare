package com.example.travelshare.repository;

import android.util.Log;

import com.example.travelshare.BuildConfig;
import com.example.travelshare.model.Comment;
import com.example.travelshare.model.Photo;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PhotoRepository {
    
    private static final String TAG = "PhotoRepository";
    private static final String CLOUDINARY_URL_FORMAT = "https://api.cloudinary.com/v1_1/%s/image/upload";
    private static final String CLOUDINARY_FOLDER_PHOTOS = "travelshare/photos";
    private static final String CLOUDINARY_FOLDER_THUMBNAILS = "travelshare/thumbnails";
    private final FirebaseFirestore db;
    private final NotificationRepository notificationRepository;
    
    public PhotoRepository() {
        this.db = FirebaseUtil.getFirestore();
        this.notificationRepository = new NotificationRepository();
    }
    
    public interface PhotoUploadCallback {
        void onProgress(int progress);
        void onSuccess(String photoId);
        void onError(Exception e);
    }
    
    public interface PhotoCallback {
        void onSuccess(Photo photo);
        void onError(Exception e);
    }
    
    public interface PhotoListCallback {
        void onSuccess(List<Photo> photos, DocumentSnapshot lastDocument);
        void onError(Exception e);
    }

    public interface SimplePhotoListCallback {
        void onSuccess(List<Photo> photos);
        void onError(Exception e);
    }
    
    public interface DeleteCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public interface CommentListCallback {
        void onSuccess(List<Comment> comments);
        void onError(Exception e);
    }

    public interface CommentCallback {
        void onSuccess(Comment comment);
        void onError(Exception e);
    }
    
    public void uploadPhoto(Photo photo, byte[] imageBytes, byte[] thumbnailBytes, PhotoUploadCallback callback) {
        if (photo == null || imageBytes == null || thumbnailBytes == null) {
            callback.onError(new IllegalArgumentException("Photo and image data cannot be null"));
            return;
        }
        
        String userId = FirebaseUtil.getCurrentUserId();
        if (userId == null) {
            callback.onError(new IllegalStateException("User not authenticated"));
            return;
        }
        
        // Generate photo ID
        String photoId = db.collection(Constants.COLLECTION_PHOTOS).document().getId();
        photo.setPhotoId(photoId);
        
        // Upload thumbnail first
        uploadThumbnail(userId, photoId, thumbnailBytes, new UploadCallback() {
            @Override
            public void onSuccess(String thumbnailUrl) {
                photo.setThumbnailUrl(thumbnailUrl);
                // Then upload full image
                uploadFullImage(userId, photoId, imageBytes, photo, callback);
            }
            
            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }
    
    private interface UploadCallback {
        void onSuccess(String url);
        void onError(Exception e);
    }
    
    private void uploadThumbnail(String userId, String photoId, byte[] thumbnailBytes, UploadCallback callback) {
        String publicId = userId + "_" + photoId + "_thumb";
        uploadToCloudinary(thumbnailBytes, publicId, CLOUDINARY_FOLDER_THUMBNAILS, callback);
    }
    
    private void uploadFullImage(String userId, String photoId, byte[] imageBytes, Photo photo, PhotoUploadCallback callback) {
        callback.onProgress(45);
        String publicId = userId + "_" + photoId;
        uploadToCloudinary(imageBytes, publicId, CLOUDINARY_FOLDER_PHOTOS, new UploadCallback() {
            @Override
            public void onSuccess(String url) {
                callback.onProgress(90);
                photo.setImageUrl(url);
                savePhotoMetadata(photo, callback);
            }

            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }
    
    private void savePhotoMetadata(Photo photo, PhotoUploadCallback callback) {
        Map<String, Object> photoData = new HashMap<>();
        photoData.put("photoId", photo.getPhotoId());
        photoData.put("authorId", photo.getAuthorId());
        photoData.put("authorName", photo.getAuthorName());
        photoData.put("imageUrl", photo.getImageUrl());
        photoData.put("thumbnailUrl", photo.getThumbnailUrl());
        photoData.put("description", photo.getDescription());
        photoData.put("location", photo.getLocation());
        photoData.put("locationName", photo.getLocationName());
        photoData.put("locationAddress", photo.getLocationAddress());
        photoData.put("locationType", photo.getLocationType());
        photoData.put("tags", photo.getTags());
        photoData.put("isPublic", photo.isPublic());
        photoData.put("groupIds", photo.getGroupIds());
        photoData.put("createdAt", photo.getCreatedAt());
        photoData.put("likesCount", photo.getLikesCount());
        photoData.put("commentsCount", photo.getCommentsCount());
        
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photo.getPhotoId())
                .set(photoData)
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Photo metadata saved successfully: " + photo.getPhotoId());
                    callback.onSuccess(photo.getPhotoId());
                    createNewPhotoNotificationsBestEffort(photo);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error saving photo metadata", e);
                    callback.onError(e);
                });
    }
    
    public void getPhotoById(String photoId, PhotoCallback callback) {
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photoId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Photo photo = documentSnapshot.toObject(Photo.class);
                        callback.onSuccess(photo);
                    } else {
                        callback.onError(new Exception("Photo not found"));
                    }
                })
                .addOnFailureListener(callback::onError);
    }
    
    public void getUserPhotos(String userId, DocumentSnapshot lastDocument, PhotoListCallback callback) {
        getUserPhotos(userId, lastDocument, false, callback);
    }

    public void getUserPhotos(String userId, DocumentSnapshot lastDocument, boolean publicOnly, PhotoListCallback callback) {
        Query orderedQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("authorId", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(Constants.PAGE_SIZE);

        Query fallbackQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("authorId", userId)
                .limit(Constants.PAGE_SIZE);

        if (publicOnly) {
            orderedQuery = orderedQuery.whereEqualTo("isPublic", true);
            fallbackQuery = fallbackQuery.whereEqualTo("isPublic", true);
        }

        if (lastDocument != null) {
            orderedQuery = orderedQuery.startAfter(lastDocument);
            fallbackQuery = fallbackQuery.startAfter(lastDocument);
        }

        final Query finalOrderedQuery = orderedQuery;
        final Query finalFallbackQuery = fallbackQuery;

        finalOrderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = parsePhotos(queryDocumentSnapshots.getDocuments());

                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);

                    callback.onSuccess(photos, lastDoc);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        Log.w(TAG, "Missing index for user photos query, using fallback", e);
                        finalFallbackQuery.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Photo> photos = parsePhotos(queryDocumentSnapshots.getDocuments());
                                    sortPhotosByCreatedAtDesc(photos);
                                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);
                                    callback.onSuccess(photos, lastDoc);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(e);
                    }
                });
    }
    
    public void updatePhoto(Photo photo, PhotoCallback callback) {
        if (photo == null || photo.getPhotoId() == null) {
            callback.onError(new IllegalArgumentException("Invalid photo"));
            return;
        }
        
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photo.getPhotoId())
                .set(photo)
                .addOnSuccessListener(aVoid -> callback.onSuccess(photo))
                .addOnFailureListener(callback::onError);
    }
    
    public void deletePhoto(String photoId, DeleteCallback callback) {
        if (photoId == null) {
            callback.onError(new IllegalArgumentException("Photo ID cannot be null"));
            return;
        }
        
        // First get the photo to get storage URLs
        getPhotoById(photoId, new PhotoCallback() {
            @Override
            public void onSuccess(Photo photo) {
                // Delete from Storage
                deletePhotoFromStorage(photo, new DeleteCallback() {
                    @Override
                    public void onSuccess() {
                        // Then delete from Firestore
                        db.collection(Constants.COLLECTION_PHOTOS)
                                .document(photoId)
                                .delete()
                                .addOnSuccessListener(aVoid -> callback.onSuccess())
                                .addOnFailureListener(callback::onError);
                    }
                    
                    @Override
                    public void onError(Exception e) {
                        Log.e(TAG, "Error deleting photo from storage", e);
                        // Still try to delete from Firestore
                        db.collection(Constants.COLLECTION_PHOTOS)
                                .document(photoId)
                                .delete()
                                .addOnSuccessListener(aVoid -> callback.onSuccess())
                                .addOnFailureListener(callback::onError);
                    }
                });
            }
            
            @Override
            public void onError(Exception e) {
                callback.onError(e);
            }
        });
    }
    
    private void deletePhotoFromStorage(Photo photo, DeleteCallback callback) {
        // Cloudinary unsigned uploads are not deletable from the mobile client.
        // We keep metadata deletion in Firestore as the source of truth.
        callback.onSuccess();
    }
    
    // Feed methods for Phase 3
    
    public interface LikeCallback {
        void onSuccess(boolean isLiked);
        void onError(Exception e);
    }
    
    public void getPublicPhotos(DocumentSnapshot lastDocument, PhotoListCallback callback) {
        Query orderedQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(Constants.PAGE_SIZE);

        Query fallbackQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .limit(Constants.PAGE_SIZE);

        if (lastDocument != null) {
            orderedQuery = orderedQuery.startAfter(lastDocument);
            fallbackQuery = fallbackQuery.startAfter(lastDocument);
        }

        final Query finalOrderedQuery = orderedQuery;
        final Query finalFallbackQuery = fallbackQuery;

        finalOrderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = parsePhotos(queryDocumentSnapshots.getDocuments());
                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);

                    Log.d(TAG, "Loaded " + photos.size() + " public photos");
                    callback.onSuccess(photos, lastDoc);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        Log.w(TAG, "Missing index for ordered public photos query, using fallback", e);
                        finalFallbackQuery.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Photo> photos = parsePhotos(queryDocumentSnapshots.getDocuments());
                                    sortPhotosByCreatedAtDesc(photos);
                                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);
                                    callback.onSuccess(photos, lastDoc);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        Log.e(TAG, "Error loading public photos", e);
                        callback.onError(e);
                    }
                });
    }

    public void searchPublicPhotos(String searchQuery, String locationType, PhotoListCallback callback) {
        Query orderedQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100);

        Query fallbackQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .limit(100);

        if (locationType != null && !locationType.trim().isEmpty()) {
            orderedQuery = orderedQuery.whereEqualTo("locationType", locationType);
            fallbackQuery = fallbackQuery.whereEqualTo("locationType", locationType);
        }

        final String normalizedSearch = normalize(searchQuery);
        final Query finalOrderedQuery = orderedQuery;
        final Query finalFallbackQuery = fallbackQuery;

        finalOrderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = filterPhotosBySearch(parsePhotos(queryDocumentSnapshots.getDocuments()), normalizedSearch);
                    callback.onSuccess(photos, null);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        Log.w(TAG, "Missing index for ordered search query, using fallback", e);
                        finalFallbackQuery.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Photo> photos = filterPhotosBySearch(
                                            parsePhotos(queryDocumentSnapshots.getDocuments()),
                                            normalizedSearch
                                    );
                                    sortPhotosByCreatedAtDesc(photos);
                                    callback.onSuccess(photos, null);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(e);
                    }
                });
    }

    private boolean matchesSearch(Photo photo, String normalizedSearch) {
        if (normalizedSearch.isEmpty()) {
            return true;
        }

        if (normalize(photo.getDescription()).contains(normalizedSearch)) {
            return true;
        }
        if (normalize(photo.getLocationName()).contains(normalizedSearch)) {
            return true;
        }
        if (normalize(photo.getAuthorName()).contains(normalizedSearch)) {
            return true;
        }
        if (photo.getTags() != null) {
            for (String tag : photo.getTags()) {
                if (normalize(tag).contains(normalizedSearch)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    private List<Photo> parsePhotos(List<DocumentSnapshot> documents) {
        List<Photo> photos = new ArrayList<>();
        for (DocumentSnapshot doc : documents) {
            Photo photo = doc.toObject(Photo.class);
            if (photo != null) {
                photos.add(photo);
            }
        }
        return photos;
    }

    private List<Photo> filterPhotosBySearch(List<Photo> photos, String normalizedSearch) {
        if (normalizedSearch == null || normalizedSearch.isEmpty()) {
            return photos;
        }
        List<Photo> filtered = new ArrayList<>();
        for (Photo photo : photos) {
            if (matchesSearch(photo, normalizedSearch)) {
                filtered.add(photo);
            }
        }
        return filtered;
    }

    private void sortPhotosByCreatedAtDesc(List<Photo> photos) {
        Collections.sort(photos, (p1, p2) -> {
            if (p1.getCreatedAt() == null && p2.getCreatedAt() == null) return 0;
            if (p1.getCreatedAt() == null) return 1;
            if (p2.getCreatedAt() == null) return -1;
            return p2.getCreatedAt().compareTo(p1.getCreatedAt());
        });
    }

    private boolean isIndexRequiredError(Exception e) {
        String message = e != null ? e.getMessage() : null;
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase();
        return (lower.contains("index") && lower.contains("create"))
                || lower.contains("failed_precondition")
                || lower.contains("failed precondition");
    }

    private boolean isPermissionDeniedError(Exception e) {
        String message = e != null ? e.getMessage() : null;
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase();
        return lower.contains("permission denied")
                || lower.contains("permission_denied")
                || lower.contains("missing or insufficient permissions");
    }

    private boolean shouldUseFollowingFallback(Exception e) {
        return isIndexRequiredError(e) || isPermissionDeniedError(e);
    }

    private void uploadToCloudinary(byte[] imageBytes, String publicId, String folder, UploadCallback callback) {
        String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
        String uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET;

        if (cloudName == null || cloudName.trim().isEmpty()
                || uploadPreset == null || uploadPreset.trim().isEmpty()) {
            callback.onError(new IllegalStateException("Cloudinary is not configured"));
            return;
        }

        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                String endpoint = String.format(CLOUDINARY_URL_FORMAT, cloudName);
                String boundary = "----TravelShareBoundary" + System.currentTimeMillis();

                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setDoOutput(true);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(30000);
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);

                try (DataOutputStream outputStream = new DataOutputStream(connection.getOutputStream())) {
                    writeFormField(outputStream, boundary, "upload_preset", uploadPreset);
                    writeFormField(outputStream, boundary, "folder", folder);
                    writeFormField(outputStream, boundary, "public_id", publicId);
                    writeFilePart(outputStream, boundary, "file", publicId + ".jpg", "image/jpeg", imageBytes);
                    outputStream.writeBytes("--" + boundary + "--\r\n");
                    outputStream.flush();
                }

                int responseCode = connection.getResponseCode();
                InputStream responseStream = responseCode >= 200 && responseCode < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                String responseBody = readStream(responseStream);

                if (responseCode >= 200 && responseCode < 300) {
                    String secureUrl = new JSONObject(responseBody).optString("secure_url", "");
                    if (secureUrl.isEmpty()) {
                        callback.onError(new Exception("Cloudinary upload succeeded without secure_url"));
                    } else {
                        callback.onSuccess(secureUrl);
                    }
                } else {
                    callback.onError(new Exception(parseCloudinaryError(responseBody, responseCode)));
                }
            } catch (Exception e) {
                callback.onError(e);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        }).start();
    }

    private void writeFormField(DataOutputStream stream, String boundary, String name, String value) throws Exception {
        stream.writeBytes("--" + boundary + "\r\n");
        stream.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        stream.write(value.getBytes(StandardCharsets.UTF_8));
        stream.writeBytes("\r\n");
    }

    private void writeFilePart(DataOutputStream stream, String boundary, String fieldName, String fileName,
                               String mimeType, byte[] bytes) throws Exception {
        stream.writeBytes("--" + boundary + "\r\n");
        stream.writeBytes("Content-Disposition: form-data; name=\"" + fieldName + "\"; filename=\"" + fileName + "\"\r\n");
        stream.writeBytes("Content-Type: " + mimeType + "\r\n\r\n");
        stream.write(bytes);
        stream.writeBytes("\r\n");
    }

    private String readStream(InputStream inputStream) throws Exception {
        if (inputStream == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line);
            }
        }
        return builder.toString();
    }

    private String parseCloudinaryError(String responseBody, int code) {
        if (responseBody == null || responseBody.isEmpty()) {
            return "Cloudinary upload failed (HTTP " + code + ")";
        }
        try {
            JSONObject root = new JSONObject(responseBody);
            JSONObject error = root.optJSONObject("error");
            if (error != null) {
                String message = error.optString("message", "");
                if (!message.isEmpty()) {
                    return "Cloudinary: " + message;
                }
            }
        } catch (JSONException ignored) {
        }
        return "Cloudinary upload failed (HTTP " + code + ")";
    }
    
    public void getFollowingPhotos(String userId, List<String> followingUserIds, 
                                   DocumentSnapshot lastDocument, PhotoListCallback callback) {
        if (followingUserIds == null || followingUserIds.isEmpty()) {
            callback.onSuccess(new ArrayList<>(), null);
            return;
        }
        
        // Firestore "in" queries are limited to 10 items
        // For now, we'll handle up to 10 followed users
        // Future enhancement: batch queries for more
        List<String> limitedIds = followingUserIds.size() > 10 ? 
                followingUserIds.subList(0, 10) : followingUserIds;
        
        Query query = db.collection(Constants.COLLECTION_PHOTOS)
                .whereIn("authorId", limitedIds)
                .whereEqualTo("isPublic", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(Constants.PAGE_SIZE);
        
        if (lastDocument != null) {
            query = query.startAfter(lastDocument);
        }
        
        query.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = new ArrayList<>();
                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        Photo photo = doc.toObject(Photo.class);
                        if (photo != null) {
                            photos.add(photo);
                        }
                    }
                    
                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);
                    
                    Log.d(TAG, "Loaded " + photos.size() + " following photos");
                    callback.onSuccess(photos, lastDoc);
                })
                .addOnFailureListener(e -> {
                    if (shouldUseFollowingFallback(e)) {
                        Log.w(TAG, "Following query failed, using fallback", e);
                        loadFollowingPhotosFallback(limitedIds, lastDocument, callback);
                    } else {
                        Log.e(TAG, "Error loading following photos", e);
                        callback.onError(e);
                    }
                });
    }

    private void loadFollowingPhotosFallback(List<String> followingUserIds, DocumentSnapshot lastDocument,
                                             PhotoListCallback callback) {
        Query orderedFallback = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200);
        if (lastDocument != null) {
            orderedFallback = orderedFallback.startAfter(lastDocument);
        }

        Query plainFallback = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .limit(200);
        if (lastDocument != null) {
            plainFallback = plainFallback.startAfter(lastDocument);
        }

        final Query finalOrderedFallback = orderedFallback;
        final Query finalPlainFallback = plainFallback;
        final Set<String> followedSet = new HashSet<>(followingUserIds);

        finalOrderedFallback.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = filterFollowedPublicPhotos(queryDocumentSnapshots.getDocuments(), followedSet);
                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);
                    callback.onSuccess(photos, lastDoc);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        finalPlainFallback.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Photo> photos = filterFollowedPublicPhotos(queryDocumentSnapshots.getDocuments(), followedSet);
                                    sortPhotosByCreatedAtDesc(photos);
                                    DocumentSnapshot lastDoc = queryDocumentSnapshots.isEmpty() ? null :
                                            queryDocumentSnapshots.getDocuments().get(queryDocumentSnapshots.size() - 1);
                                    callback.onSuccess(photos, lastDoc);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(e);
                    }
                });
    }

    private List<Photo> filterFollowedPublicPhotos(List<DocumentSnapshot> documents, Set<String> followedSet) {
        List<Photo> filtered = new ArrayList<>();
        for (DocumentSnapshot doc : documents) {
            Photo photo = doc.toObject(Photo.class);
            if (photo != null && photo.getAuthorId() != null && followedSet.contains(photo.getAuthorId())) {
                filtered.add(photo);
            }
        }
        if (filtered.size() > Constants.PAGE_SIZE) {
            return new ArrayList<>(filtered.subList(0, Constants.PAGE_SIZE));
        }
        return filtered;
    }
    
    public void toggleLike(String photoId, String userId, LikeCallback callback) {
        if (photoId == null || userId == null) {
            callback.onError(new IllegalArgumentException("Photo ID and User ID cannot be null"));
            return;
        }
        
        String likeId = userId + "_" + photoId;
        
        // Check if already liked
        db.collection(Constants.COLLECTION_LIKES)
                .document(likeId)
                .get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        // Unlike: remove like document and decrement count
                        unlikePhoto(photoId, likeId, callback);
                    } else {
                        // Like: add like document and increment count
                        likePhoto(photoId, userId, likeId, callback);
                    }
                })
                .addOnFailureListener(callback::onError);
    }
    
    private void likePhoto(String photoId, String userId, String likeId, LikeCallback callback) {
        Map<String, Object> likeData = new HashMap<>();
        likeData.put("likeId", likeId);
        likeData.put("userId", userId);
        likeData.put("photoId", photoId);
        likeData.put("createdAt", com.google.firebase.Timestamp.now());
        
        db.collection(Constants.COLLECTION_LIKES)
                .document(likeId)
                .set(likeData)
                .addOnSuccessListener(aVoid -> {
                    callback.onSuccess(true);
                    incrementLikeCountBestEffort(photoId);
                    createLikeNotificationBestEffort(photoId, userId);
                })
                .addOnFailureListener(callback::onError);
    }
    
    private void unlikePhoto(String photoId, String likeId, LikeCallback callback) {
        db.collection(Constants.COLLECTION_LIKES)
                .document(likeId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    callback.onSuccess(false);
                    decrementLikeCountBestEffort(photoId);
                })
                .addOnFailureListener(callback::onError);
    }

    private void incrementLikeCountBestEffort(String photoId) {
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photoId)
                .update("likesCount", FieldValue.increment(1))
                .addOnFailureListener(e -> Log.w(TAG, "Unable to increment likesCount", e));
    }

    private void decrementLikeCountBestEffort(String photoId) {
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photoId)
                .get()
                .addOnSuccessListener(doc -> {
                    Long likesCount = doc.getLong("likesCount");
                    long current = likesCount == null ? 0L : likesCount;
                    long updated = Math.max(0L, current - 1L);
                    db.collection(Constants.COLLECTION_PHOTOS)
                            .document(photoId)
                            .update("likesCount", updated)
                            .addOnFailureListener(e -> Log.w(TAG, "Unable to decrement likesCount", e));
                })
                .addOnFailureListener(e -> Log.w(TAG, "Unable to read likesCount for decrement", e));
    }

    private void incrementCommentCountBestEffort(String photoId) {
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photoId)
                .update("commentsCount", FieldValue.increment(1))
                .addOnFailureListener(e -> Log.w(TAG, "Unable to increment commentsCount", e));
    }

    private void createLikeNotificationBestEffort(String photoId, String userId) {
        db.collection(Constants.COLLECTION_PHOTOS)
                .document(photoId)
                .get()
                .addOnSuccessListener(doc -> {
                    String targetUserId = doc.getString("authorId");
                    if (targetUserId == null || targetUserId.equals(userId)) {
                        return;
                    }
                    String fromUserName = FirebaseUtil.getCurrentUser() != null
                            ? (FirebaseUtil.getCurrentUser().getDisplayName() != null
                            ? FirebaseUtil.getCurrentUser().getDisplayName()
                            : FirebaseUtil.getCurrentUser().getEmail())
                            : "Someone";
                    String message = fromUserName + " liked your photo";
                    notificationRepository.createNotification(
                            targetUserId,
                            Constants.NOTIFICATION_TYPE_NEW_LIKE,
                            userId,
                            fromUserName,
                            photoId,
                            message,
                            new NotificationRepository.ActionCallback() {
                                @Override
                                public void onSuccess() {
                                }

                                @Override
                                public void onError(Exception e) {
                                    Log.w(TAG, "Unable to create like notification", e);
                                }
                            }
                    );
                })
                .addOnFailureListener(e -> Log.w(TAG, "Unable to read photo for like notification", e));
    }

    private void createNewPhotoNotificationsBestEffort(Photo photo) {
        if (photo == null || !photo.isPublic()) {
            return;
        }

        String authorId = photo.getAuthorId();
        if (authorId == null || authorId.trim().isEmpty()) {
            return;
        }

        String fromUserName = photo.getAuthorName();
        if (fromUserName == null || fromUserName.trim().isEmpty()) {
            if (FirebaseUtil.getCurrentUser() != null) {
                if (FirebaseUtil.getCurrentUser().getDisplayName() != null
                        && !FirebaseUtil.getCurrentUser().getDisplayName().trim().isEmpty()) {
                    fromUserName = FirebaseUtil.getCurrentUser().getDisplayName();
                } else {
                    fromUserName = FirebaseUtil.getCurrentUser().getEmail();
                }
            }
        }
        if (fromUserName == null || fromUserName.trim().isEmpty()) {
            fromUserName = "Someone";
        }

        final String senderName = fromUserName;
        final String message = senderName + " posted a new photo";
        db.collection(Constants.COLLECTION_FOLLOWS)
                .whereEqualTo("followingId", authorId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    for (DocumentSnapshot followDoc : queryDocumentSnapshots.getDocuments()) {
                        String followerId = followDoc.getString("followerId");
                        if (followerId == null || followerId.trim().isEmpty() || followerId.equals(authorId)) {
                            continue;
                        }
                        notificationRepository.createNotification(
                                followerId,
                                Constants.NOTIFICATION_TYPE_NEW_PHOTO,
                                authorId,
                                senderName,
                                photo.getPhotoId(),
                                message,
                                new NotificationRepository.ActionCallback() {
                                    @Override
                                    public void onSuccess() {
                                    }

                                    @Override
                                    public void onError(Exception e) {
                                        Log.w(TAG, "Unable to create new photo notification", e);
                                    }
                                }
                        );
                    }
                })
                .addOnFailureListener(e -> Log.w(TAG, "Unable to read followers for post notification", e));
    }
    
    public void getLikeStatus(String photoId, String userId, LikeCallback callback) {
        if (photoId == null || userId == null) {
            callback.onSuccess(false);
            return;
        }
        
        String likeId = userId + "_" + photoId;
        
        db.collection(Constants.COLLECTION_LIKES)
                .document(likeId)
                .get()
                .addOnSuccessListener(documentSnapshot -> 
                    callback.onSuccess(documentSnapshot.exists())
                )
                .addOnFailureListener(e -> callback.onSuccess(false));
    }

    public void getPublicPhotosForMap(SimplePhotoListCallback callback) {
        Query orderedQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(200);

        Query fallbackQuery = db.collection(Constants.COLLECTION_PHOTOS)
                .whereEqualTo("isPublic", true)
                .limit(200);

        orderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Photo> photos = parsePhotosWithLocation(queryDocumentSnapshots.getDocuments());
                    callback.onSuccess(photos);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        fallbackQuery.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Photo> photos = parsePhotosWithLocation(queryDocumentSnapshots.getDocuments());
                                    sortPhotosByCreatedAtDesc(photos);
                                    callback.onSuccess(photos);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(e);
                    }
                });
    }

    private List<Photo> parsePhotosWithLocation(List<DocumentSnapshot> documents) {
        List<Photo> photos = new ArrayList<>();
        for (DocumentSnapshot doc : documents) {
            Photo photo = doc.toObject(Photo.class);
            if (photo != null && photo.getLocation() != null) {
                photos.add(photo);
            }
        }
        return photos;
    }

    public void getPhotoComments(String photoId, CommentListCallback callback) {
        if (photoId == null || photoId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Photo ID cannot be null"));
            return;
        }

        Query orderedQuery = db.collection(Constants.COLLECTION_COMMENTS)
                .whereEqualTo("photoId", photoId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100);

        Query fallbackQuery = db.collection(Constants.COLLECTION_COMMENTS)
                .whereEqualTo("photoId", photoId)
                .limit(100);

        orderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Comment> comments = parseComments(queryDocumentSnapshots.getDocuments());
                    callback.onSuccess(comments);
                })
                .addOnFailureListener(e -> {
                    if (isIndexRequiredError(e)) {
                        fallbackQuery.get()
                                .addOnSuccessListener(queryDocumentSnapshots -> {
                                    List<Comment> comments = parseComments(queryDocumentSnapshots.getDocuments());
                                    sortCommentsByCreatedAtDesc(comments);
                                    callback.onSuccess(comments);
                                })
                                .addOnFailureListener(callback::onError);
                    } else {
                        callback.onError(e);
                    }
                });
    }

    public void addComment(String photoId, String userId, String userName, String userPhotoUrl, String text,
                           String targetUserId,
                           CommentCallback callback) {
        if (photoId == null || photoId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Photo ID cannot be null"));
            return;
        }
        if (userId == null || userId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User ID cannot be null"));
            return;
        }
        if (text == null || text.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Comment cannot be empty"));
            return;
        }

        String commentId = db.collection(Constants.COLLECTION_COMMENTS).document().getId();
        Comment comment = new Comment();
        comment.setCommentId(commentId);
        comment.setPhotoId(photoId);
        comment.setUserId(userId);
        comment.setUserName(userName);
        comment.setUserPhotoUrl(userPhotoUrl);
        comment.setText(text.trim());
        comment.setCreatedAt(Timestamp.now());

        Map<String, Object> commentData = new HashMap<>();
        commentData.put("commentId", comment.getCommentId());
        commentData.put("photoId", comment.getPhotoId());
        commentData.put("userId", comment.getUserId());
        commentData.put("userName", comment.getUserName());
        commentData.put("userPhotoUrl", comment.getUserPhotoUrl());
        commentData.put("text", comment.getText());
        commentData.put("createdAt", comment.getCreatedAt());

        DocumentReference commentRef = db.collection(Constants.COLLECTION_COMMENTS).document(commentId);
        commentRef.set(commentData)
                .addOnSuccessListener(unused -> {
                    incrementCommentCountBestEffort(photoId);
                    if (targetUserId != null && !targetUserId.trim().isEmpty() && !targetUserId.equals(userId)) {
                        String message = userName + " commented on your photo";
                        notificationRepository.createNotification(
                                targetUserId,
                                Constants.NOTIFICATION_TYPE_NEW_COMMENT,
                                userId,
                                userName,
                                photoId,
                                message,
                                new NotificationRepository.ActionCallback() {
                                    @Override
                                    public void onSuccess() {
                                        callback.onSuccess(comment);
                                    }

                                    @Override
                                    public void onError(Exception e) {
                                        callback.onSuccess(comment);
                                    }
                                }
                        );
                    } else {
                        callback.onSuccess(comment);
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    private List<Comment> parseComments(List<DocumentSnapshot> documents) {
        List<Comment> comments = new ArrayList<>();
        for (DocumentSnapshot doc : documents) {
            Comment comment = doc.toObject(Comment.class);
            if (comment != null) {
                comments.add(comment);
            }
        }
        return comments;
    }

    private void sortCommentsByCreatedAtDesc(List<Comment> comments) {
        Collections.sort(comments, (c1, c2) -> {
            if (c1.getCreatedAt() == null && c2.getCreatedAt() == null) return 0;
            if (c1.getCreatedAt() == null) return 1;
            if (c2.getCreatedAt() == null) return -1;
            return c2.getCreatedAt().compareTo(c1.getCreatedAt());
        });
    }
}
