package com.example.travelshare.utils;

public class Constants {
    
    // Firestore Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_PHOTOS = "photos";
    public static final String COLLECTION_GROUPS = "groups";
    public static final String COLLECTION_LIKES = "likes";
    public static final String COLLECTION_COMMENTS = "comments";
    public static final String COLLECTION_FOLLOWS = "follows";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";
    public static final String COLLECTION_REPORTS = "reports";
    public static final String COLLECTION_MESSAGES = "messages";
    
    // Location Types
    public static final String LOCATION_TYPE_NATURE = "nature";
    public static final String LOCATION_TYPE_MUSEUM = "museum";
    public static final String LOCATION_TYPE_STREET = "street";
    public static final String LOCATION_TYPE_SHOP = "shop";
    public static final String LOCATION_TYPE_RESTAURANT = "restaurant";
    public static final String LOCATION_TYPE_MONUMENT = "monument";
    public static final String LOCATION_TYPE_OTHER = "other";
    
    // Pagination
    public static final int PAGE_SIZE = 20;
    
    // Notification Types
    public static final String NOTIFICATION_TYPE_NEW_FOLLOWER = "NEW_FOLLOWER";
    public static final String NOTIFICATION_TYPE_NEW_PHOTO = "NEW_PHOTO";
    public static final String NOTIFICATION_TYPE_NEW_LIKE = "NEW_LIKE";
    public static final String NOTIFICATION_TYPE_NEW_COMMENT = "NEW_COMMENT";
    public static final String NOTIFICATION_TYPE_NEW_GROUP_PHOTO = "NEW_GROUP_PHOTO";
    
    // Intent Extra Keys
    public static final String EXTRA_PHOTO_ID = "photo_id";
    public static final String EXTRA_USER_ID = "user_id";
    public static final String EXTRA_GROUP_ID = "group_id";
    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_CHAT_TITLE = "chat_title";
    public static final String EXTRA_CHAT_TYPE = "chat_type";
    public static final String EXTRA_CHAT_PEER_ID = "chat_peer_id";
    public static final String EXTRA_SHARED_PHOTO_ID = "shared_photo_id";
    
    // Shared Preferences
    public static final String PREFS_NAME = "TravelSharePrefs";
    public static final String PREF_THEME_MODE = "theme_mode";
    public static final String PREF_LANGUAGE = "language";
    
    // Request Codes
    public static final int REQUEST_IMAGE_CAPTURE = 1001;
    public static final int REQUEST_IMAGE_PICK = 1002;
    public static final int REQUEST_LOCATION_PERMISSION = 1003;
    public static final int REQUEST_CAMERA_PERMISSION = 1004;
    public static final int REQUEST_STORAGE_PERMISSION = 1005;
}
