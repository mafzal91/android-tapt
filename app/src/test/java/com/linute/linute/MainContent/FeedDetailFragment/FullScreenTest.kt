package com.linute.linute.MainContent.FeedDetailFragment

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.DiscoverFragment.DiscoverHolderFragment
import com.linute.linute.MainContent.DiscoverFragment.Post
import com.linute.linute.MainContent.Global.GlobalFragment
import com.linute.linute.MainContent.Global.GlobalTest
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import com.linute.linute.UtilsAndHelpers.VideoClasses.TextureVideoView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import org.robolectric.util.ReflectionHelpers
import java.io.File
import kotlin.math.abs

/** A picture or video on the whole screen: after a long press on a post, or a tap on one in a chat or a comment. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class FullScreenTest : GlobalTest() {

    @get:Rule
    val folder = TemporaryFolder()

    /** Blue at the left and right edge, red between. */
    private fun picture(width: Int = 200, height: Int = 100): Uri {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        for (x in 0 until width) for (y in 0 until height) {
            picture.setPixel(x, y, if (x < width / 10 || x >= width - width / 10) Color.BLUE else Color.RED)
        }
        val file = File(folder.root, "picture$width.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun show(link: Uri, type: Int = Post.POST_TYPE_IMAGE) {
        activity.addFragmentOnTop(ViewFullScreenFragment.newInstance(link, type), "full_view")
        settle()
    }

    private fun openPicture(link: Uri = picture()) {
        open()
        show(link)
        robot.waitFor { words().isEmpty() }
        robot.rest() // it fades in
    }

    /** This page has none. */
    override fun bar(): Rect = if (isOpen()) robot.screen().run { Rect(left, top, right, top) } else super.bar()

    private fun isOpen() = shown() is ViewFullScreenFragment

    private fun isNear(expected: Int, actual: Int) = abs(expected - actual) <= 3

    private fun assertNear(expected: Int, actual: Int) = assertTrue("$actual instead of $expected", isNear(expected, actual))

    /** Where the picture is, by its colors on the two lines through the middle of this page. */
    private fun shownPicture(): Rect {
        val page = robot.draw()
        val middle = robot.screen()
        fun isBlack(x: Int, y: Int) = page.getPixel(x, y).let { Color.red(it) < 100 && Color.blue(it) < 100 }
        val across = (0 until page.width).filter { !isBlack(it, middle.centerY()) }
        val down = (middle.top until page.height).filter { !isBlack(middle.centerX(), it) }
        return Rect(across.first(), down.first(), across.last() + 1, down.last() + 1)
    }

    /** The red part is eight tenths of the picture, so it also tells the size of one that is wider than the screen. */
    private fun red(): IntRange {
        val page = robot.draw()
        val reds = (0 until page.width).filter { Color.red(page.getPixel(it, robot.screen().centerY())) > 200 }
        return reds.first()..reds.last()
    }

    // Two fingers, one beside the other, around this place

    private fun pinch(from: Int, to: Int, x: Int = robot.screen().centerX(), y: Int = robot.screen().centerY()) {
        val down = SystemClock.uptimeMillis()
        fun touch(action: Int, width: Int, fingers: Int = 2) {
            val ids = Array(fingers) { id -> MotionEvent.PointerProperties().apply { this.id = id; toolType = MotionEvent.TOOL_TYPE_FINGER } }
            val places = Array(fingers) { id ->
                MotionEvent.PointerCoords().apply {
                    this.x = (if (id == 0) x - width / 2 else x + width / 2).toFloat()
                    this.y = y.toFloat()
                    pressure = 1f
                    size = 1f
                }
            }
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, fingers, ids, places, 0, 0, 1f, 1f, 0, 0, 0, 0)
            activity.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        touch(MotionEvent.ACTION_DOWN, from, 1)
        touch(MotionEvent.ACTION_POINTER_DOWN or second, from)
        for (step in 1..20) {
            SystemClock.sleep(16)
            touch(MotionEvent.ACTION_MOVE, from + (to - from) * step / 20)
        }
        touch(MotionEvent.ACTION_POINTER_UP or second, to)
        touch(MotionEvent.ACTION_UP, to, 1)
        robot.rest()
    }

    // A picture

    @Test
    fun aPictureIsAsLargeAsFitsOnBlack() {
        openPicture()
        val screen = robot.screen()
        val picture = shownPicture()
        assertNear(screen.left, picture.left)
        assertNear(screen.right, picture.right)
        assertNear(screen.width() / 2, picture.height())
        assertNear(screen.centerY(), picture.centerY())
        assertEquals("FF000000", robot.color(screen.centerX(), screen.top + dp(40)))
    }

    @Test
    fun aHighPictureFitsToo() {
        openPicture(picture(50, 400))
        val screen = robot.screen()
        val picture = shownPicture()
        assertNear(screen.height(), picture.height())
        assertNear(screen.height() / 8, picture.width())
        assertNear(screen.centerX(), picture.centerX())
    }

    /** An article's post has a type of its own. */
    @Test
    fun whatIsNotAVideoIsAPicture() {
        open()
        show(picture(), 4)
        robot.waitFor { words().isEmpty() }
        robot.rest()
        assertNear(robot.screen().width() / 2, shownPicture().height())
    }

    /** Nothing says that it is broken. */
    @Test
    fun aBrokenPictureLoadsForever() {
        open()
        show(Uri.fromFile(File(folder.root, "lost.png")))
        Thread.sleep(300)
        settle()
        assertEquals(listOf("loading..."), words())
        assertTrue(isNear(robot.screen().centerX(), place("loading...").centerX()))
        assertTrue(isNear(robot.screen().centerY(), place("loading...").centerY()))
        assertNull(robot.toast())
        robot.back()
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
    }

    // Zoom

    @Test
    fun twoFingersZoom() {
        openPicture()
        val width = robot.screen().width()
        pinch(dp(190), dp(340))
        val red = red()
        assertTrue("$red", red.first == 0 && red.last == width - 1) // the blue edges are outside
        val twice = shownPicture().height()
        assertTrue("$twice of $width", twice in width * 7 / 10..width * 11 / 10)
        assertNear(robot.screen().centerY(), shownPicture().centerY())
        pinch(dp(340), dp(190))
        assertTrue(shownPicture().height() < twice)
    }

    @Test
    fun itGetsThreeTimesAsLargeAndNotSmallerThanTheScreen() {
        openPicture()
        val width = robot.screen().width()
        repeat(4) { pinch(dp(60), dp(300)) }
        assertNear(width * 3 / 2, shownPicture().height())
        repeat(6) { pinch(dp(300), dp(60)) }
        assertNear(width / 2, shownPicture().height())
        assertNear(robot.screen().centerY(), shownPicture().centerY())
        assertNear(width / 10, red().first)
    }

    @Test
    fun aZoomedPictureFollowsAFingerToItsEdge() {
        openPicture()
        pinch(dp(190), dp(340))
        val screen = robot.screen()
        fun move(x: Int) = robot.swipe(screen.centerX(), screen.centerY(), screen.centerX() + x, screen.centerY())
        repeat(6) { move(dp(150)) }
        assertEquals("the left edge stays at the left", "FF0000FF", robot.color(screen.left + 2, screen.centerY()))
        repeat(12) { move(-dp(150)) }
        assertEquals("FF0000FF", robot.color(screen.right - 3, screen.centerY()))
    }

    // Leaving

    /** There is no swipe that closes it, and a picture that fits doesn't move. */
    @Test
    fun swipesAndTapsDoNotCloseIt() {
        openPicture()
        val place = shownPicture()
        drag(dp(300))
        drag(-dp(300))
        val middle = robot.screen()
        robot.swipe(middle.centerX(), middle.centerY(), middle.centerX() + dp(150), middle.centerY())
        repeat(2) { robot.tap(Rect(place)) }
        assertTrue(isOpen())
        assertEquals(place, shownPicture())
    }

    /** No buttons: saving and sharing are only under the post itself. */
    @Test
    fun thereIsNothingButThePicture() {
        openPicture()
        assertEquals(emptyList<String>(), words())
        for (y in robot.screen().run { listOf(top + dp(20), bottom - dp(20)) }) {
            for (x in robot.screen().run { left until right step dp(4) }) assertEquals("FF000000", robot.color(x, y))
        }
    }

    @Test
    fun backShowsThePageBelowAsItWas() {
        open()
        val below = shown()
        val words = words()
        show(picture())
        assertSame(below, activity.supportFragmentManager.fragments.first { it is GlobalFragment })
        robot.back()
        assertSame(below, shown())
        assertEquals(words, words())
    }

    /** A tap doesn't reach what is below. */
    @Test
    fun thePageBelowHearsNoTaps() {
        trends += trend("A trend")
        open()
        val card = card("A trend")
        show(picture())
        robot.tap(card)
        assertTrue(isOpen())
        robot.back()
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
    }

    private fun isStatusBarHidden() = activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_FULLSCREEN != 0

    @Test
    fun theStatusBarIsAwayWhileItIsOpen() {
        openPicture()
        assertTrue(isStatusBarHidden())
        robot.back()
        assertFalse(isStatusBarHidden())
    }

    // Turning the phone

    @Test
    fun aPhoneThatIsTurnedKeepsItUpright() {
        openPicture()
        val info = activity.packageManager.getActivityInfo(ComponentName(activity, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, info.screenOrientation)
        val before = activity
        pinch(dp(190), dp(340))
        val place = shownPicture()
        // All that the app hears when the system doesn't turn it
        robot.controller.configurationChange(Configuration(activity.resources.configuration).apply { orientation = Configuration.ORIENTATION_LANDSCAPE })
        robot.rest()
        assertSame(before, activity)
        assertTrue(isOpen())
        assertEquals(place, shownPicture())
    }

    /**
     * The app stays upright, also on a large screen. Its size can still change, as when a foldable is opened or the
     * screen is split. The app then starts again on the feed, whatever was open.
     */
    @Test
    @Config(qualifiers = "sw800dp-w800dp-h1280dp-port-xhdpi")
    fun aTabletThatIsTurnedLeadsToTheFeed() {
        openPicture()
        robot.controller.configurationChange(Configuration(activity.resources.configuration).apply {
            orientation = Configuration.ORIENTATION_LANDSCAPE
            screenWidthDp = 1280
            screenHeightDp = 800
        })
        val turned = robot.controller.get()
        turned.supportFragmentManager.executePendingTransactions()
        val page = turned.supportFragmentManager.findFragmentById(com.linute.linute.R.id.mainActivity_fragment_holder)
        assertSame(DiscoverHolderFragment::class.java, page!!.javaClass)
    }

    // A video

    private val film = Uri.parse("http://tapt.test/v.mp4")

    private fun video() = robot.views().filterIsInstance<TextureVideoView>().single()

    private fun player(): MediaPlayer? = ReflectionHelpers.getField(video(), "mMediaPlayer")

    /** The phone gives a video its place to draw on a moment later. Here somebody has to. */
    private fun openVideo() {
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(activity, film, null), ShadowMediaPlayer.MediaInfo(10_000, 100))
        show(film, Post.POST_TYPE_VIDEO)
        robot.rest()
    }

    private fun giveItAPlace() {
        video().surfaceTextureListener!!.onSurfaceTextureAvailable(SurfaceTexture(0), 100, 100)
    }

    @Test
    fun aVideoLoadsThenPlaysAgainAndAgain() {
        open()
        openVideo()
        assertEquals(listOf("loading..."), words())
        giveItAPlace()
        robot.settle()
        val player = player()!!
        assertTrue(player.isPlaying)
        assertEquals(emptyList<String>(), words())
        assertEquals(film, video().uri)
        shadowOf(player).invokeCompletionListener()
        assertTrue(player.isPlaying)
        assertSame(player, player())
    }

    /** The turquoise icon in the middle. */
    private fun isPaused(): Boolean {
        val page = robot.draw()
        return robot.screen().run { (centerX() - dp(20) until centerX() + dp(20)).any { Color.green(page.getPixel(it, centerY())) > 150 } }
    }

    /** An old fault: no tap makes it go on. Only the way out and in again does. */
    @Test
    fun aVideoThatWasInterruptedStaysPaused() {
        open()
        openVideo()
        giveItAPlace()
        robot.settle()
        assertFalse(isPaused())
        val player = player()!!
        robot.leave()
        assertFalse(player.isPlaying)
        robot.comeBack()
        assertTrue(isPaused())
        robot.screen().run { robot.tap(Rect(left, top, right, bottom)) }
        assertFalse(player.isPlaying)
        assertTrue(isPaused())
    }

    @Test
    fun aVideoEndsInTheBackgroundAndWhenItIsLeft() {
        open()
        openVideo()
        giveItAPlace()
        robot.settle()
        robot.controller.pause().stop()
        assertNull("the player is gone", player())
        robot.controller.restart().start().resume()
        settle()
        robot.back()
        openVideo()
        giveItAPlace()
        robot.settle()
        val video = video()
        robot.back()
        assertNull(ReflectionHelpers.getField<MediaPlayer?>(video, "mMediaPlayer"))
        assertNull(ReflectionHelpers.getField<TextureVideoView?>(SingleVideoPlaybackManager.getInstance(), "mTextureVideoView"))
    }

    /** A video in the feed ends, so there is only one sound. */
    @Test
    fun onlyOneVideoPlays() {
        open()
        val other = TextureVideoView(activity)
        SingleVideoPlaybackManager.getInstance().playNewVideo(other, film)
        openVideo()
        assertSame(video(), ReflectionHelpers.getField(SingleVideoPlaybackManager.getInstance(), "mTextureVideoView"))
    }
}
