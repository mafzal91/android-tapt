package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.robolectric.Shadows.shadowOf;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.os.Bundle;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.messaging.RemoteMessage;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

/** A push shows a notification, and none of it goes to the phone's log. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class PushLogTest {

    @Test
    public void aPushIsShown_butNotLogged() {
        Context context = ApplicationProvider.getApplicationContext();
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
                .putString("userID", "me").putBoolean("isLoggedIn", true).commit();

        Bundle push = new Bundle();
        push.putString("action", "messager");
        push.putString("message", "see you at noon");
        push.putString("room", "abc123");
        push.putString("roomUsers", "[{\"id\":\"u1\",\"firstName\":\"Jo\"}]");

        ShadowLog.clear();
        Robolectric.buildService(MyFirebaseMessagingService.class).create().get()
                .onMessageReceived(new RemoteMessage(push));

        Notification shown = shadowOf(context.getSystemService(NotificationManager.class))
                .getAllNotifications().get(0);
        assertEquals("see you at noon", shown.extras.getString(Notification.EXTRA_TEXT));

        for (ShadowLog.LogItem line : ShadowLog.getLogs()) {
            for (String part : new String[]{"see you at noon", "abc123", "messager"}) {
                assertFalse(line.tag + ": " + line.msg, String.valueOf(line.msg).contains(part));
            }
        }
    }
}
