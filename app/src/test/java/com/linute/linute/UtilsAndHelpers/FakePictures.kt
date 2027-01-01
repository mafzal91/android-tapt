package com.linute.linute.UtilsAndHelpers

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.Options
import com.bumptech.glide.load.data.DataFetcher
import com.bumptech.glide.load.model.ModelLoader
import com.bumptech.glide.load.model.ModelLoaderFactory
import com.bumptech.glide.load.model.MultiModelLoaderFactory
import com.bumptech.glide.signature.ObjectKey
import org.junit.rules.ExternalResource
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.CopyOnWriteArrayList

/** Takes Glide's requests, so no picture comes from the net. Each one is of a single color. */
class FakePictures : ExternalResource() {

    /** The addresses that were asked for. */
    val asked = CopyOnWriteArrayList<String>()

    /** Their names, without my own one, which is empty here. */
    fun names() = asked.map { it.substringAfterLast("/") }.filter { it.isNotEmpty() }

    /** The color by the end of the address. Without one the picture doesn't load. */
    val colors = mutableMapOf<String, Int>()

    override fun before() {
        Glide.tearDown()
        Glide.get(ApplicationProvider.getApplicationContext<Context>()).registry
            .replace(String::class.java, InputStream::class.java, Loader())
    }

    override fun after() = Glide.tearDown()

    private inner class Loader : ModelLoaderFactory<String, InputStream>, ModelLoader<String, InputStream> {
        override fun build(factories: MultiModelLoaderFactory) = this
        override fun teardown() = Unit
        override fun handles(url: String) = true

        // Never from a file
        override fun buildLoadData(url: String, width: Int, height: Int, options: Options) =
            ModelLoader.LoadData(ObjectKey(Any()), Fetcher(url))
    }

    private inner class Fetcher(private val url: String) : DataFetcher<InputStream> {
        override fun loadData(priority: Priority, callback: DataFetcher.DataCallback<in InputStream>) {
            asked += url
            val color = colors.entries.firstOrNull { url.endsWith(it.key) }?.value
                ?: return callback.onLoadFailed(IOException("no picture"))
            val bytes = ByteArrayOutputStream()
            Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
                .compress(Bitmap.CompressFormat.PNG, 100, bytes)
            callback.onDataReady(bytes.toByteArray().inputStream())
        }

        override fun cleanup() = Unit
        override fun cancel() = Unit
        override fun getDataClass() = InputStream::class.java
        override fun getDataSource() = DataSource.REMOTE
    }
}
