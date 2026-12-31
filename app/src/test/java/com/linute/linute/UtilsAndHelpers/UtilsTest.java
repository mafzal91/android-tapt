package com.linute.linute.UtilsAndHelpers;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.text.format.DateUtils;
import android.util.Base64;
import android.widget.Toast;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.bumptech.glide.signature.ObjectKey;
import com.linute.linute.BuildConfig;
import com.linute.linute.R;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowNetworkInfo;
import org.robolectric.shadows.ShadowToast;
import org.robolectric.util.ReflectionHelpers;

import java.io.ByteArrayOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** What {@link Utils} does today, odd cases too. */
@RunWith(AndroidJUnit4.class)
@Config(application = android.app.Application.class)
public class UtilsTest {

    private final Context mContext = ApplicationProvider.getApplicationContext();
    private final TimeZone mZone = TimeZone.getDefault();
    private final Locale mLocale = Locale.getDefault();

    @Before
    public void setUp() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"));
        Locale.setDefault(Locale.US);
        ShadowToast.reset();
    }

    @After
    public void tearDown() {
        TimeZone.setDefault(mZone);
        Locale.setDefault(mLocale);
    }

    // Dates

    @Test
    public void serverDatesAreInUtc() throws Exception {
        assertEquals(1500, Utils.getTimeFromString("1970-01-01T00:00:01.500Z"));
        assertEquals("1970-01-01T00:00:01.500Z", Utils.getDateFormat().format(new Date(1500)));
        assertNotSame("a SimpleDateFormat can't be shared", Utils.getDateFormat(), Utils.getDateFormat());
    }

    @Test
    public void aDateThatCannotBeRead() {
        for (String date : new String[]{"", "null", "1970-01-01", "1970-01-01T00:00:01Z"}) {
            assertEquals(date, 0, Utils.getTimeFromString(date));
            assertEquals(date, "", Utils.formatDateToReadableString(date));
        }
        assertThrows(NullPointerException.class, () -> Utils.getTimeFromString(null));
        assertThrows(NullPointerException.class, () -> Utils.formatDateToReadableString(null));
    }

    @Test
    public void readableDateIsInTheZoneAndLanguageOfThePhone() {
        assertEquals("Nov 29, 2016", Utils.formatDateToReadableString("2016-11-28T23:30:00.000Z"));
        Locale.setDefault(Locale.GERMANY);
        assertEquals("29.11.2016", Utils.formatDateToReadableString("2016-11-28T23:30:00.000Z"));
    }

    @Test
    public void timeAgo() {
        assertEquals("", Utils.getTimeAgoString(0));
        assertEquals("0s", ago(-DateUtils.DAY_IN_MILLIS));
        assertEquals("0s", ago(0));
        assertEquals("30s", ago(30 * DateUtils.SECOND_IN_MILLIS));
        assertEquals("1m", ago(DateUtils.MINUTE_IN_MILLIS));
        assertEquals("59m", ago(59 * DateUtils.MINUTE_IN_MILLIS));
        assertEquals("1h", ago(DateUtils.HOUR_IN_MILLIS));
        assertEquals("23h", ago(23 * DateUtils.HOUR_IN_MILLIS));
        assertEquals("1d", ago(DateUtils.DAY_IN_MILLIS));
        assertEquals("6d", ago(6 * DateUtils.DAY_IN_MILLIS));
        assertEquals("1w", ago(DateUtils.WEEK_IN_MILLIS));
        assertEquals("51w", ago(51 * DateUtils.WEEK_IN_MILLIS));
        assertEquals("1y", ago(DateUtils.YEAR_IN_MILLIS));
        assertEquals("3y", ago(3 * DateUtils.YEAR_IN_MILLIS));
    }

    /** A little more than that long ago, so that the time the test takes changes nothing. */
    private static String ago(long time) {
        return Utils.getTimeAgoString(System.currentTimeMillis() - time - 100);
    }

    @Test
    public void timeOfAChat() {
        assertEquals("", Utils.getRoomDateFormat(0));
        assertChatTime("h:mm a", -DateUtils.HOUR_IN_MILLIS);
        assertChatTime("h:mm a", 23 * DateUtils.HOUR_IN_MILLIS);
        assertChatTime("EEE", 25 * DateUtils.HOUR_IN_MILLIS);
        assertChatTime("EEE", 6 * DateUtils.DAY_IN_MILLIS);
        assertChatTime("MMM d", 8 * DateUtils.DAY_IN_MILLIS);
        assertChatTime("MMM d", 300 * DateUtils.DAY_IN_MILLIS);
        assertEquals("2016", Utils.getRoomDateFormat(Utils.getTimeFromString("2016-06-15T12:00:00.000Z")));
    }

    private static void assertChatTime(String pattern, long ago) {
        long time = System.currentTimeMillis() - ago;
        assertEquals(new SimpleDateFormat(pattern).format(new Date(time)), Utils.getRoomDateFormat(time));
    }

    /** It is the year that the week belongs to. */
    @Test
    public void yearOfAChatIsWrongInTheLastDaysOfDecember() {
        assertEquals("2020", Utils.getRoomDateFormat(Utils.getTimeFromString("2019-12-30T12:00:00.000Z")));
    }

    @Test
    public void timeZoneIsThePhones() {
        assertEquals("Asia/Tokyo", Utils.getTimeZone());
    }

    // Addresses

    @Test
    public void addressesOfMedia() {
        String host = BuildConfig.MEDIA_URL;
        assertEquals(host + "/events/original/a.jpg", Utils.getEventImageURL("a.jpg"));
        assertEquals(host + "/trends/a.jpg", Utils.getTrendsImageURL("a.jpg"));
        assertEquals(host + "/messages/original/a.jpg", Utils.getMessageImageURL("a.jpg"));
        assertEquals(host + "/messages/video/a.mp4", Utils.getMessageVideoURL("a.mp4"));
        assertEquals(host + "/events/video/a.mp4", Utils.getVideoURL("a.mp4"));
        assertEquals(host + "/profiles/original/a.jpg", Utils.getImageUrlOfUser("a.jpg"));
        assertEquals(host + "/profiles/anonymous/a.jpg", Utils.getAnonImageUrl("a.jpg"));
        assertEquals(host + "/filters/a.jpg", Utils.getFilterImageUrl("a.jpg"));
        assertEquals(host + "/memes/a.jpg", Utils.getMemeImageUrl("a.jpg"));
        assertEquals(host + "/comments/original/a.jpg", Utils.getCommentImageUrl("a.jpg"));
        assertEquals(host + "/articles/original/a.jpg", Utils.getArticleImageUrl("a.jpg"));
        assertEquals(host + "/articles/video/a.mp4", Utils.getArticleVideoUrl("a.mp4"));
    }

    /** Screens ask for the picture of someone without one. */
    @Test
    public void addressWithoutAName() {
        String host = BuildConfig.MEDIA_URL;
        assertEquals(host + "/events/original/null", Utils.getEventImageURL(null));
        assertEquals(host + "/trends/null", Utils.getTrendsImageURL(null));
        assertEquals(host + "/messages/original/null", Utils.getMessageImageURL(null));
        assertEquals(host + "/messages/video/null", Utils.getMessageVideoURL(null));
        assertEquals(host + "/events/video/null", Utils.getVideoURL(null));
        assertEquals(host + "/profiles/original/null", Utils.getImageUrlOfUser(null));
        assertEquals(host + "/profiles/anonymous/null", Utils.getAnonImageUrl(null));
        assertEquals(host + "/filters/null", Utils.getFilterImageUrl(null));
        assertEquals(host + "/memes/null", Utils.getMemeImageUrl(null));
        assertEquals(host + "/comments/original/null", Utils.getCommentImageUrl(null));
        assertEquals(host + "/articles/video/null", Utils.getArticleVideoUrl(null));
        assertThrows(NullPointerException.class, () -> Utils.getArticleImageUrl(null));
    }

    // Base64

    @Test
    public void textInBase64() {
        assertEquals("", Utils.encode_base64(""));
        assertEquals("w6nwn5iA", Utils.encode_base64("é😀"));
        assertFalse("on one line", Utils.encode_base64("a".repeat(500)).contains("\n"));
        assertThrows(NullPointerException.class, () -> Utils.encode_base64(null));
    }

    @Test
    public void picturesInBase64() {
        Bitmap picture = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888);
        picture.eraseColor(Color.RED);
        picture.setPixel(3, 4, Color.BLUE);
        assertEquals(compressed(picture, Bitmap.CompressFormat.JPEG, 60), Utils.encodeImageBase64(picture));
        assertEquals(compressed(picture, Bitmap.CompressFormat.PNG, 100), Utils.encodeImageBase64HighRes(picture));
        assertThrows(NullPointerException.class, () -> Utils.encodeImageBase64(null));
        assertThrows(NullPointerException.class, () -> Utils.encodeImageBase64HighRes(null));
    }

    private static String compressed(Bitmap picture, Bitmap.CompressFormat format, int quality) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        picture.compress(format, quality, out);
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
    }

    @Test
    public void pictureFromBase64() {
        Bitmap picture = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888);
        String text = compressed(picture, Bitmap.CompressFormat.PNG, 100);
        for (String base64 : new String[]{text, "data:image/png;base64," + text}) {
            Bitmap decoded = Utils.decodeImageBase64(base64);
            assertEquals(40, decoded.getWidth());
            assertEquals(30, decoded.getHeight());
        }
        assertNull(Utils.decodeImageBase64(null));
        assertThrows(IllegalArgumentException.class, () -> Utils.decodeImageBase64("a"));
    }

    // Messages

    @Test
    public void toasts() {
        Utils.showBadConnectionToast(mContext);
        assertToast(mContext.getString(R.string.bad_connection_text), Toast.LENGTH_SHORT);
        Utils.showServerErrorToast(mContext);
        assertToast(mContext.getString(R.string.error_communicating_server), Toast.LENGTH_SHORT);
        Utils.showSavedToast(mContext);
        assertToast(mContext.getString(R.string.data_saved), Toast.LENGTH_SHORT);
    }

    @Test
    public void toastWithTheServersReason() {
        Utils.showServerErrorToast(mContext, "{\"error\":\"No such post\"}");
        assertToast("No such post", Toast.LENGTH_LONG);
        Utils.showServerErrorToast(mContext, "{\"error\":7}");
        assertToast("7", Toast.LENGTH_LONG);
        // Android's JSON makes a text of it
        Utils.showServerErrorToast(mContext, "{\"error\":null}");
        assertToast("null", Toast.LENGTH_LONG);
    }

    @Test
    public void toastWithoutAReason() {
        for (String body : new String[]{null, "", "null", "<html>", "[]", "{}", "{\"error\":\"\"}"}) {
            Utils.showServerErrorToast(mContext, body);
            assertToast(mContext.getString(R.string.error_communicating_server), Toast.LENGTH_SHORT);
        }
    }

    private static void assertToast(String text, int duration) {
        assertEquals(text, ShadowToast.getTextOfLatestToast());
        assertEquals(duration, ShadowToast.getLatestToast().getDuration());
        ShadowToast.reset();
    }

    /** An answer can come after the screen is gone. */
    @Test
    public void noToastWithoutAContext() {
        Utils.showBadConnectionToast(null);
        Utils.showServerErrorToast(null);
        Utils.showServerErrorToast(null, "{\"error\":\"No such post\"}");
        Utils.showSavedToast(null);
        assertNull(ShadowToast.getLatestToast());
    }

    // The phone and the account

    @Test
    public void network() {
        ConnectivityManager manager = (ConnectivityManager) mContext.getSystemService(Context.CONNECTIVITY_SERVICE);
        shadowOf(manager).setActiveNetworkInfo(null);
        assertFalse(Utils.isNetworkAvailable(mContext));
        shadowOf(manager).setActiveNetworkInfo(network(NetworkInfo.State.CONNECTING));
        assertFalse(Utils.isNetworkAvailable(mContext));
        shadowOf(manager).setActiveNetworkInfo(network(NetworkInfo.State.CONNECTED));
        assertTrue(Utils.isNetworkAvailable(mContext));
        assertThrows(NullPointerException.class, () -> Utils.isNetworkAvailable(null));
    }

    private static NetworkInfo network(NetworkInfo.State state) {
        return ShadowNetworkInfo.newInstance(null, ConnectivityManager.TYPE_WIFI, 0, true, state);
    }

    @Test
    public void myId() {
        assertNull(Utils.getMyId(mContext));
        preferences().edit().putString("userID", "u1").commit();
        assertEquals("u1", Utils.getMyId(mContext));
        assertThrows(NullPointerException.class, () -> Utils.getMyId(null));
    }

    @Test
    public void signatureOfPicturesIsReadOnlyOnce() {
        ObjectKey signature = Utils.getGlideSignature(mContext);
        assertEquals(new ObjectKey("000"), signature);
        preferences().edit().putString("imageSigniture", "001").commit();
        assertSame(signature, Utils.getGlideSignature(mContext));
    }

    @Test
    public void signingOutForgetsTheAccountAndKeepsTheRest() {
        SharedPreferences.Editor editor = preferences().edit();
        for (String key : new String[]{"profileImage", "userID", "firstName", "lastName", "status", "socialFacebook",
                "dob", "email", "password", "collegeName", "collegeId", "campus", "userToken", "points", "userName",
                "somethingElse"}) {
            editor.putString(key, "x");
        }
        for (String key : new String[]{"sex", "posts", "followers", "following"}) editor.putInt(key, 5);
        editor.putBoolean("isLoggedIn", true).putBoolean("isStaff", true).putLong("timestamp", 5).commit();

        Utils.resetUserInformation(preferences());

        Map<String, Object> left = new HashMap<>();
        left.put("somethingElse", "x");
        left.put("points", "0");
        for (String key : new String[]{"sex", "posts", "followers", "following"}) left.put(key, 0);
        left.put("isLoggedIn", false);
        left.put("timestamp", 0L);
        assertEquals(left, preferences().getAll());
    }

    @Test
    public void signUpIsForgottenAfterwards() {
        SharedPreferences.Editor editor = preferences().edit();
        for (String key : new String[]{"tempCode", "tempPhone", "userID", "password", "socialFacebook", "dob",
                "registrationType", "profileImage", "firstName", "lastName", "passwordFacebook", "email",
                "somethingElse"}) {
            editor.putString(key, "x");
        }
        editor.putInt("sex", 5).commit();

        Utils.deleteTempSharedPreference(preferences());

        Map<String, Object> left = new HashMap<>();
        left.put("somethingElse", "x");
        left.put("sex", 0);
        assertEquals(left, preferences().getAll());
    }

    private SharedPreferences preferences() {
        return mContext.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE);
    }

    // Text

    @Test
    public void emailAddresses() {
        for (String good : new String[]{"a@b.co", "A.b_c%d+e-f@Sub-1.example.COM"}) {
            assertTrue(good, Utils.VALID_EMAIL_ADDRESS_REGEX.matcher(good).matches());
        }
        for (String bad : new String[]{"", "a", "a@b", "a@b.c", "@b.co", "a b@c.de", "a@b.co ", "é@b.co", "a@b.c1"}) {
            assertFalse(bad, Utils.VALID_EMAIL_ADDRESS_REGEX.matcher(bad).matches());
        }
    }

    @Test
    public void contentType() {
        assertEquals("application/json", Utils.CONTENT_TYPE);
    }

    @Test
    public void textStaysAsItIs() {
        String text = "👍🏽 ok";
        assertSame(text, Utils.stripUnsupportedCharacters(text));
        assertEquals("", Utils.stripUnsupportedCharacters(""));
        assertNull(Utils.stripUnsupportedCharacters(null));
    }

    /** The app doesn't install on a phone that old any more. */
    @Test
    public void skinColorsAreRemovedBeforeAndroid7() {
        int sdk = Build.VERSION.SDK_INT;
        ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", 23);
        try {
            assertEquals("\u200E👍👍👍👍👍 ok\u202C", Utils.stripUnsupportedCharacters("👍🏻👍🏼👍🏽👍🏾👍🏿 ok"));
            assertEquals("", Utils.stripUnsupportedCharacters(""));
            assertNull(Utils.stripUnsupportedCharacters(null));
        } finally {
            ReflectionHelpers.setStaticField(Build.VERSION.class, "SDK_INT", sdk);
        }
    }
}
