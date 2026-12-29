package com.linute.linute.Socket

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.util.Log
import androidx.annotation.VisibleForTesting
import androidx.core.content.ContextCompat
import com.linute.linute.API.API_Methods
import com.linute.linute.API.DeviceInfoSingleton
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import io.socket.client.Ack
import io.socket.client.IO
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.emitter.Emitter
import io.socket.engineio.client.transports.WebSocket
import org.json.JSONArray
import org.json.JSONException
import java.net.URISyntaxException
import java.net.URLEncoder

/** The one connection for live messages, shared by all screens. */
class TaptSocket private constructor(context: Context) {

    private val mSocket: Socket

    @get:VisibleForTesting
    val options = IO.Options()

    // counts how many Activities are using this connection
    // in Activity onStart, increment this
    // in Activity onStop, decrement this
    // if 0 connections are left, we disconnect from socket
    private var mConnections = 0

    init {
        val device = DeviceInfoSingleton.getInstance(context)
        val token = context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
            .getString("userToken", null)
            // BaseSocketActivity catches this one
            ?: throw NullPointerException("No user token")

        // Credentials go in the Socket.IO auth payload, not the URL, which can end
        // up in proxy logs. The client sends this map on every (re)connect.
        val auth = hashMapOf("token" to token)
        putDeviceToken(auth, device.deviceToken)
        options.auth = auth

        options.query = "udid=" + encode(device.udid) +
            "&version=" + encode(device.versionName) +
            "&build=" + encode(device.versionCode) +
            "&os=" + encode(device.os) +
            "&platform=" + encode(device.type) +
            "&api=" + encode(API_Methods.VERSION) +
            "&model=" + encode(device.model) +
            "&geo=" + encode(coordinates(context).toString())

        options.reconnectionDelay = 5
        options.secure = true
        options.transports = arrayOf(WebSocket.NAME)

        mSocket = try {
            IO.socket(API_Methods.getURL(), options)
        } catch (e: URISyntaxException) {
            throw RuntimeException(e)
        }
    }

    /** Latitude and longitude, or empty when they aren't known. */
    private fun coordinates(context: Context): JSONArray {
        val coordinates = JSONArray()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            return coordinates
        }

        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val location = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) ?: return coordinates
        try {
            coordinates.put(location.latitude)
            coordinates.put(location.longitude)
        } catch (e: JSONException) {
            e.printStackTrace()
        }
        return coordinates
    }

    fun connectSocket() {
        if (!mSocket.connected()) {
            Log.d(TAG, "connectSocket: ")
            mSocket.connect()
        }
        mConnections++
    }

    fun disconnectSocket() {
        mConnections--
        // disconnect when no more activities need it
        if (mConnections < 1) {
            Log.d(TAG, "disconnectSocket: ")
            mSocket.disconnect()
        }
    }

    fun forceDisconnect() {
        mConnections = 0
        mSocket.disconnect()
        Log.d(TAG, "forceDisconnect: ")
    }

    // For the next handshake. PushDevices registers the new token with the
    // server, so there's no need to reconnect for it.
    fun updateDeviceToken(deviceToken: String?) {
        // The socket keeps this map and sends it again on every (re)connect, so
        // change it in place rather than replacing it.
        putDeviceToken(options.auth, deviceToken)
    }

    fun on(event: String, listener: Emitter.Listener) {
        mSocket.on(event, listener)
    }

    fun off(event: String, listener: Emitter.Listener) {
        mSocket.off(event, listener)
    }

    // In socket.io-client 2.x reconnect events come from the Manager, not the Socket.
    fun onReconnect(listener: Emitter.Listener) {
        mSocket.io().on(Manager.EVENT_RECONNECT, listener)
    }

    fun offReconnect(listener: Emitter.Listener) {
        mSocket.io().off(Manager.EVENT_RECONNECT, listener)
    }

    fun emit(event: String, arg: Any?) {
        mSocket.emit(event, arg)
    }

    /** The server's answer goes to [ack], on the socket's own thread. */
    fun emit(event: String, arg: Any?, ack: Ack?) {
        mSocket.emit(event, arrayOf(arg), ack)
    }

    fun emit(event: String) {
        mSocket.emit(event)
    }

    fun socketConnected(): Boolean = mSocket.connected()

    companion object {

        private const val TAG = "TaptSocket"

        private var mTaptSocket: TaptSocket? = null

        /** Null until a screen has made it, and again after a log out. */
        @JvmStatic
        fun getInstance(): TaptSocket? = mTaptSocket

        @JvmStatic
        fun initSocketConnection(context: Context) {
            if (mTaptSocket == null) mTaptSocket = TaptSocket(context)
        }

        // NOTE: CLEAR SOCKET IF PERSON IS LOGGED OUT
        @JvmStatic
        fun clear() {
            mTaptSocket = null
        }

        /**
         * Sets the push token the handshake sends, or leaves it out when there isn't one yet
         * (after a log out has deleted it, or in a build without Firebase). The server saves
         * whatever token the handshake carries, including an empty one, over the token PUT
         * /devices registered, but it keeps the stored token when none is sent.
         */
        @JvmStatic
        @VisibleForTesting
        fun putDeviceToken(auth: MutableMap<String, String>, deviceToken: String?) {
            if (deviceToken.isNullOrEmpty()) auth.remove("deviceToken") else auth["deviceToken"] = deviceToken
        }

        // Query values such as the device model ("Pixel 8") and geo ("[40.7,-74.0]")
        // contain characters that are not valid in a URI.
        private fun encode(value: String?): String = if (value == null) "" else URLEncoder.encode(value, "UTF-8")
    }
}
