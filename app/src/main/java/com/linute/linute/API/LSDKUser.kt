package com.linute.linute.API

import android.content.Context
import android.content.SharedPreferences
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import okhttp3.Call
import okhttp3.Callback

/**
 * Created by QiFeng on 11/22/15.
 */
class LSDKUser(context: Context) {

    // where user information will be
    private val mSharedPreferences: SharedPreferences =
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)

    val token: String = mSharedPreferences.getString("userToken", "")!!

    // The requests with an empty map of headers also work before login, so they carry no token.

    fun isUniqueEmail(email: String, callback: Callback): Call =
        API_Methods.post("users/is-unique-email", emptyMap(), mapOf("email" to email), callback)

    fun isUniquePhone(phone: String, callback: Callback): Call =
        API_Methods.post("users/is-unique-phone", emptyMap(), mapOf("phone" to phone), callback)

    /** Creates a new account. */
    fun createUser(userInfo: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("users", emptyMap(), userInfo, callback)

    fun loginUserWithEmail(email: String, password: String, callback: Callback): Call =
        API_Methods.post(
            "users/authorization-email", emptyMap(), mapOf("email" to email, "password" to password), callback,
        )

    /** Use a negative skip to send none. */
    fun getUserActivities(userId: String?, skip: Int, limit: Int, callback: Callback): Call {
        val params = HashMap<String, Any?>()
        params["action[0]"] = "posted status"
        params["action[1]"] = "posted photo"
        params["action[2]"] = "posted video"
        if (skip >= 0) params["skip"] = skip.toString()
        params["limit"] = limit.toString()
        params["owner"] = userId

        return API_Methods.get(arrayOf("activities"), API_Methods.getMainHeader(token), params, callback)
    }

    fun getProfileInfo(userID: String?, callback: Callback): Call =
        API_Methods.get(arrayOf("users", userID), API_Methods.getMainHeader(token), null, callback)

    /** Updates the logged-in user. tempEmail isn't used. */
    fun updateUserInfo(
        newUserInfo: Map<String, Any?>,
        @Suppress("UNUSED_PARAMETER") tempEmail: String?,
        callback: Callback,
    ): Call = API_Methods.put("users/${userId()}", API_Methods.getMainHeader(token), newUserInfo, callback)

    fun changePassword(token: String, userId: String, newPass: String, callback: Callback): Call =
        API_Methods.put("users/$userId", API_Methods.getMainHeader(token), mapOf("password" to newPass), callback)

    /** Texts a code to the phone. Make sure the phone number is unique first. */
    fun getConfirmationCodeForPhone(phoneNumber: String, callback: Callback): Call =
        API_Methods.post("users/confirm-phone", emptyMap(), mapOf("phone" to phoneNumber), callback)

    //sends user a pincode to verify email
    fun getConfirmationCodeForEmail(email: String?, fName: String?, lName: String?, callback: Callback): Call {
        val param = mapOf("email" to email, "firstName" to fName, "lastName" to lName)
        return API_Methods.post("users/confirm-email", API_Methods.getMainHeader(token), param, callback)
    }

    fun checkPincode(email: String?, pin: String, callback: Callback): Call =
        confirmPincode(mapOf("email" to email, "pinCode" to pin), callback)

    // Sign-up's PIN check. With signUp set, a correct code's response also has assignedCollege:
    // the invite's college as {id, name}, or null when the invite has none.
    fun checkSignUpPincode(email: String?, pin: String, callback: Callback): Call =
        confirmPincode(mapOf("email" to email, "pinCode" to pin, "signUp" to true), callback)

    fun checkPhonePincode(phone: String, pin: String, callback: Callback): Call =
        confirmPincode(mapOf("phone" to phone, "pinCode" to pin), callback)

    private fun confirmPincode(params: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("users/confirm-pincode", API_Methods.getMainHeader(token), params, callback)

    fun updateLocation(params: Map<String, Any?>, callback: Callback): Call =
        API_Methods.post("geo", API_Methods.getMainHeader(token), params, callback)

    /** Emails a pin code for a new password. */
    fun resetPassword(email: String, callback: Callback): Call =
        API_Methods.post("users/reset-password-email", emptyMap(), mapOf("email" to email), callback)

    //sets a new password with the pin code that resetPassword(email) sent
    fun resetPassword(email: String?, pinCode: String, password: String, callback: Callback): Call {
        val params = mapOf("email" to email, "pinCode" to pinCode, "password" to password)
        return API_Methods.post("users/reset-password", emptyMap(), params, callback)
    }

    fun reportUser(reason: Int, user: String?, callback: Callback): Call {
        val params = mapOf("user" to user, "reason" to reason)
        return API_Methods.post("reports", API_Methods.getMainHeader(token), params, callback)
    }

    fun getBlockedUsers(callback: Callback): Call =
        API_Methods.post("users/blocked", API_Methods.getMainHeader(token), emptyMap(), callback)

    fun deactivateAccount(callback: Callback): Call =
        API_Methods.put(
            "users/${userId()}", API_Methods.getMainHeader(token), mapOf("isDeactivated" to "true"), callback,
        )

    fun sendFeedback(text: String, callback: Callback): Call {
        val firstName = mSharedPreferences.getString("firstName", "")
        val lastName = mSharedPreferences.getString("lastName", "")
        val params = mapOf(
            "owner" to userId(),
            "fullName" to "$firstName $lastName",
            "email" to mSharedPreferences.getString("email", ""),
            "text" to text,
        )
        return API_Methods.post("feedbacks", API_Methods.getMainHeader(token), params, callback)
    }

    // read for each request, so it's the user who is logged in by then
    private fun userId(): String? = mSharedPreferences.getString("userID", "")
}
