package com.linute.linute.Socket;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.provider.Settings;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.API.API_Methods;
import com.linute.linute.API.DeviceInfoSingleton;
import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/** What {@link TaptSocket} tells the server when it connects, and who keeps the connection open. */
@RunWith(AndroidJUnit4.class)
@Config(application = Application.class)
public class TaptSocketConnectionTest {

    private final Application mApp = ApplicationProvider.getApplicationContext();
    private final SharedPreferences mPreferences =
            mApp.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);
    private final String mVersion = API_Methods.VERSION;

    /** What the app asked of the library, in order. */
    private final List<String> mCalls = new ArrayList<>();
    private final Manager mManager = new Manager(URI.create("http://tapt.test"));
    private boolean mConnected;

    @Before
    public void setUp() {
        API_Methods.VERSION = "v9";
        mPreferences.edit().putString("userToken", "session").putString("GCM_TOKEN", "push").commit();
        TaptSocket.clear();
        useDevice("a phone&1");
    }

    @After
    public void tearDown() {
        API_Methods.VERSION = mVersion;
        TaptSocket.clear();
        ReflectionHelpers.setStaticField(DeviceInfoSingleton.class, "mDeviceInfoSingleton", null);
    }

    private void useDevice(String id) {
        ReflectionHelpers.setStaticField(DeviceInfoSingleton.class, "mDeviceInfoSingleton", null);
        Settings.Secure.putString(mApp.getContentResolver(), Settings.Secure.ANDROID_ID, id);
    }

    private IO.Options options() {
        TaptSocket.clear();
        TaptSocket.initSocketConnection(mApp);
        return TaptSocket.getInstance().getOptions();
    }

    private String geo() {
        String query = options().query;
        return query.substring(query.indexOf("&geo=") + 5);
    }

    /** A connection that never leaves this computer. */
    private TaptSocket socket() {
        TaptSocket.initSocketConnection(mApp);
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket", new Socket(mManager, "/", null) {
            @Override
            public Socket connect() {
                mCalls.add("connect");
                return this;
            }

            @Override
            public Socket disconnect() {
                mCalls.add("disconnect");
                return this;
            }

            @Override
            public boolean connected() {
                return mConnected;
            }

            @Override
            public Emitter emit(String event, Object... args) {
                mCalls.add(args.length == 1 && args[0] instanceof String[] ? event + " of 1" : event + Arrays.toString(args));
                return this;
            }

            @Override
            public Emitter emit(String event, Object[] args, Ack ack) {
                mCalls.add(event + Arrays.toString(args) + (ack == null ? "" : " with answer"));
                if (ack != null) ack.call("ok");
                return this;
            }
        });
        return TaptSocket.getInstance();
    }

    // The handshake

    @Test
    public void saysWhoAndWhatIsConnecting() {
        ReflectionHelpers.setStaticField(Build.class, "MODEL", "Pixel 8");
        IO.Options options = options();
        DeviceInfoSingleton device = DeviceInfoSingleton.getInstance(mApp);
        assertEquals("udid=a+phone%261&version=" + device.getVersionName() + "&build=" + device.getVersionCode()
                + "&os=" + Build.VERSION.SDK_INT + "&platform=android&api=v9&model=Pixel+8&geo=%5B%5D", options.query);
        assertEquals("{deviceToken=push, token=session}", new TreeMap<>(options.auth).toString());
        assertTrue(options.secure);
        assertEquals(5, options.reconnectionDelay);
        assertArrayEquals(new String[]{"websocket"}, options.transports);
    }

    @Test
    public void whatAPhoneDoesNotKnowIsLeftEmpty() {
        useDevice(null);
        ReflectionHelpers.setStaticField(Build.class, "MODEL", null);
        mPreferences.edit().remove("GCM_TOKEN").commit();
        IO.Options options = options();
        assertTrue(options.query, options.query.startsWith("udid=&version="));
        assertTrue(options.query, options.query.contains("&model=&geo="));
        assertEquals("{token=session}", options.auth.toString());
    }

    private void isAt(double latitude, double longitude) {
        Location location = new Location(LocationManager.NETWORK_PROVIDER);
        location.setLatitude(latitude);
        location.setLongitude(longitude);
        shadowOf(mApp.getSystemService(LocationManager.class))
                .setLastKnownLocation(LocationManager.NETWORK_PROVIDER, location);
    }

    @Test
    public void thePlaceIsOnlySentWithAPermission() {
        isAt(40.5, -74.25);
        assertEquals("%5B%5D", geo());
        for (String permission : new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}) {
            shadowOf(mApp).grantPermissions(permission);
            assertEquals(permission, "%5B40.5%2C-74.25%5D", geo());
            shadowOf(mApp).denyPermissions(permission);
        }
    }

    @Test
    public void thePlaceCanBeUnknown() {
        shadowOf(mApp).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        assertEquals("%5B%5D", geo());
    }

    /** JSON has no such number. Oddity: what could be read before it is still sent. */
    @Test
    public void aPlaceThatIsNoNumber() {
        shadowOf(mApp).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        isAt(Double.NaN, 1);
        assertEquals("%5B%5D", geo());
        isAt(1.5, Double.NaN);
        assertEquals("%5B1.5%5D", geo());
    }

    // One connection

    @Test
    public void thereIsOneUntilItIsCleared() {
        assertNull(TaptSocket.getInstance());
        TaptSocket.initSocketConnection(mApp);
        TaptSocket first = TaptSocket.getInstance();
        TaptSocket.initSocketConnection(mApp);
        assertSame(first, TaptSocket.getInstance());

        TaptSocket.clear();
        assertNull(TaptSocket.getInstance());
        TaptSocket.initSocketConnection(mApp);
        assertNotSame(first, TaptSocket.getInstance());
    }

    /** BaseSocketActivity catches this. */
    @Test
    public void thereIsNoneWithoutALogin() {
        mPreferences.edit().remove("userToken").commit();
        Exception e = assertThrows(NullPointerException.class, () -> TaptSocket.initSocketConnection(mApp));
        assertEquals("No user token", e.getMessage());
        assertNull(TaptSocket.getInstance());
    }

    @Test
    public void staysOpenWhileAScreenNeedsIt() {
        TaptSocket socket = socket();
        assertFalse(socket.socketConnected());
        socket.connectSocket();
        mConnected = true;
        assertTrue(socket.socketConnected());
        socket.connectSocket();
        assertEquals(List.of("connect"), mCalls);

        socket.disconnectSocket();
        assertEquals(List.of("connect"), mCalls);
        socket.disconnectSocket();
        assertEquals(List.of("connect", "disconnect"), mCalls);
    }

    @Test
    public void aScreenThatFindsItClosedOpensItAgain() {
        TaptSocket socket = socket();
        socket.connectSocket();
        socket.connectSocket();
        assertEquals(List.of("connect", "connect"), mCalls);
    }

    /** Oddity: the count can go below zero, and then one screen is not enough to keep it open. */
    @Test
    public void closingMoreOftenThanOpening() {
        TaptSocket socket = socket();
        socket.disconnectSocket();
        assertEquals(List.of("disconnect"), mCalls);
        socket.connectSocket();
        socket.connectSocket();
        mCalls.clear();
        socket.disconnectSocket();
        assertEquals(List.of("disconnect"), mCalls);
    }

    @Test
    public void closingForGoodForgetsTheScreens() {
        TaptSocket socket = socket();
        socket.connectSocket();
        socket.connectSocket();
        socket.forceDisconnect();
        socket.connectSocket();
        mCalls.clear();
        socket.disconnectSocket();
        assertEquals(List.of("disconnect"), mCalls);
    }

    @Test
    public void aNewPushTokenGoesIntoTheSameMap() {
        IO.Options options = options();
        Object auth = options.auth;
        TaptSocket.getInstance().updateDeviceToken("new");
        assertSame(options, TaptSocket.getInstance().getOptions());
        assertSame(auth, options.auth);
        assertEquals("new", options.auth.get("deviceToken"));
        TaptSocket.getInstance().updateDeviceToken(null);
        assertEquals("{token=session}", options.auth.toString());
    }

    // Messages

    @Test
    public void sends() {
        TaptSocket socket = socket();
        socket.emit("a");
        socket.emit("b", "x");
        socket.emit("c", null);
        // A list is one value, not several
        socket.emit("d", (Object) new String[]{"x", "y"});
        socket.emit("e", "x", args -> mCalls.add("answer " + args[0]));
        socket.emit("f", null, null);
        assertEquals(List.of("a[]", "b[x]", "c[null]", "d of 1", "e[x] with answer", "answer ok", "f[null]"), mCalls);
    }

    @Test
    public void listens() {
        TaptSocket socket = socket();
        Emitter heard = ReflectionHelpers.getField(socket, "mSocket");
        Emitter.Listener listener = args -> { };
        socket.on("news", listener);
        assertEquals(List.of(listener), heard.listeners("news"));
        socket.off("news", listener);
        assertFalse(heard.hasListeners("news"));

        socket.onReconnect(listener);
        assertEquals(List.of(listener), mManager.listeners("reconnect"));
        assertFalse(heard.hasListeners("reconnect"));
        socket.offReconnect(listener);
        assertFalse(mManager.hasListeners("reconnect"));
    }
}
