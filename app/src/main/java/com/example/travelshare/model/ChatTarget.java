package com.example.travelshare.model;

public class ChatTarget {
    private final String id;
    private final String title;
    private final String subtitle;
    private final String type;
    private long timestamp;

    public ChatTarget(String id, String title, String subtitle, String type) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.type = type;
        this.timestamp = 0;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getSubtitle() {
        return subtitle;
    }

    public String getType() {
        return type;
    }
}
