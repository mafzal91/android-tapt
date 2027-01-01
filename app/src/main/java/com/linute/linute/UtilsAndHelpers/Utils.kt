package com.linute.linute.UtilsAndHelpers

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.os.Build
import android.text.format.DateUtils
import android.util.Base64
import android.widget.Toast
import com.bumptech.glide.signature.ObjectKey
import com.linute.linute.AnonChat.AnonChats
import com.linute.linute.BuildConfig
import com.linute.linute.R
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * Created by QiFeng on 11/28/15.
 */
object Utils {

    @JvmField
    val VALID_EMAIL_ADDRESS_REGEX: Pattern =
        Pattern.compile("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", Pattern.CASE_INSENSITIVE)

    const val CONTENT_TYPE = "application/json"

    @JvmStatic
    fun getDateFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").apply { timeZone = TimeZone.getTimeZone("UTC") }

    @JvmStatic
    fun encode_base64(input: String): String = Base64.encodeToString(input.toByteArray(), Base64.NO_WRAP)

    @JvmStatic
    fun encodeImageBase64(bitmap: Bitmap): String = encode(bitmap, Bitmap.CompressFormat.JPEG, 60)

    @JvmStatic
    fun encodeImageBase64HighRes(bitmap: Bitmap): String = encode(bitmap, Bitmap.CompressFormat.PNG, 100)

    private fun encode(bitmap: Bitmap, format: Bitmap.CompressFormat, quality: Int): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(format, quality, stream)
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }

    @JvmStatic
    @Throws(IOException::class)
    fun encodeFileBase64(file: File): String {
        val bytes = ByteArray(file.length().toInt())
        DataInputStream(FileInputStream(file)).use { it.readFully(bytes) }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    @JvmStatic
    fun decodeImageBase64(base64: String?): Bitmap? {
        if (base64 == null) return null
        // What comes before the comma says which kind of picture it is
        val bytes = Base64.decode(base64.substringAfter(","), Base64.DEFAULT)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    @Suppress("DEPRECATION")
    @JvmStatic
    fun isNetworkAvailable(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return manager.activeNetworkInfo?.isConnected == true
    }

    @JvmStatic
    fun getTimeZone(): String = TimeZone.getDefault().id

    //toast saying bad connection
    @JvmStatic
    fun showBadConnectionToast(context: Context?) = toast(context, R.string.bad_connection_text)

    //problem occured communicating with server
    @JvmStatic
    fun showServerErrorToast(context: Context?) = toast(context, R.string.error_communicating_server)

    //shows the "error" message in a server response, or the generic one if there isn't one
    @JvmStatic
    fun showServerErrorToast(context: Context?, responseBody: String?) {
        if (context == null) return
        val message = try {
            if (responseBody == null) "" else JSONObject(responseBody).optString("error")
        } catch (e: JSONException) {
            ""
        }

        if (message.isEmpty()) showServerErrorToast(context)
        else Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    @JvmStatic
    fun showSavedToast(context: Context?) = toast(context, R.string.data_saved)

    private fun toast(context: Context?, text: Int) {
        if (context != null) Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    /** Whether the signed-in user is an admin or a moderator, as the server said at sign-in. */
    @JvmStatic
    fun isStaff(context: Context): Boolean =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).getBoolean("isStaff", false)

    //clears user information
    //NOTE: RESET OTHER THINGS WHEN THEY COME UP
    @JvmStatic
    fun resetUserInformation(preferences: SharedPreferences) {
        preferences.edit()
            .putString("profileImage", null)
            .putString("userID", null)
            .putString("firstName", null)
            .putString("lastName", null)
            .putString("status", null)
            .putString("socialFacebook", null)
            .putString("dob", null)
            .putString("email", null)
            .putString("password", null)
            .putInt("sex", 0)
            .putBoolean("isLoggedIn", false)
            .putInt("posts", 0)
            .putInt("followers", 0)
            .putInt("following", 0)
            .putString("collegeName", null)
            .putString("collegeId", null)
            .remove("isStaff")
            .putString("campus", null)
            .putString("userToken", null)
            .putString("points", "0")
            .putString("userName", null)
            .putLong("timestamp", 0)
            .apply()

        // Every way of signing out comes through here
        AnonChats.signedOut()
    }

    @JvmStatic
    fun deleteTempSharedPreference(preferences: SharedPreferences) {
        preferences.edit()
            .putString("tempCode", null)
            .putString("tempPhone", null)
            .putString("userID", null)
            .putString("password", null)
            .putString("socialFacebook", null)
            .putInt("sex", 0)
            .putString("dob", null)
            .putString("registrationType", null)
            .putString("profileImage", null)
            .putString("firstName", null)
            .putString("lastName", null)
            .putString("passwordFacebook", null)
            .putString("email", null)
            .apply()
    }

    // Base URL of the media bucket, ending in "/". The server only stores file
    // names; the folder and this base are added here. A missing name becomes "null".
    private const val MEDIA_URL = BuildConfig.MEDIA_URL + "/"

    @JvmStatic
    fun getEventImageURL(jpegName: String?): String = MEDIA_URL + "events/original/" + jpegName

    @JvmStatic
    fun getTrendsImageURL(jpegName: String?): String = MEDIA_URL + "trends/" + jpegName

    @JvmStatic
    fun getMessageImageURL(jpegName: String?): String = MEDIA_URL + "messages/original/" + jpegName

    @JvmStatic
    fun getMessageVideoURL(videoName: String?): String = MEDIA_URL + "messages/video/" + videoName

    @JvmStatic
    fun getVideoURL(videoEnd: String?): String = MEDIA_URL + "events/video/" + videoEnd

    //return url to a profile image of user
    @JvmStatic
    fun getImageUrlOfUser(userImage: String?): String = MEDIA_URL + "profiles/original/" + userImage

    @JvmStatic
    fun getAnonImageUrl(image: String?): String = MEDIA_URL + "profiles/anonymous/" + image

    @JvmStatic
    fun getFilterImageUrl(image: String?): String = MEDIA_URL + "filters/" + image

    @JvmStatic
    fun getMemeImageUrl(image: String?): String = MEDIA_URL + "memes/" + image

    @JvmStatic
    fun getCommentImageUrl(image: String?): String = MEDIA_URL + "comments/original/" + image

    @JvmStatic
    fun getArticleImageUrl(media: String): String =
        // GET /articles sends image and gif blocks as full URLs
        if (media.startsWith("http")) media else MEDIA_URL + "articles/original/" + media

    @JvmStatic
    fun getArticleVideoUrl(media: String?): String = MEDIA_URL + "articles/video/" + media

    @JvmStatic
    fun formatDateToReadableString(date: String): String =
        try {
            val day = getDateFormat().parse(date)!!
            SimpleDateFormat.getDateInstance().apply { timeZone = zoneOfBirthday(day) }.format(day)
        } catch (e: ParseException) {
            e.printStackTrace()
            ""
        }

    /**
     * The zone in which this moment is the day that was chosen. This app sends a date, which the
     * server keeps as midnight in UTC. The iPhone app sends midnight in its own zone.
     */
    fun zoneOfBirthday(day: Date): TimeZone =
        if (day.time % DateUtils.DAY_IN_MILLIS == 0L) TimeZone.getTimeZone("UTC") else TimeZone.getDefault()

    @JvmStatic
    fun getRoomDateFormat(before: Long): String {
        if (before == 0L) return ""

        val diff = Date().time - before
        val pattern = when {
            diff < DateUtils.DAY_IN_MILLIS -> "h:mm a"
            diff < DateUtils.WEEK_IN_MILLIS -> "EEE"
            diff < DateUtils.YEAR_IN_MILLIS -> "MMM d"
            else -> "YYYY"
        }
        return SimpleDateFormat(pattern).format(Date(before))
    }

    //returns a nicely formated string about when event occurred
    @JvmStatic
    fun getTimeAgoString(beforeTime: Long): String {
        if (beforeTime == 0L) return ""

        val difference = Date().time - beforeTime
        //NOTE: skipped months - number of milli in a month changes
        return when {
            difference < 0 -> "0s"
            difference > DateUtils.YEAR_IN_MILLIS -> "${(difference / DateUtils.YEAR_IN_MILLIS).toInt()}y"
            difference > DateUtils.WEEK_IN_MILLIS -> "${(difference / DateUtils.WEEK_IN_MILLIS).toInt()}w"
            difference > DateUtils.DAY_IN_MILLIS -> "${(difference / DateUtils.DAY_IN_MILLIS).toInt()}d"
            difference > DateUtils.HOUR_IN_MILLIS -> "${(difference / DateUtils.HOUR_IN_MILLIS).toInt()}h"
            difference > DateUtils.MINUTE_IN_MILLIS -> "${(difference / DateUtils.MINUTE_IN_MILLIS).toInt()}m"
            else -> "${(difference / DateUtils.SECOND_IN_MILLIS).toInt()}s"
        }
    }

    //returns millisecond of date
    @JvmStatic
    fun getTimeFromString(date: String): Long =
        try {
            getDateFormat().parse(date)!!.time
        } catch (e: ParseException) {
            e.printStackTrace()
            0
        }

    private var signature: ObjectKey? = null

    @JvmStatic
    fun getGlideSignature(context: Context): ObjectKey =
        signature ?: ObjectKey(preferences(context).getString("imageSigniture", "000")!!).also { signature = it }

    @JvmStatic
    fun getMyId(context: Context): String? = preferences(context).getString("userID", null)

    private fun preferences(context: Context) =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)

    /** Null only for null, which is what the type says: a `String` comes back as a `String`. */
    @Suppress("UNCHECKED_CAST")
    @JvmStatic
    fun <T : String?> stripUnsupportedCharacters(text: T): T {
        /*24 = Nougat, didn't have Build.VERSION_CODE for it*/
        if (Build.VERSION.SDK_INT >= 24 || text.isNullOrEmpty()) return text

        val out = text.replace(Regex("(\\uD83C\\udffB|\\uD83C\\uDFFC|\\uD83C\\uDFFD|\\uD83C\\uDFFE|\\uD83C\\uDFFF)"), "")

        /*
        "\u200E" = LTR (Left-to-right) character
        "\u202C" = PDF (Pop directional formatting) character
        A string begginng with LTR and ending with PDF will be forced
        into a left to right configuration, Fixing formatting problems with
        right-to-left languages such as hebrew and arabic
        */
        return "\u200E$out\u202C" as T
    }
}
