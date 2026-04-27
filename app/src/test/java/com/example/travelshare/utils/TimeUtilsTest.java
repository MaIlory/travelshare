package com.example.travelshare.utils;

import static org.junit.Assert.assertEquals;

import com.google.firebase.Timestamp;

import org.junit.Test;

public class TimeUtilsTest {

    @Test
    public void getRelativeTimeString_nullTimestamp_returnsEmpty() {
        assertEquals("", TimeUtils.getRelativeTimeString(null));
    }

    @Test
    public void getRelativeTimeString_recentTimestamp_returnsJustNow() {
        Timestamp timestamp = Timestamp.now();
        assertEquals("just now", TimeUtils.getRelativeTimeString(timestamp));
    }

    @Test
    public void getRelativeTimeString_twoHoursAgo_returnsHoursFormat() {
        long twoHoursAgoMillis = System.currentTimeMillis() - (2L * 60L * 60L * 1000L);
        Timestamp timestamp = new Timestamp(twoHoursAgoMillis / 1000L, 0);
        assertEquals("2 hours ago", TimeUtils.getRelativeTimeString(timestamp));
    }

    @Test
    public void getShortRelativeTimeString_nullTimestamp_returnsEmpty() {
        assertEquals("", TimeUtils.getShortRelativeTimeString(null));
    }

    @Test
    public void getShortRelativeTimeString_recentTimestamp_returnsNow() {
        Timestamp timestamp = Timestamp.now();
        assertEquals("now", TimeUtils.getShortRelativeTimeString(timestamp));
    }

    @Test
    public void getShortRelativeTimeString_threeDaysAgo_returnsDayFormat() {
        long threeDaysAgoMillis = System.currentTimeMillis() - (3L * 24L * 60L * 60L * 1000L);
        Timestamp timestamp = new Timestamp(threeDaysAgoMillis / 1000L, 0);
        assertEquals("3d", TimeUtils.getShortRelativeTimeString(timestamp));
    }
}
