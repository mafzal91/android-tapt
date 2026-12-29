package com.linute.linute.MainContent.DiscoverFragment

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.linute.linute.API.API_Methods
import com.linute.linute.API.LSDKUser
import com.linute.linute.MainContent.DiscoverFragment.BaseFeedItem.OnUriReadyListener
import com.linute.linute.R
import com.linute.linute.SquareCamera.ImageUtility
import com.linute.linute.UtilsAndHelpers.VideoExport
import java.io.IOException

/** Makes the picture or video that "Share" sends: the post, with its owner and college above it. */
object PostShare {

    @JvmStatic
    fun shareImagePost(post: Post, context: Context, listener: OnUriReadyListener) {
        listener.onUriProgress(10)

        Glide.with(context).asBitmap().load(post.image).into(object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                addHeader(post, resource, context, listener)
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                listener.onUriFail(IOException("Image failed to load"))
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        })
    }

    private fun addHeader(post: Post, picture: Bitmap, context: Context, listener: OnUriReadyListener) {
        Glide.with(context).asBitmap().load(post.userImage).into(object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                listener.onUriProgress(50)

                val header = header(post, resource, context)
                val height = (header.width.toFloat() / picture.width * picture.height).toInt()
                val shared = Bitmap.createBitmap(header.width, header.height + height, Bitmap.Config.ARGB_8888)

                val canvas = Canvas(shared)
                val background = header.background
                if (background != null) background.draw(canvas) else canvas.drawColor(Color.WHITE)
                header.draw(canvas)

                listener.onUriProgress(75)

                canvas.drawBitmap(
                    picture,
                    Rect(0, 0, picture.width, picture.height),
                    Rect(0, header.height, canvas.width, canvas.height),
                    null,
                )

                val uri = ImageUtility.savePicture(context, shared)
                // Glide uses the other two again, so they are not recycled
                shared.recycle()
                listener.onUriReady(uri)
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                listener.onUriFail(IOException("Image failed to load"))
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        })
    }

    @JvmStatic
    fun shareVideoPost(post: Post, context: Context, listener: OnUriReadyListener) {
        val outputFile = ImageUtility.getVideoUri()

        Glide.with(context).asBitmap().load(post.userImage).into(object : CustomTarget<Bitmap>() {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                val header = header(post, resource, context)
                val picture = Bitmap.createBitmap(header.width, header.height, Bitmap.Config.ARGB_8888)

                val canvas = Canvas(picture)
                canvas.drawColor(Color.WHITE)
                header.draw(canvas)

                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(post.videoUrl, API_Methods.getMainHeader(LSDKUser(context).token))
                val width = retriever.getFrameAtTime(0)!!.width
                val height = retriever.getFrameAtTime(0)!!.height

                VideoExport.startShare(
                    context, Uri.parse(post.videoUrl), outputFile, width, height, picture,
                    object : VideoExport.Listener {
                        override fun onProgress(percent: Int) = listener.onUriProgress(percent)

                        override fun onDone() = listener.onUriReady(Uri.parse(outputFile))

                        override fun onFailed(e: Exception) = listener.onUriFail(e)
                    },
                )
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        })
    }

    private fun header(post: Post, profileImage: Bitmap, context: Context): View {
        val header = LayoutInflater.from(context).inflate(R.layout.share_name_header, null, false)
        header.findViewById<ImageView>(R.id.feedDetail_profile_image).setImageBitmap(profileImage)
        header.findViewById<TextView>(R.id.feedDetail_user_name).text = post.userName
        header.findViewById<TextView>(R.id.college_name).text = post.collegeName

        val width = context.resources.displayMetrics.widthPixels
        header.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        header.layout(0, 0, width, header.measuredHeight)
        return header
    }
}
