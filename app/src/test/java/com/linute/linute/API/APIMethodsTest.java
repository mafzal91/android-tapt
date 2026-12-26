package com.linute.linute.API;

import static com.linute.linute.API.FakeServer.IGNORE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.os.Build;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.linute.linute.BuildConfig;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/** How every request is put together: address, headers and body. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class APIMethodsTest {

    @Rule
    public final FakeServer mServer = new FakeServer();

    // read before the fake one replaces it
    private final OkHttpClient mRealClient = API_Methods.CLIENT;

    private static final Map<String, String> HEADERS = Collections.singletonMap("X-Test", "1");

    @Test
    public void addresses() {
        assertEquals(API_Methods.SCHEME + "://tapt.test/", API_Methods.getURL());
        assertEquals(API_Methods.SCHEME + "://tapt.test/v9/devices/", API_Methods.getURL("devices"));
    }

    @Test
    public void constants() {
        assertEquals(BuildConfig.API_SCHEME, API_Methods.SCHEME);
        assertEquals(BuildConfig.API_HOST_DEV, API_Methods.HOST_DEV);
        assertEquals(BuildConfig.API_HOST_LIVE, API_Methods.HOST_LIVE);
        assertEquals(BuildConfig.API_VERSION, API_Methods.VERSION_DEV);
        assertEquals(BuildConfig.API_VERSION, API_Methods.VERSION_LIVE);
        assertEquals("application/json; charset=utf-8", String.valueOf(API_Methods.JSON));
        assertEquals("text/plain; charset=utf-8", String.valueOf(API_Methods.EMPTY));
        assertTrue(API_Methods.IS_DEV_BUILD);
        assertFalse(API_Methods.ENABLE_CRASHLYTICS);
    }

    @Test
    public void get_encodesTheParts() throws Exception {
        Map<String, Object> query = new LinkedHashMap<>();
        query.put("name", "a&b c/d");
        query.put("limit", 5);
        API_Methods.get(new String[]{"events", null, "a/b c"}, HEADERS, query, IGNORE);

        Request request = mServer.next();
        assertEquals("GET", request.method());
        assertEquals(FakeServer.ROOT + "events/a%2Fb%20c?name=a%26b%20c%2Fd&limit=5", request.url().toString());
        assertEquals(1, request.headers().size());
        assertEquals("1", request.header("X-Test"));
        assertNull(request.body());
    }

    @Test
    public void get_withoutPathOrParameters() throws Exception {
        API_Methods.get(null, HEADERS, null, IGNORE);
        assertEquals(API_Methods.SCHEME + "://tapt.test/v9", mServer.next().url().toString());
    }

    @Test
    public void get_withANullValue() {
        assertThrows(NullPointerException.class, () -> API_Methods.get(
                new String[]{"events"}, HEADERS, Collections.singletonMap("owner", null), IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void bodies() throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("text", "Olá \"you\"");
        body.put("number", 1);
        body.put("yes", true);
        body.put("nothing", null);
        body.put("map", Collections.singletonMap("a", "b"));
        body.put("list", Arrays.asList(1, "2"));
        String json = "{\"text\":\"Olá \\\"you\\\"\",\"number\":1,\"yes\":true,\"nothing\":null,"
                + "\"map\":{\"a\":\"b\"},\"list\":[1,\"2\"]}";
        HashMap<String, String> signed = API_Methods.getMainHeader("token");

        API_Methods.post("things", signed, body, IGNORE);
        mServer.assertSent("POST", "things/", json);

        API_Methods.put("things/1", signed, body, IGNORE);
        mServer.assertSent("PUT", "things/1/", json);

        API_Methods.delete("things/1", signed, body, IGNORE);
        mServer.assertSent("DELETE", "things/1/", json);
    }

    @Test
    public void withoutAMap() {
        assertThrows(NullPointerException.class, () -> API_Methods.post("things", HEADERS, null, IGNORE));
        assertThrows(NullPointerException.class, () -> API_Methods.put("things", HEADERS, null, IGNORE));
        assertThrows(NullPointerException.class, () -> API_Methods.delete("things", HEADERS, null, IGNORE));
        assertThrows(NullPointerException.class, () -> API_Methods.post("things", null, new HashMap<>(), IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void answersGoToTheCallback_onAnotherThread() throws Exception {
        BlockingQueue<Integer> codes = new LinkedBlockingQueue<>();
        BlockingQueue<Thread> threads = new LinkedBlockingQueue<>();
        Callback callback = new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                threads.add(Thread.currentThread());
                codes.add(-1);
            }

            @Override
            public void onResponse(Call call, Response response) {
                threads.add(Thread.currentThread());
                codes.add(response.code());
                response.close();
            }
        };

        API_Methods.get(null, HEADERS, null, callback);
        assertAnswered(codes, threads);
        API_Methods.post("a", HEADERS, new HashMap<>(), callback);
        assertAnswered(codes, threads);
        API_Methods.put("a", HEADERS, new HashMap<>(), callback);
        assertAnswered(codes, threads);
        API_Methods.delete("a", HEADERS, new HashMap<>(), callback);
        assertAnswered(codes, threads);
    }

    private static void assertAnswered(BlockingQueue<Integer> codes, BlockingQueue<Thread> threads) throws Exception {
        assertEquals(Integer.valueOf(200), codes.poll(10, TimeUnit.SECONDS));
        // the screens change threads themselves, and a slow answer must not hold up the caller
        assertNotSame(Thread.currentThread(), threads.remove());
    }

    @Test
    public void postWithProgress_reportsWhatWasWritten() throws Exception {
        List<Long> written = new ArrayList<>();
        Map<String, Object> body = Collections.singletonMap("text", "0123456789");

        API_Methods.postWithProgress("things", API_Methods.getMainHeader("token"), body,
                (bytes, length) -> {
                    written.add(bytes);
                    written.add(length);
                }).close();

        // the fake server reads the body here
        mServer.assertSent("POST", "things/", "{\"text\":\"0123456789\"}");
        assertEquals(Arrays.asList(21L, 21L), written);
    }

    @Test
    public void mainHeader() {
        Map<String, String> expected = new HashMap<>();
        expected.put("Content-Type", "application/json");
        expected.put("authorization", "Basic dG9rZW4=");
        expected.put("User-Agent", "Ver [v9] UserID [me] Android");
        expected.put("UUID", "device");
        assertEquals(expected, API_Methods.getMainHeader("token"));

        API_Methods.USER_ID = null;
        assertEquals("Ver [v9] UserID [null] Android", API_Methods.getMainHeader("token").get("User-Agent"));

        assertThrows(NullPointerException.class, () -> API_Methods.getMainHeader(null));
    }

    @Test
    public void mainHeader_beforeTheDeviceIsKnown() {
        FakeServer.forgetDevice();
        assertEquals("", API_Methods.getMainHeader("token").get("UUID"));
    }

    @Test
    public void mainHeader_whenAndroidHasNoDeviceId() {
        FakeServer.useDevice(null);

        HashMap<String, String> header = API_Methods.getMainHeader("token");
        assertTrue(header.containsKey("UUID"));
        assertNull(header.get("UUID"));

        // and then no request can be made
        assertThrows(NullPointerException.class,
                () -> API_Methods.post("things", header, new HashMap<>(), IGNORE));
        mServer.assertNothingMore();
    }

    @Test
    public void errorReport() throws Exception {
        Throwable crash = new IllegalStateException("oops");
        crash.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("Foo", "bar", "Foo.java", 1),
                new StackTraceElement("Foo", "baz", "Foo.java", 2)});

        API_Methods.sendErrorReport(crash, "token", IGNORE);

        JSONObject expected = new JSONObject();
        expected.put("stackTrace", "Foo.bar(Foo.java:1) \n Foo.baz(Foo.java:2) \n ");
        expected.put("name", "java.lang.IllegalStateException: oops");
        expected.put("userAgent", Build.BRAND + " " + Build.DEVICE + " " + Build.MODEL + "; Android "
                + Build.VERSION.RELEASE + ")/ Ver [v9] UserID [me]");
        expected.put("os", "android");
        mServer.assertSent("POST", "errors/", expected.toString());
    }

    @Test
    public void realClient_endsTheSessionOnA401() {
        assertTrue(mRealClient.interceptors().contains(SessionExpiry.INTERCEPTOR));
    }
}
