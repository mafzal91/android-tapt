package com.linute.linute.MainContent.Uploading

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Queues a failed upload again when its notification is tapped. */
class UploadRetryReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION") // the new way needs Android 13
    override fun onReceive(context: Context, intent: Intent) {
        val post = intent.getParcelableExtra<PendingUploadPost>(PendingUploadPost.PENDING_POST_KEY) ?: return
        UploadWorker.enqueue(context, post)
    }
}
