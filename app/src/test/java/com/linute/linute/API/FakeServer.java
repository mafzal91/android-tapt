package com.linute.linute.API;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.util.Base64;

import androidx.test.core.app.ApplicationProvider;

import com.linute.linute.UtilsAndHelpers.LinuteConstants;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.rules.ExternalResource;
import org.robolectric.util.ReflectionHelpers;

import java.io.IOException;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Protocol;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okio.Buffer;
import okio.BufferedSource;
import okio.ForwardingSource;
import okio.Okio;

/** Takes the app's requests instead of the real server, so a test can read what was sent. */
public class FakeServer extends ExternalResource {

    static final String ROOT = API_Methods.SCHEME + "://tapt.test/v9/";

    /** For requests whose answer doesn't matter to the test. */
    static final Callback IGNORE = new Callback() {
        @Override
        public void onFailure(Call call, IOException e) {
        }

        @Override
        public void onResponse(Call call, Response response) {
            response.close();
        }
    };

    /** Instead of a status: the answer begins, and then the connection is lost. */
    public static final int BREAKS_OFF = -1;

    private final BlockingQueue<Request> mRequests = new LinkedBlockingQueue<>();
    private final BlockingQueue<Object[]> mAnswers = new LinkedBlockingQueue<>();
    /** The newest is first. */
    private final Deque<Map.Entry<String, Object[]>> mAnswersTo = new ConcurrentLinkedDeque<>();
    private volatile boolean mLastAnswerClosed;
    private OkHttpClient mRealClient;
    private String mRealHost;
    private String mRealVersion;
    private String mRealUserId;

    @Override
    protected void before() {
        mRealClient = API_Methods.CLIENT;
        mRealHost = API_Methods.HOST;
        mRealVersion = API_Methods.VERSION;
        mRealUserId = API_Methods.USER_ID;

        API_Methods.HOST = "tapt.test";
        API_Methods.VERSION = "v9";
        API_Methods.USER_ID = "me";
        API_Methods.CLIENT = new OkHttpClient.Builder().addInterceptor(chain -> {
            mRequests.add(chain.request());
            Object[] answer = mAnswersTo.isEmpty() ? null : answerFor(words(chain.request()));
            if (answer == null) answer = mAnswers.poll();
            if (answer == null) answer = new Object[]{200, "{}"};
            if (answer.length > 2) await((CountDownLatch) answer[2]);
            if ((int) answer[0] == 0) throw new IOException("no connection");
            if ((int) answer[0] == BREAKS_OFF) {
                return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                        .code(200).message("").body(brokenOff()).build();
            }
            mLastAnswerClosed = false;
            Buffer body = new Buffer().writeUtf8((String) answer[1]);
            BufferedSource source = Okio.buffer(new ForwardingSource(body) {
                @Override
                public void close() {
                    mLastAnswerClosed = true;
                }
            });
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code((int) answer[0]).message("")
                    .body(ResponseBody.create(source, MediaType.get("application/json"), body.size())).build();
        }).build();

        preferences().edit().clear().putString("userToken", "token").putString("userID", "me").commit();
        useDevice("device");
    }

    @Override
    protected void after() {
        API_Methods.CLIENT.dispatcher().executorService().shutdown();
        API_Methods.CLIENT = mRealClient;
        API_Methods.HOST = mRealHost;
        API_Methods.VERSION = mRealVersion;
        API_Methods.USER_ID = mRealUserId;
        forgetDevice();
    }

    /** Its first bytes arrive, then reading it fails. */
    public static ResponseBody brokenOff() {
        Buffer start = new Buffer().writeUtf8("{");
        return ResponseBody.create(Okio.buffer(new ForwardingSource(start) {
            @Override
            public long read(Buffer sink, long byteCount) throws IOException {
                long count = super.read(sink, byteCount);
                if (count == -1) throw new IOException("the connection was lost");
                return count;
            }
        }), MediaType.get("application/json"), 100);
    }

    static Context context() {
        return ApplicationProvider.getApplicationContext();
    }

    public static SharedPreferences preferences() {
        return context().getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);
    }

    static void useDevice(String id) {
        forgetDevice();
        Settings.Secure.putString(context().getContentResolver(), Settings.Secure.ANDROID_ID, id);
        DeviceInfoSingleton.getInstance(context());
    }

    /** As in a process that hasn't opened LaunchActivity yet. */
    static void forgetDevice() {
        ReflectionHelpers.setStaticField(DeviceInfoSingleton.class, "mDeviceInfoSingleton", null);
    }

    /** The answer to the next request that has none yet. Without one it is 200 and "{}". 0 is no connection. */
    public void answer(int status, String body) {
        mAnswers.add(new Object[]{status, body});
    }

    /** The same, but it only arrives after the countdown. */
    public CountDownLatch lateAnswer(int status, String body) {
        CountDownLatch arrives = new CountDownLatch(1);
        mAnswers.add(new Object[]{status, body, arrives});
        return arrives;
    }

    /**
     * The answer to every request that has this in {@link #words}, until a newer one fits too. For
     * screens that ask for more than one thing at once.
     */
    public void answerTo(String part, int status, String body) {
        mAnswersTo.addFirst(new AbstractMap.SimpleEntry<>(part, new Object[]{status, body}));
    }

    public CountDownLatch lateAnswerTo(String part, int status, String body) {
        CountDownLatch arrives = new CountDownLatch(1);
        mAnswersTo.addFirst(new AbstractMap.SimpleEntry<>(part, new Object[]{status, body, arrives}));
        return arrives;
    }

    private Object[] answerFor(String request) {
        for (Map.Entry<String, Object[]> answer : mAnswersTo) {
            if (request.contains(answer.getKey())) return answer.getValue();
        }
        return null;
    }

    /** What was sent to this path since the last time, in the order it was sent. */
    public List<String> sentTo(String path) {
        List<String> sent = new ArrayList<>();
        for (Iterator<Request> requests = mRequests.iterator(); requests.hasNext(); ) {
            String words = words(requests.next());
            if (!words.startsWith(path + " ")) continue;
            sent.add(words.substring(path.length() + 1));
            requests.remove();
        }
        return sent;
    }

    /** As "friends/search {filters={fullName=Jo}, skip=0}" or "activities {limit=25, skip=0}", with sorted names. */
    private static String words(Request request) {
        Map<String, Object> values = new TreeMap<>();
        for (String name : request.url().queryParameterNames()) values.put(name, request.url().queryParameter(name));
        String path = request.url().encodedPath().replaceAll("^/v9/|/$", "");
        try {
            String body = request.body() == null ? "" : body(request);
            return path + " " + (body.startsWith("{") ? sorted(body) : values);
        } catch (IOException | JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void await(CountDownLatch arrives) throws IOException {
        try {
            if (!arrives.await(10, TimeUnit.SECONDS)) throw new IOException("the answer never came");
        } catch (InterruptedException e) {
            throw new IOException(e);
        }
    }

    /** Whether the app has dealt with every answer, apart from what it left for the main thread. */
    public boolean isDone() {
        return API_Methods.CLIENT.dispatcher().runningCallsCount() == 0;
    }

    /** An answer that is left open keeps its connection. */
    public boolean isLastAnswerClosed() {
        return mLastAnswerClosed;
    }

    Request next() throws InterruptedException {
        Request request = mRequests.poll(10, TimeUnit.SECONDS);
        assertNotNull("no request was sent", request);
        return request;
    }

    /** The next request is a signed GET. Query is "name=value", in any order. */
    void assertGet(String path, String... query) throws Exception {
        Request request = next();
        assertEquals("GET", request.method());
        assertEquals(ROOT + path, request.url().newBuilder().query(null).build().toString());

        List<String> sent = new ArrayList<>();
        for (int i = 0; i < request.url().querySize(); i++) {
            sent.add(request.url().queryParameterName(i) + "=" + request.url().queryParameterValue(i));
        }
        Collections.sort(sent);
        Arrays.sort(query);
        assertEquals(Arrays.asList(query), sent);
        assertSigned(request, "token");
    }

    /** The next request is signed and has this JSON body, with its keys in any order. */
    public void assertSent(String method, String path, String json) throws Exception {
        assertSentAs("token", method, path, json);
    }

    void assertSentAs(String token, String method, String path, String json) throws Exception {
        assertSigned(assertBody(method, path, json), token);
    }

    /** The same, for the requests that go out before anyone is logged in. */
    void assertSentUnsigned(String method, String path, String json) throws Exception {
        Request request = assertBody(method, path, json);
        assertEquals("no headers", 0, request.headers().size());
    }

    private Request assertBody(String method, String path, String json) throws Exception {
        Request request = next();
        assertEquals(method, request.method());
        assertEquals(ROOT + path, request.url().toString());
        assertEquals("application/json; charset=utf-8", String.valueOf(request.body().contentType()));
        assertEquals(sorted(json), sorted(body(request)));
        return request;
    }

    private static void assertSigned(Request request, String token) {
        assertEquals("application/json", request.header("Content-Type"));
        // trim: OkHttp drops the space at the end when the token is empty
        assertEquals(("Basic " + Base64.encodeToString(token.getBytes(), Base64.NO_WRAP)).trim(),
                request.header("authorization"));
        assertEquals("Ver [v9] UserID [me] Android", request.header("User-Agent"));
        assertEquals("device", request.header("UUID"));
        assertEquals(4, request.headers().size());
    }

    public void assertNothingMore() {
        assertNull(mRequests.poll());
    }

    static String body(Request request) throws IOException {
        Buffer buffer = new Buffer();
        request.body().writeTo(buffer);
        return buffer.readUtf8();
    }

    /** JSON as maps and lists, to compare without caring about the order of the keys. */
    static Object sorted(String json) throws JSONException {
        return sorted(new JSONTokener(json).nextValue());
    }

    private static Object sorted(Object value) throws JSONException {
        if (value instanceof JSONObject) {
            TreeMap<String, Object> map = new TreeMap<>();
            for (Iterator<String> keys = ((JSONObject) value).keys(); keys.hasNext(); ) {
                String key = keys.next();
                map.put(key, sorted(((JSONObject) value).get(key)));
            }
            return map;
        }
        if (value instanceof JSONArray) {
            List<Object> list = new ArrayList<>();
            for (int i = 0; i < ((JSONArray) value).length(); i++) {
                list.add(sorted(((JSONArray) value).get(i)));
            }
            return list;
        }
        return value;
    }
}
