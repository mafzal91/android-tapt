package com.linute.linute.MainContent.DiscoverFragment

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.LabeledIntent
import android.media.MediaScannerConnection
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.linute.linute.BuildConfig
import com.linute.linute.MainContent.SendTo.SendToActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseFeedClasses.BaseFeedAdapter.ShareProgressListener
import com.linute.linute.UtilsAndHelpers.StoragePermissions
import java.io.File

/** Shares a post with other apps, or with a chat in Tapt. */
object ShareUtil {

    private const val TAG = "ShareUtil"

    /** The picture or video of each post shared so far, by the post's id. */
    private val cachedUris = HashMap<String?, Uri?>()

    /**
     * Makes the picture or video and opens the share sheet. Needs [StoragePermissions.canWrite].
     * @param listener hears the progress, 100 when it's done and -1 when it failed. It can only be
     * missing the first time an item is shared.
     */
    @JvmStatic
    fun share(bfi: BaseFeedItem, context: Context?, listener: ShareProgressListener?) {
        if (cachedUris.containsKey(bfi.id)) {
            listener!!.updateShareProgress(100)
            launchChooser(cachedUris[bfi.id], bfi, context)
            return
        }

        if (!StoragePermissions.canWrite(context)) {
            Log.e(TAG, "share() called without WRITE_EXTERNAL_STORAGE permission, aborting")
            return
        }

        bfi.getShareUri(context, object : BaseFeedItem.OnUriReadyListener {
            override fun onUriReady(uri: Uri?) {
                onUriProgress(100)

                if (isVideo(bfi)) {
                    // videos need to be scanned
                    MediaScannerConnection.scanFile(
                        context, arrayOf(uri!!.toString()), arrayOf("video/mp4"),
                    ) { _, scanned -> open(scanned) }
                } else {
                    open(uri)
                }
            }

            private fun open(uri: Uri?) {
                cachedUris[bfi.id] = uri
                launchChooser(uri, bfi, context)
            }

            override fun onUriProgress(progress: Int) {
                listener?.updateShareProgress(minOf(progress, 100))
            }

            override fun onUriFail(e: Exception?) {
                Log.e(TAG, "getShareUri fail:", e)
                onUriProgress(-1)
            }
        })
    }

    private fun isVideo(bfi: BaseFeedItem) = bfi is Post && bfi.type == Post.POST_TYPE_VIDEO

    private fun launchChooser(uri: Uri?, bfi: BaseFeedItem, context: Context?) {
        // file:// URIs crash when they leave the app (FileUriExposedException),
        // so hand out the saved image through our FileProvider instead.
        val shared = if (uri!!.scheme == "file") {
            FileProvider.getUriForFile(context!!, "${BuildConfig.APPLICATION_ID}.fileprovider", File(uri.path!!))
        } else {
            uri
        }
        val sendIntent = Intent(Intent.ACTION_SEND)
            .setType(if (isVideo(bfi)) "video/mp4" else "image/jpg")
            .putExtra(Intent.EXTRA_STREAM, shared)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

        val callbackIntent = Intent(context, ShareReceiver::class.java)
            .putExtra(ShareReceiver.EXTRA_POST_ID, bfi.id)
        // Mutable: the chooser fills in EXTRA_CHOSEN_COMPONENT. Update current: otherwise every
        // later share reports the first post's id.
        val callback = PendingIntent.getBroadcast(
            context, ShareReceiver.REQ_CODE, callbackIntent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        // adds "Share over Messenger" option to choose
        val messenger = Intent(context, SendToActivity::class.java)
            .putExtra(SendToActivity.EXTRA_POST_ID, bfi.id)
        val chooser = Intent.createChooser(sendIntent, "Share", callback.intentSender).putExtra(
            Intent.EXTRA_INITIAL_INTENTS,
            arrayOf<Intent>(LabeledIntent(messenger, BuildConfig.APPLICATION_ID, "Messenger", R.mipmap.ic_launcher)),
        )
        context!!.startActivity(chooser)
    }
}
