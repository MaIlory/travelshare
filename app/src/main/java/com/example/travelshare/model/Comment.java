package com.example.travelshare.model;

import com.google.firebase.Timestamp;

public class Comment {
    private String commentId;
    private String photoId;
    private String userId;
    private String userName;
    private String userPhotoUrl;
    private String text;
    private Timestamp createdAt;

    public Comment() {
        // Default constructor required for Firestore
    }

    public Comment(String commentId, String photoId, String userId, String userName, String text) {
        this.commentId = commentId;
        this.photoId = photoId;
        this.userId = userId;
        this.userName = userName;
        this.text = text;
        this.createdAt = Timestamp.now();
    }

    // Getters and Setters
    public String getCommentId() {
        return commentId;
    }

    public void setCommentId(String commentId) {
        this.commentId = commentId;
    }

    public String getPhotoId() {
        return photoId;
    }

    public void setPhotoId(String photoId) {
        this.photoId = photoId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public String getUserPhotoUrl() {
        return userPhotoUrl;
    }

    public void setUserPhotoUrl(String userPhotoUrl) {
        this.userPhotoUrl = userPhotoUrl;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
