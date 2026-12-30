package com.linute.linute.MainContent.DiscoverFragment

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.linute.linute.API.API_Methods
import com.linute.linute.Socket.TaptSocket
import org.json.JSONObject

/**
 * Tells the server which app a post was shared to. The share sheet calls this after the user picks
 * one. A service wouldn't do: by then the app is in the background, and Android refuses to start it.
 */
class ShareReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        @Suppress("DEPRECATION") // the new way needs Android 13
        val picked = intent.getParcelableExtra<ComponentName>(Intent.EXTRA_CHOSEN_COMPONENT)
        val body = JSONObject()
            .put("post", intent.getStringExtra(EXTRA_POST_ID))
            .put("type", picked?.packageName ?: "undefined")
        // Not there when Android closed the app meanwhile and started it only for this. The post
        // is shared all the same, and only this one share isn't counted.
        TaptSocket.getInstance()?.emit(API_Methods.VERSION + ":posts:social", body)
    }

    companion object {
        const val REQ_CODE = 25
        const val EXTRA_POST_ID = "pos_id"
    }
}
