package com.linute.linute.API;

import static org.junit.Assert.assertEquals;

import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.Test;

public class MyFirebaseMessagingServiceTest {

    @Test
    public void newPostPushActionsOpenFeedDetail() {
        assertEquals(LinuteConstants.FEED_DETAIL,
                MyFirebaseMessagingService.getNotificationType("friend posted status"));
        assertEquals(LinuteConstants.FEED_DETAIL,
                MyFirebaseMessagingService.getNotificationType("friend posted photo"));
        assertEquals(LinuteConstants.FEED_DETAIL,
                MyFirebaseMessagingService.getNotificationType("friend posted video"));
    }
}
