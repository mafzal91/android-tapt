package com.linute.linute.API;

import static com.linute.linute.API.FakeServer.context;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import android.content.pm.PackageInfo;
import android.os.Build;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

/** What the app tells the server about the phone. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class DeviceInfoSingletonTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    @Test
    public void values() throws Exception {
        DeviceInfoSingleton device = DeviceInfoSingleton.getInstance(context());

        assertEquals("device", device.getUdid());
        assertEquals("android", device.getType());
        assertEquals(String.valueOf(Build.VERSION.SDK_INT), device.getOS());
        assertEquals(Build.MODEL, device.getModel());
        PackageInfo app = context().getPackageManager().getPackageInfo(context().getPackageName(), 0);
        assertEquals(app.versionName, device.getVersionName());
        assertEquals(String.valueOf(app.versionCode), device.getVersionCode());
    }

    @Test
    public void isMadeOnce() {
        DeviceInfoSingleton device = DeviceInfoSingleton.getInstance(context());
        assertSame(device, DeviceInfoSingleton.getInstance(context()));
        assertSame(device, DeviceInfoSingleton.getInstance(null));
    }

    @Test
    public void needsAContextTheFirstTime() {
        FakeServer.forgetDevice();
        assertThrows(NullPointerException.class, () -> DeviceInfoSingleton.getInstance(null));
        // and the failed try leaves nothing behind
        assertEquals("device", DeviceInfoSingleton.getInstance(context()).getUdid());
    }

    @Test
    public void pushToken() {
        assertEquals("", DeviceInfoSingleton.getInstance(context()).getDeviceToken());

        FakeServer.preferences().edit().putString(QuickstartPreferences.OUR_TOKEN, "saved").commit();
        FakeServer.useDevice("device");
        DeviceInfoSingleton device = DeviceInfoSingleton.getInstance(context());
        assertEquals("saved", device.getDeviceToken());

        device.setDeviceToken("new");
        assertEquals("new", DeviceInfoSingleton.getInstance(context()).getDeviceToken());
        device.setDeviceToken(null);
        assertNull(device.getDeviceToken());
    }

    @Test
    public void withoutADeviceId() {
        FakeServer.useDevice(null);
        assertNull(DeviceInfoSingleton.getInstance(context()).getUdid());
    }
}
