package com.example.travelshare.utils;

import com.google.firebase.Timestamp;

import java.util.Date;
import java.util.concurrent.TimeUnit;

public class TimeUtils {
    
    public static String getRelativeTimeString(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        
        Date now = new Date();
        Date then = timestamp.toDate();
        
        long diffMillis = now.getTime() - then.getTime();
        
        if (diffMillis < 0) {
            return "just now";
        }
        
        long seconds = TimeUnit.MILLISECONDS.toSeconds(diffMillis);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis);
        long hours = TimeUnit.MILLISECONDS.toHours(diffMillis);
        long days = TimeUnit.MILLISECONDS.toDays(diffMillis);
        
        if (seconds < 60) {
            return "just now";
        } else if (minutes < 60) {
            return minutes + (minutes == 1 ? " minute ago" : " minutes ago");
        } else if (hours < 24) {
            return hours + (hours == 1 ? " hour ago" : " hours ago");
        } else if (days < 7) {
            return days + (days == 1 ? " day ago" : " days ago");
        } else if (days < 30) {
            long weeks = days / 7;
            return weeks + (weeks == 1 ? " week ago" : " weeks ago");
        } else if (days < 365) {
            long months = days / 30;
            return months + (months == 1 ? " month ago" : " months ago");
        } else {
            long years = days / 365;
            return years + (years == 1 ? " year ago" : " years ago");
        }
    }
    
    public static String getShortRelativeTimeString(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        
        Date now = new Date();
        Date then = timestamp.toDate();
        
        long diffMillis = now.getTime() - then.getTime();
        
        if (diffMillis < 0) {
            return "now";
        }
        
        long seconds = TimeUnit.MILLISECONDS.toSeconds(diffMillis);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis);
        long hours = TimeUnit.MILLISECONDS.toHours(diffMillis);
        long days = TimeUnit.MILLISECONDS.toDays(diffMillis);
        
        if (seconds < 60) {
            return "now";
        } else if (minutes < 60) {
            return minutes + "m";
        } else if (hours < 24) {
            return hours + "h";
        } else if (days < 7) {
            return days + "d";
        } else if (days < 30) {
            return (days / 7) + "w";
        } else if (days < 365) {
            return (days / 30) + "mo";
        } else {
            return (days / 365) + "y";
        }
    }
}
