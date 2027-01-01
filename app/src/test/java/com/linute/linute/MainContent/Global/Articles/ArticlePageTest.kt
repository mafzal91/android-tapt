package com.linute.linute.MainContent.Global.Articles

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.util.Base64
import android.webkit.WebView
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.Global.Articles.ArticleElement.ElementTypes
import com.linute.linute.MainContent.Global.GlobalFragment
import com.linute.linute.MainContent.Global.GlobalTest
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import kotlin.math.abs

/** An article: its words, pictures, GIFs, videos and links, and what its buttons do. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class ArticlePageTest : GlobalTest() {

    private val content = JSONArray()

    /** Videos must not come from the net either. */
    @Before
    fun stayOffline() {
        for (kind in listOf("http", "https")) {
            System.setProperty("$kind.proxyHost", "127.0.0.1")
            System.setProperty("$kind.proxyPort", "1")
        }
    }

    @After
    fun goOnline() {
        for (kind in listOf("http", "https")) {
            System.clearProperty("$kind.proxyHost")
            System.clearProperty("$kind.proxyPort")
        }
    }

    private fun add(type: Int, value: String, link: String = "", width: Int = 200, height: Int = 100, preloader: String = "") {
        content.put(JSONObject().put("type", type).put("value", value).put("attribution", link).put("preloader", preloader)
            .put("size", JSONObject().put("width", width).put("height", height)))
    }

    private fun addWords(count: Int) = (1..count).forEach { add(ElementTypes.PARAGRAPH, "Paragraph $it. " + "More words. ".repeat(20)) }

    private fun json() = article("Exams are near", views = 7).put("content", content)

    /** From Global, as with a tap on its card. */
    private fun openArticle(json: JSONObject = json()) {
        open()
        posts.clear()
        activity.addFragmentToContainer(ArticleFragment.newInstance(Article(json)))
        settle()
    }

    private fun openById() {
        open()
        posts.clear()
        ShadowToast.reset()
        activity.addFragmentToContainer(ArticleFragment.newInstance("some"))
        robot.settle()
    }

    override fun bar(): Rect =
        if (shown() is ArticleFragment) robot.screen().run { Rect(left, top, right, top + dp(56)) } else super.bar()

    private fun back() {
        robot.back()
        settle()
    }

    private fun assertNear(expected: Int, actual: Int) = assertTrue("$actual instead of $expected", abs(expected - actual) <= 2)

    // Words

    private val top = listOf("Exams are near", "Author", DATE, "2", "1", "7")
    private val buttons = listOf("Fire", "Comment", "Share")

    @Test
    fun everyPartIsThereInItsOrder() {
        add(ElementTypes.TITLE, "A title")
        add(ElementTypes.HEADER, "A heading")
        add(ElementTypes.PARAGRAPH, "A paragraph")
        add(ElementTypes.QUOTE, "A quote")
        add(ElementTypes.CAPTION, "A caption")
        add(ElementTypes.ATTRIBUTION, "An attribution")
        add(ElementTypes.AUTHOR, "Somebody")
        add(ElementTypes.DATE, "Today")
        add(ElementTypes.LINK, "A link")
        add(42, "Something new")
        openArticle()
        val parts = listOf(
            "A title", "A heading", "A paragraph", "A quote", "A caption", "An attribution", "Somebody", "Today", "A link",
            "ERROR [42] is not a valid element \n content: Something new",
        )
        assertEquals((top + parts + buttons).sorted(), words().sorted())
        for ((above, below) in (listOf("Exams are near", "Author", "7") + parts - "Today" + "Fire").zipWithNext()) {
            assertTrue("$above over $below", place(above).bottom <= place(below).top + dp(1))
        }
        // An author and a date share a line, at its two ends
        assertNear(place("Somebody").top, place("Today").top)
        assertTrue(place("Somebody").centerX() < place("Today").centerX())
    }

    @Test
    fun theNumbersOfTheArticleAreInOneLine() {
        openArticle()
        val (likes, comments, views) = listOf("2", "1", "7").map { place(it) }
        assertNear(likes.centerY(), comments.centerY())
        assertNear(likes.centerY(), views.centerY())
        assertTrue(likes.right < comments.left && comments.right < views.left)
    }

    @Test
    fun theTitleIsAlsoInTheBar() {
        openArticle()
        assertEquals(listOf("Exams are near"), wordsInTheBar())
    }

    // Pictures

    @Test
    fun aPictureIsAsWideAsThePage() {
        pictures.colors["a.jpg"] = Color.RED // 60 by 90
        add(ElementTypes.IMAGE, "https://example.com/a.jpg")
        add(ElementTypes.PARAGRAPH, "After it")
        openArticle()
        robot.waitFor { place("After it").top > robot.screen().width() }
        assertTrue("https://example.com/a.jpg" in pictures.asked)
        val page = robot.screen()
        val bottom = place("After it").top
        for (x in listOf(page.left + 1, page.right - 2)) {
            assertEquals("FFFF0000", robot.color(x, bottom - dp(12)))
            assertEquals("FFFF0000", robot.color(x, bottom - page.width() * 3 / 2 + dp(4)))
        }
    }

    @Test
    fun aPictureWithOnlyANameComesFromOurServer() {
        add(ElementTypes.IMAGE, "a.jpg")
        openArticle()
        assertTrue(Utils.getArticleImageUrl("a.jpg") in pictures.asked)
    }

    /** Until the picture is there its small preview is shown, or an empty square when it has none. */
    @Test
    fun aBrokenPictureKeepsItsPreview() {
        val preview = ByteArrayOutputStream()
        Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }.compress(Bitmap.CompressFormat.PNG, 100, preview)
        for ((preloader, color, height) in listOf(
            Triple("data:image/png;base64," + Base64.encodeToString(preview.toByteArray(), Base64.DEFAULT), "FF00FF00", 0.5f),
            Triple("", "FFFFFFFF", 1f),
        )) {
            add(ElementTypes.PARAGRAPH, "Before it")
            add(ElementTypes.IMAGE, "https://example.com/lost.jpg", preloader = preloader)
            add(ElementTypes.PARAGRAPH, "After it")
            openArticle()
            assertTrue("https://example.com/lost.jpg" in pictures.asked)
            val room = place("After it").top - place("Before it").bottom
            assertTrue("$room", abs(room - robot.screen().width() * height) <= dp(18))
            assertEquals(color, robot.color(robot.screen().centerX(), place("After it").top - dp(40)))
            robot.close()
            while (content.length() > 0) content.remove(0)
        }
    }

    // GIFs

    private fun gifs() = robot.views().filterIsInstance<WebView>()

    @Test
    fun aGifIsShownByTheBrowserInsideTheApp() {
        add(ElementTypes.GIF, "https://example.com/a.gif")
        openArticle()
        assertEquals(
            "<html><body><img style='display:block; width:100%' src=\"https://example.com/a.gif\"></body></html>",
            shadowOf(gifs().single()).lastLoadData.data,
        )
        assertTrue("not by Glide", pictures.asked.none { it.endsWith(".gif") })
    }

    /** What the browser shows instead is its own. The rest of the article doesn't notice. */
    @Test
    fun aBrokenGifLeavesTheRestAlone() {
        add(ElementTypes.PARAGRAPH, "Before it")
        add(ElementTypes.GIF, "lost.gif")
        add(ElementTypes.PARAGRAPH, "After it")
        openArticle()
        assertTrue(Utils.getArticleImageUrl("lost.gif") in shadowOf(gifs().single()).lastLoadData.data)
        assertTrue(isThere("Before it") && isThere("After it"))
        assertNull(robot.toast())
    }

    // Videos

    private fun videos() = robot.views().filterIsInstance<PlayerView>().filter { it.isShown }

    private fun player() = videos().single().player as ExoPlayer

    private fun ExoPlayer.isGoingOn() = !isReleased && playWhenReady

    private val Player.address get() = currentMediaItem!!.localConfiguration!!.uri.toString()

    private fun openVideo() {
        add(ElementTypes.VIDEO, "https://example.com/v.mp4")
        addWords(30)
        openArticle()
    }

    @Test
    fun aVideoWaitsForATap() {
        openVideo()
        assertFalse(player().playWhenReady)
        assertEquals("https://example.com/v.mp4", player().address)
        assertTrue(videos().single().useController)
        assertEquals(2000, videos().single().controllerShowTimeoutMs)
    }

    @Test
    fun aVideoIsAsWideAsThePageAndKeepsItsShape() {
        openVideo()
        assertEquals(robot.screen().width(), videos().single().width)
        assertEquals(robot.screen().width() / 2, videos().single().height)
    }

    @Test
    fun aVideoWithOnlyANameComesFromOurServer() {
        add(ElementTypes.VIDEO, "v.mp4")
        openArticle()
        assertEquals(Utils.getArticleVideoUrl("v.mp4"), player().address)
    }

    @Test
    fun aVideoHasItsSound() {
        openVideo()
        player().play()
        assertEquals(1f, player().volume)
        assertFalse(player().isDeviceMuted)
        assertFalse(C.TRACK_TYPE_AUDIO in player().trackSelectionParameters.disabledTrackTypes)
    }

    /** Nothing is said, and a tap tries again. */
    @Test
    fun aBrokenVideoStaysBlackAndLeavesTheRestAlone() {
        add(ElementTypes.VIDEO, "https://example.com/v.mp4")
        add(ElementTypes.PARAGRAPH, "After it")
        openArticle()
        robot.waitFor { player().playerError != null }
        assertEquals("FF000000", robot.color(robot.screen().centerX(), place("After it").top - dp(20)))
        assertTrue(isThere("After it"))
        assertNull(robot.toast())
    }

    @Test
    fun aVideoStopsWhenThePageIsLeft() {
        openVideo()
        val player = player()
        player.play()
        back()
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
        assertTrue(player.isReleased)
    }

    /** And waits at the same place for somebody who comes back. */
    @Test
    fun aVideoStopsUnderTheComments() {
        openVideo()
        val player = player()
        player.seekTo(5000)
        player.play()
        tap(place("Comment"))
        assertFalse(player.isGoingOn())
        back()
        assertFalse(player().playWhenReady)
        assertEquals(5000, player().currentPosition)
    }

    @Test
    fun aVideoStopsInTheBackground() {
        openVideo()
        val player = player()
        player.seekTo(5000)
        player.play()
        robot.controller.pause()
        settle()
        assertTrue("a window over the app doesn't stop it", player.isGoingOn())
        robot.controller.stop()
        settle()
        assertFalse(player.isGoingOn())
        robot.controller.restart().start().resume()
        settle()
        assertFalse(player.playWhenReady)
        assertSame(player, player())
        assertEquals(5000, player.currentPosition)
    }

    @Test
    fun aVideoStopsWhenItIsScrolledAway() {
        openVideo()
        val player = player()
        player.seekTo(5000)
        player.play()
        repeat(3) { drag(-dp(600)) }
        assertEquals(0, videos().size)
        assertFalse(player.isGoingOn())
        repeat(3) { drag(dp(600)) }
        assertFalse(player().playWhenReady)
        assertEquals(5000, player().currentPosition)
    }

    /** It takes taps, and leaves drags to the page. */
    @Test
    fun aFingerOnAVideoMovesTheArticle() {
        add(ElementTypes.VIDEO, "https://example.com/v.mp4", width = 1, height = 1)
        addWords(30)
        openArticle()
        val screen = robot.screen()
        assertTrue(videos().single().let { with(robot) { it.place() } }.contains(screen.centerX(), screen.centerY()))
        assertTrue(isThere("Author"))
        drag(-dp(300))
        assertFalse(isThere("Author"))
    }

    // Links

    private fun opened(): String? = shadowOf(activity).nextStartedActivity?.run {
        assertEquals(Intent.ACTION_VIEW, action)
        dataString
    }

    private fun forgetWhatWasOpened() {
        while (shadowOf(activity).nextStartedActivity != null) Unit
    }

    @Test
    fun aLinkOpensOutsideOfTheApp() {
        add(ElementTypes.LINK, "Read more", "http://www.example.com/news")
        openArticle()
        forgetWhatWasOpened()
        assertFalse("the address is shown instead", isThere("Read more"))
        tap(place("http://www.example.com/news"))
        assertEquals("http://www.example.com/news", opened())
        assertNull(opened())
        assertSame(ArticleFragment::class.java, shown()!!.javaClass)
    }

    /** An old fault: these are only words. */
    @Test
    fun otherAddressesOpenNothing() {
        for (link in listOf("https://www.example.com", "http://example.com", "")) add(ElementTypes.LINK, "To \"$link\"", link)
        openArticle()
        forgetWhatWasOpened()
        for (link in listOf("https://www.example.com", "http://example.com", "")) {
            tap(place("To \"$link\""))
            assertNull(link, opened())
        }
    }

    /** An old fault too. */
    @Test
    fun aLinkOnAPhoneWithoutABrowserIsACrash() {
        add(ElementTypes.LINK, "Read more", "http://www.example.com/news")
        openArticle()
        shadowOf(activity.application).checkActivities(true)
        assertThrows(ActivityNotFoundException::class.java) { tap(place("http://www.example.com/news")) }
    }

    // The buttons

    private fun sent(what: String) = posts.filter { it.startsWith(what) }

    @Test
    fun fireLikesAndTakesItBack() {
        openArticle()
        tap(place("Fire"))
        assertEquals(listOf("""like {"user":"me","room":"post of Exams are near"}"""), sent("like"))
        assertEquals(top.toSet() - "2" + "3", words().toSet() - buttons.toSet())
        tap(place("Fire"))
        assertEquals(2, sent("like").size)
        assertTrue(isThere("2"))
    }

    /** Left of its number. */
    private fun iconOf(number: String) = place(number).run { centerY().let { y -> Rect(left - dp(28), y - dp(8), left - dp(4), y + dp(8)) } }

    @Test
    fun theFireAboveTheArticleDoesTheSameAndChangesItsColor() {
        openArticle()
        fun colors() = iconOf(if (isThere("3")) "3" else "2").run { robot.draw().let { page -> (left..right).flatMap { x -> (top..bottom).map { page.getPixel(x, it) } } }.toSet() }
        val before = colors()
        tap(iconOf("2"))
        assertEquals(1, sent("like").size)
        assertTrue(isThere("3"))
        assertFalse(before == colors())
    }

    @Test
    fun bothCommentButtonsOpenThePostWithItsComments() {
        openArticle()
        for (button in listOf(place("Comment"), iconOf("1"))) {
            tap(button)
            assertSame(FeedDetailPage::class.java, shown()!!.javaClass)
            back()
            assertSame(ArticleFragment::class.java, shown()!!.javaClass)
        }
    }

    /** It never did anything. */
    @Test
    fun shareDoesNothing() {
        openArticle()
        forgetWhatWasOpened()
        tap(place("Share"))
        assertSame(ArticleFragment::class.java, shown()!!.javaClass)
        assertNull(opened())
        assertNull(robot.toast())
    }

    @Test
    fun theButtonsStayWhileTheArticleScrolls() {
        addWords(30)
        openArticle()
        val place = place("Fire")
        drag(-dp(600))
        assertEquals(place, place("Fire"))
        assertFalse(isThere("Author"))
    }

    @Test
    fun theEndOfTheArticleIsAboveTheButtons() {
        addWords(12)
        add(ElementTypes.PARAGRAPH, "The end")
        openArticle()
        repeat(8) { drag(-dp(600)) }
        assertTrue(place("The end").bottom <= place("Fire").top)
    }

    // Opening and coming back

    @Test
    fun theArrowLeadsBack() {
        openArticle()
        tap(menu())
        assertSame(GlobalFragment::class.java, shown()!!.javaClass)
    }

    @Test
    fun openingCountsOnce() {
        openArticle()
        assertEquals(1, sent("impressions").size)
        tap(place("Comment"))
        val withThePost = sent("impressions").size // it counts on its own
        back()
        assertEquals(withThePost, sent("impressions").size)
    }

    @Test
    fun comingBackFromTheCommentsKeepsThePlaceAndTheNumbers() {
        addWords(30)
        openArticle()
        tap(place("Fire"))
        drag(-dp(600))
        val before = words()
        tap(place("Comment"))
        back()
        assertEquals(before, words())
        repeat(3) { drag(dp(600)) }
        assertTrue(isThere("3"))
    }

    @Test
    fun oneThatIsOpenedByItsIdLoadsFirst() {
        val answer = CountDownLatch(1)
        waits["articles/some"] = answer
        bodies["articles/some"] = json().toString()
        openById()
        assertEquals(buttons, words())
        for (button in listOf("Fire", "Comment")) robot.tap(place(button))
        robot.settle()
        assertEquals("nothing to like yet", emptyList<String>(), posts)
        answer.countDown()
        settle()
        assertEquals((top + buttons).sorted(), words().sorted())
        assertEquals(1, sent("impressions").size)
    }

    @Test
    fun oneThatDoesNotLoadIsAnError() {
        for ((code, body) in listOf(0 to "", 500 to "", 200 to "{}")) {
            codes["articles/some"] = code
            bodies["articles/some"] = body
            openById()
            settle()
            assertEquals("$code", activity.getString(R.string.error_communicating_server), robot.toast())
            assertEquals("$code", buttons, words())
            robot.close()
        }
    }

    private companion object {
        const val DATE = "Nov 28, 2026"
    }
}
