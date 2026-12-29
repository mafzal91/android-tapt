package com.linute.linute.SquareCamera

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.util.Log
import android.view.View
import com.linute.linute.MainContent.EditScreen.PostOptions
import com.linute.linute.MainContent.Uploading.UploadWorker
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date

/** Saves the pictures and videos that Tapt makes. */
object ImageUtility {

    /**
     * Saves to Pictures/Tapt and tells the gallery about it.
     * @param context null once a screen is gone. That crashes, but only after saving.
     * @return null if there is no folder to save to
     */
    @JvmStatic
    fun savePicture(context: Context?, bitmap: Bitmap?): Uri? {
        val file = newFile("IMG_", ".jpg") ?: return null
        if (!file.exists()) {
            try {
                file.createNewFile()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }

        writeJpeg(bitmap, file)
        return announce(context, file)
    }

    @JvmStatic
    fun savePictureToCache(context: Context?, bitmap: Bitmap?): Uri? {
        if (context == null) return null
        val image = File(context.cacheDir, "temp.jpg")
        writeJpeg(bitmap, image)
        return Uri.fromFile(image)
    }

    /** Photos picked from the gallery are already on the phone, so they don't get a second copy. */
    @JvmStatic
    fun keepsPhoneCopy(type: PostOptions.ContentType?): Boolean = type != PostOptions.ContentType.UploadedPhoto

    @JvmStatic
    fun savePostPicture(context: Context?, bitmap: Bitmap?, type: PostOptions.ContentType?): Uri? =
        if (keepsPhoneCopy(type)) savePicture(context, bitmap)
        else savePictureForUpload(context!!, bitmap, Bitmap.CompressFormat.JPEG)

    /**
     * A private copy for a post to upload from. It doesn't show up on the phone, and each post gets
     * its own, so a waiting upload isn't overwritten. UploadWorker deletes it once posted.
     */
    @JvmStatic
    fun savePictureForUpload(context: Context, bitmap: Bitmap?, format: Bitmap.CompressFormat): Uri? {
        val dir = UploadWorker.uploadDir(context.filesDir)
        if (!dir.isDirectory && !dir.mkdirs()) return null

        return try {
            val image = File.createTempFile("image", if (format == Bitmap.CompressFormat.PNG) ".png" else ".jpg", dir)
            FileOutputStream(image).use { bitmap!!.compress(format, 100, it) }
            Uri.fromFile(image)
        } catch (e: IOException) {
            e.printStackTrace()
            null
        }
    }

    @JvmStatic
    fun deleteCachedVideo(uri: Uri?) {
        if (uri == null) return
        val deleted = File(uri.path!!).delete()
        Log.i("VIDEO", "deleteCachedVideo: cached video ${if (deleted) "" else "NOT "}deleted")
    }

    /** A path in Pictures/Tapt for a new video, or null if there is no folder. Nothing is written yet. */
    @JvmStatic
    fun getVideoUri(): String? = newFile("VID_", ".mp4")?.path

    /** So that the gallery shows the video. */
    @JvmStatic
    fun broadcastVideo(context: Context, vid: String) {
        announce(context, File(vid))
    }

    /** A picture of the view, on white if it has no background. */
    @JvmStatic
    fun getBitmapFromView(view: View): Bitmap {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val background = view.background
        if (background != null) background.draw(canvas) else canvas.drawColor(Color.WHITE)
        view.draw(canvas)
        return bitmap
    }

    private fun newFile(prefix: String, end: String): File? {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Tapt")
        if (!dir.exists() && !dir.mkdirs()) return null

        val time = SimpleDateFormat("yyyyMMdd_HHmmss").format(Date())
        return File(dir, prefix + time + end)
    }

    /** A failure is only logged. */
    private fun writeJpeg(bitmap: Bitmap?, file: File) {
        try {
            val out = ByteArrayOutputStream()
            bitmap!!.compress(Bitmap.CompressFormat.JPEG, 100, out)
            FileOutputStream(file).use { it.write(out.toByteArray()) }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    @Suppress("DEPRECATION")
    private fun announce(context: Context?, file: File): Uri {
        val uri = Uri.fromFile(file)
        context!!.sendBroadcast(Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE).setData(uri))
        return uri
    }
}
