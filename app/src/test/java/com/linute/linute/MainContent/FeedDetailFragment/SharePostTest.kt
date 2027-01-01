package com.linute.linute.MainContent.FeedDetailFragment

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.view.View
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bumptech.glide.Glide
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.MainContent.Global.GlobalTest
import com.linute.linute.R
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowEnvironment
import org.robolectric.util.ReflectionHelpers

/** The button under a post with a picture. It saves the picture, then other apps can have it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class SharePostTest : GlobalTest() {

    @Before
    fun saveWhereAPhoneDoes() {
        // Here "Pictures" is not in the shared folder by itself
        ShadowEnvironment.setExternalStorageDirectory(Environment.getExternalStoragePublicDirectory("Pictures").parentFile!!.toPath())
        // It remembers its folders, and each test has other ones
        ReflectionHelpers.getStaticField<MutableMap<*, *>>(FileProvider::class.java, "sCache").clear()
    }

    private fun openPost(id: String) {
        pictures.colors["post.jpg"] = Color.RED
        pictures.colors["jo.jpg"] = Color.BLUE
        val post = JSONObject().put("id", id).put("type", Post.POST_TYPE_IMAGE).put("images", JSONArray().put("post.jpg"))
            .put("date", "2026-11-28T12:00:00.000Z").put("title", "").put("privacy", 0).put("isAnonymousCommentsDisabled", false)
            .put("owner", JSONObject().put("id", "jo").put("fullName", "Jo Doe").put("profileImage", "jo.jpg"))
            .put("college", JSONObject().put("name", "College")).put("anonymousImage", "")
            .put("numberOfLikes", 0).put("numberOfComments", 0).put("isLiked", false)
            .put("imageSizes", JSONObject().put("width", 300).put("height", 200))
        start()
        activity.addFragmentToContainer(FeedDetailPage.newInstance(Post(post), true))
        settle()
        while (shadowOf(activity).nextStartedActivity != null) Unit
    }

    private fun button() = robot.views().single { it.id == R.id.feed_control_bar_share_button }

    private fun share() {
        button().performClick()
        settle()
    }

    private fun isShown(id: Int) = button().findViewById<View>(id).isShown

    private fun opened(): Intent? = shadowOf(activity).nextStartedActivity

    /** From Android 11 an app may save without asking. */
    @Test
    fun itSavesThePictureAndOffersItToOtherApps() {
        openPost("shared")
        share()
        robot.waitFor { shadowOf(activity).peekNextStartedActivity() != null }
        val chooser = opened()!!
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("image/jpg", send.type)
        val picture = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertEquals("content", picture.scheme)
        assertNotNull(activity.contentResolver.openInputStream(picture)!!.use { it.read() })
        val asked = shadowOf(activity).lastRequestedPermission?.requestedPermissions.orEmpty()
        assertFalse(Manifest.permission.WRITE_EXTERNAL_STORAGE in asked)
        robot.settle()
        robot.waitFor { isShown(R.id.postShare) } // the ring is gone again
    }

    @Test
    fun aPictureThatDoesNotLoadIsNotShared() {
        openPost("broken")
        pictures.colors.clear()
        Glide.get(activity).clearMemory()
        share()
        robot.waitFor { isShown(R.id.postShare) }
        assertNull(opened())
    }

    /** Up to Android 10 it asks first. An old fault: after a yes nothing happens, and the ring turns on. Another tap shares. */
    @Test
    @Config(sdk = [24])
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    fun anOldPhoneAsksForThePermissionToSave() {
        openPost("asked")
        share()
        val asked = shadowOf(activity).lastRequestedPermission
        assertArrayEquals(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), asked.requestedPermissions)
        assertNull(opened())
        shadowOf(activity).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        activity.onRequestPermissionsResult(asked.requestCode, asked.requestedPermissions, intArrayOf(PackageManager.PERMISSION_GRANTED))
        settle()
        assertNull(opened())
        assertTrue(isShown(R.id.shareProgress))
        share()
        robot.waitFor { shadowOf(activity).peekNextStartedActivity() != null }
        assertEquals(Intent.ACTION_CHOOSER, opened()!!.action)
    }
}
