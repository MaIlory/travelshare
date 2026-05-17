package com.example.travelshare.repository;

import com.example.travelshare.model.AppNotification;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NotificationRepository {

    private final FirebaseFirestore firestore;

    public NotificationRepository() {
        this.firestore = FirebaseUtil.getFirestore();
    }

    public interface NotificationListCallback {
        void onSuccess(List<AppNotification> notifications);
        void onError(Exception e);
    }

    public interface ActionCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public void createNotification(String targetUserId, String type, String fromUserId, String fromUserName,
                                   String photoId, String message, ActionCallback callback) {
        if (targetUserId == null || targetUserId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Target user ID is required"));
            return;
        }
        if (fromUserId != null && fromUserId.equals(targetUserId)) {
            callback.onSuccess();
            return;
        }

        String notificationId = firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document().getId();
        Map<String, Object> data = new HashMap<>();
        data.put("notificationId", notificationId);
        data.put("userId", targetUserId);
        data.put("type", type);
        data.put("fromUserId", fromUserId);
        data.put("fromUserName", fromUserName);
        data.put("photoId", photoId);
        data.put("message", message);
        data.put("isRead", false);
        data.put("createdAt", Timestamp.now());

        firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .set(data)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }

    public void getUserNotifications(String userId, NotificationListCallback callback) {
        if (userId == null || userId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("User ID is required"));
            return;
        }

        firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .whereEqualTo("userId", userId)
                .limit(100)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<AppNotification> notifications = new ArrayList<>();
                    for (DocumentSnapshot doc : queryDocumentSnapshots.getDocuments()) {
                        AppNotification notification = doc.toObject(AppNotification.class);
                        if (notification != null) {
                            notifications.add(notification);
                        }
                    }
                    Collections.sort(notifications, new Comparator<AppNotification>() {
                        @Override
                        public int compare(AppNotification first, AppNotification second) {
                            Timestamp firstTimestamp = first.getCreatedAt();
                            Timestamp secondTimestamp = second.getCreatedAt();
                            if (firstTimestamp == null && secondTimestamp == null) {
                                return 0;
                            }
                            if (firstTimestamp == null) {
                                return 1;
                            }
                            if (secondTimestamp == null) {
                                return -1;
                            }
                            return secondTimestamp.compareTo(firstTimestamp);
                        }
                    });
                    callback.onSuccess(notifications);
                })
                .addOnFailureListener(callback::onError);
    }

    public void markAsRead(String notificationId, ActionCallback callback) {
        if (notificationId == null || notificationId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Notification ID is required"));
            return;
        }

        firestore.collection(Constants.COLLECTION_NOTIFICATIONS)
                .document(notificationId)
                .update("isRead", true)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }
}
