package com.linute.linute.MainContent.DiscoverFragment

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.util.Base64
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bumptech.glide.Glide
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.FeedDetailFragment.ViewFullScreenFragment
import com.linute.linute.MainContent.Global.GlobalTest
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.RingProgressView
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.util.ReflectionHelpers
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/** The rows of the feed without a video: words, a picture, and a poll. In the real feed, with a pretend server. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class FeedRowsTest : GlobalTest() {

    // What the server has

    private fun words(id: String, title: String = "words of $id", likes: Int = 31, comments: Int = 42): JSONObject =
        JSONObject().put("id", id).put("type", Post.POST_TYPE_STATUS).put("images", JSONArray())
            .put("date", DATE).put("title", title).put("privacy", 0).put("isAnonymousCommentsDisabled", false)
            .put("owner", JSONObject().put("id", "jo").put("fullName", "Jo Doe").put("profileImage", "jo.jpg"))
            .put("college", JSONObject().put("name", "College")).put("anonymousImage", "mask.jpg")
            .put("numberOfLikes", likes).put("numberOfComments", comments).put("numberOfShares", 77).put("isLiked", false)

    private fun picture(id: String, width: Int = 300, height: Int = 200): JSONObject =
        words(id, title = "").put("type", Post.POST_TYPE_IMAGE).put("images", JSONArray().put("post.jpg"))
            .put("imageSizes", JSONObject().put("width", width).put("height", height))

    private fun poll(vararg votes: Int, vote: String? = null, comments: Int = 42): JSONObject {
        val options = votes.mapIndexed { i, count ->
            JSONObject().put("id", "option $i").put("text", "Choice $i").put("votes", count).put("color", COLORS[i])
        }
        return JSONObject().put("id", "poll").put("title", "Lunch?").put("description", "never shown").put("position", 0)
            .put("trends", JSONArray()).put("options", JSONArray(options)).put("isHidden", false).put("isMuted", false)
            .put("totalVotes", votes.sum()).put("vote", vote ?: JSONObject.NULL)
            .put("post", JSONObject().put("id", "post").put("isAnonymousCommentsDisabled", false).put("numberOfComments", comments))
    }

    /** @param events the first one is at the top */
    private fun feed(vararg events: JSONObject, poll: JSONObject? = null) {
        pictures.colors.putIfAbsent("jo.jpg", Color.BLUE)
        pictures.colors.putIfAbsent("mask.jpg", Color.GREEN)
        pictures.colors.putIfAbsent("post.jpg", Color.RED)
        bodies["events/discover"] = JSONObject().put("skip", 0).put("polls", JSONArray(listOfNotNull(poll)))
            .put("events", JSONArray(events.reversed())).toString()
        start()
    }

    // Where things are in a row

    /** Every row starts below a gap. The face is 8dp from its top. */
    private fun top(name: String = "Jo Doe") = place(name).centerY() - dp(28)

    private fun face(name: String = "Jo Doe") = top(name).let { Rect(dp(16), it + dp(8), dp(56), it + dp(48)) }

    private fun iconBefore(number: String) = place(number).run { Rect(left - dp(22), centerY() - dp(9), left - dp(4), centerY() + dp(9)) }

    private fun fire(number: String) = robot.icon(iconBefore(number), "on" to R.drawable.ic_fire, "off" to R.drawable.ic_fire_off, size = dp(18))

    private fun share(comments: String = "42") = place(comments).run { Rect(right + dp(32), centerY() - dp(9), right + dp(50), centerY() + dp(9)) }

    private fun dots(likes: String = "31") = place(likes).run { Rect(robot.screen().right - dp(50), centerY() - dp(17), robot.screen().right - dp(16), centerY() + dp(17)) }

    private fun color(place: Rect) = robot.color(place.centerX(), place.centerY())

    /** The picture of a post is as wide as the screen, between the line under the name and the buttons. Only of the first row. */
    private fun photo(height: Int) = (bar().bottom + dp(6) + dp(57)).let { Rect(0, it, robot.screen().right, it + height) }

    /** The darkest of the words, without the smooth edges. */
    private fun ink(place: Rect): Int = robot.draw().let { screen ->
        (place.top until place.bottom).flatMap { y -> (place.left until place.right).map { x -> screen.getPixel(x, y) } }
            .minBy { Color.red(it) + Color.green(it) + Color.blue(it) }
    }

    private fun assertInk(red: Int, green: Int, blue: Int, place: Rect) {
        val ink = ink(place)
        assertTrue("%08X".format(ink), abs(Color.red(ink) - red) < 12 && abs(Color.green(ink) - green) < 12 && abs(Color.blue(ink) - blue) < 12)
    }

    private fun assertNear(expected: Int, actual: Int) = assertTrue("$actual is not $expected", abs(expected - actual) <= 1)

    /** That page has no bar like the feed. */
    private fun onThePostPage(word: String) = with(robot) { views().filterIsInstance<TextView>().first { it.isShown && it.text.toString() == word }.place() }

    /** A double tap is counted with the real time. */
    private fun later() = Thread.sleep(310)

    private val time = Utils.getTimeAgoString(Utils.getDateFormat().parse(DATE)!!.time)

    // Words

    @Test
    fun aPostWithWords() {
        feed(words("one"))
        assertEquals(listOf("Jo Doe", time, "words of one", "31", "42", END), words())
        val page = robot.screen()
        assertNear(bar().bottom + dp(6), top())
        assertNear(dp(66), place("Jo Doe").left)
        assertNear(page.right - dp(16), place(time).right)
        assertNear(page.centerX(), place("words of one").centerX())
        assertNear(top() + dp(56 + 16), place("words of one").top)
        // The line over the buttons, which are as high as 48dp
        val line = place("words of one").bottom + dp(16)
        assertEquals("FFD3D6DB", robot.color(page.centerX(), line + dp(1) / 2))
        assertNear(line + dp(24), place("31").centerY())
        assertNear(line + dp(24), place("42").centerY())
        assertNear(dp(16 + 18 + 4), place("31").left)
        assertEquals("FFFFFFFF", robot.color(page.centerX(), line + dp(45)))
        assertInk(0x4F, 0x80, 0xB4, place("Jo Doe"))
        assertInk(0x80, 0x80, 0x80, place("words of one"))
        assertInk(0xBF, 0xBF, 0xBF, place(time))
        assertInk(0xBF, 0xBF, 0xBF, place("31"))
    }

    /** An old fault: the server sends how often a post was shared, and the row leaves it out. */
    @Test
    fun theNumberOfSharesIsNotShown() {
        feed(words("one"))
        assertFalse(isThere("77"))
        assertNotEquals(Color.WHITE, ink(share()))
        assertEquals("FFFFFFFF", robot.color(share().right + dp(10), share().centerY()))
    }

    @Test
    fun longWordsTakeMoreLines() {
        feed(words("one", "These are a lot of words. ".repeat(12).trim()))
        val words = place("These are a lot of words. ".repeat(12).trim())
        assertTrue(words.height() > dp(60))
        assertTrue(words.left >= dp(32) - 1 && words.right <= robot.screen().right - dp(32) + 1)
    }

    /** The time keeps its place. */
    @Test
    fun aLongNameHasOneLine() {
        val name = "Jo Bartholomew Alexander Montgomery of the Long Long Name"
        feed(words("one").apply { getJSONObject("owner").put("fullName", name) })
        assertTrue(place(name).height() < dp(30))
        assertTrue(place(name).right <= place(time).left)
        assertNear(robot.screen().right - dp(16), place(time).right)
    }

    @Test
    fun theFaceOfTheOwner() {
        feed(words("one"))
        robot.waitFor { color(face()) == "FF0000FF" }
        assertEquals("FFFFFFFF", robot.color(face().left + 2, face().top + 2)) // it is round
        assertTrue(pictures.asked.any { it.endsWith("profiles/original/jo.jpg") })
    }

    @Test
    fun aTapOnTheNameOrTheFaceOpensTheProfile() {
        feed(words("one"))
        tap(place("Jo Doe"))
        assertTrue(shown() is TaptUserProfileFragment)
        robot.back()
        tap(face())
        assertTrue(shown() is TaptUserProfileFragment)
    }

    @Test
    fun someoneAnonymousStaysThat() {
        feed(words("one").put("privacy", 1))
        assertFalse(isThere("Jo Doe"))
        robot.waitFor { color(face("Anonymous")) == "FF00FF00" }
        assertTrue(pictures.asked.any { it.endsWith("profiles/anonymous/mask.jpg") })
        assertFalse(pictures.asked.any { it.endsWith("jo.jpg") })
        tap(place("Anonymous"))
        tap(face("Anonymous"))
        assertTrue(shown() is DiscoverHolderFragment)
    }

    /** At the lower right corner of the face. */
    @Test
    fun aMarkWhenTheOwnerChangedWhoCanSeeThem() {
        fun mark(name: String) = color(face(name).run { Rect(right - dp(16), bottom - dp(16), right, bottom) })
        feed(words("one").put("isPrivacyChanged", true), words("two").apply { getJSONObject("owner").put("fullName", "Al") })
        robot.waitFor { color(face("Al")) == "FF0000FF" }
        assertEquals("FF0000FF", mark("Al"))
        assertNotEquals("FF0000FF", mark("Jo Doe"))
    }

    // Likes

    private fun likes() = posts.filter { it.startsWith("like") }.map { JSONObject(it.removePrefix("like ")) }

    @Test
    fun aLikeCountsAtOnce() {
        feed(words("one"))
        assertEquals("off", fire("31"))
        tap(iconBefore("31"))
        assertEquals("on", fire("32"))
        assertEquals("one", likes().single().getString("room"))
        assertEquals("me", likes().single().getString("user"))
        tap(place("32")) // the number belongs to it
        assertEquals("off", fire("31"))
        assertEquals(2, likes().size)
    }

    @Test
    fun whatILikeIsRed() {
        feed(words("one").put("isLiked", true))
        assertEquals("on", fire("31"))
        tap(iconBefore("31"))
        assertEquals("off", fire("30"))
    }

    /** An old fault: on words it also takes a like away. On a picture it doesn't. */
    @Test
    fun twoQuickTapsOnTheWordsChangeTheLike() {
        feed(words("one"))
        tap(place("words of one"))
        assertEquals("off", fire("31"))
        later()
        robot.taps(place("words of one"))
        assertEquals("on", fire("32"))
        later()
        robot.taps(place("words of one"))
        assertEquals("off", fire("31"))
    }

    /** They are as wide as the page to a finger. */
    @Test
    fun twoQuickTapsBesideTheWords() {
        feed(words("one"))
        robot.taps(place("words of one").run { Rect(dp(4), top, dp(20), bottom) })
        assertEquals("on", fire("32"))
    }

    /** An old fault: the third tap is a second double tap. */
    @Test
    fun threeQuickTapsTakeTheLikeAwayAgain() {
        feed(words("one"))
        robot.taps(place("words of one"), 3)
        assertEquals("off", fire("31"))
        assertEquals(2, likes().size)
    }

    /** The row and the page of the post have the same post. */
    @Test
    fun aLikeOnThePageOfThePostIsInTheFeed() {
        feed(words("one"))
        tap(iconBefore("42"))
        assertTrue(shown() is FeedDetailPage)
        robot.taps(onThePostPage("words of one"))
        assertEquals(1, likes().size)
        robot.back()
        assertEquals("on", fire("32"))
    }

    // Comments, and the other buttons

    @Test
    fun theCommentsOpenThePost() {
        feed(words("one"))
        robot.tap(place("42"))
        assertEquals("one", (shown() as FeedDetailPage).requireArguments().run { keySet().firstNotNullOf { @Suppress("DEPRECATION") (get(it) as? Post) } }.id)
    }

    @Test
    fun theIconIsPalerWithoutComments() {
        feed(words("one", comments = 0, likes = 5), words("two", likes = 6))
        assertInk(0x97, 0x97, 0x97, iconBefore("0"))
        val some = ink(iconBefore("42"))
        assertTrue("%08X".format(some), some != ink(iconBefore("0")))
    }

    @Test
    fun theThreeDotsOfferWhatICanDo() {
        feed(words("one"), words("mine", likes = 5).apply { getJSONObject("owner").put("id", "me") })
        fun offers(): List<String> = (ShadowDialog.getLatestDialog() as AlertDialog).run {
            (0 until listView.adapter.count).map { listView.adapter.getItem(it).toString() }.also { dismiss() }
        }
        assertEquals("dots", robot.icon(dots().apply { left += dp(8) }, "dots" to R.drawable.ic_hardware_keyboard_control, size = dp(18)))
        tap(dots())
        assertEquals(listOf("Report post", "Hide post", "Block User"), offers())
        tap(dots("5"))
        assertEquals(listOf("Delete post", "Make anonymous"), offers())
    }

    /** A ring instead of the icon, an X in it, and the icon again. */
    @Test
    fun aPictureThatCanNotBeShared() {
        feed(picture("one"))
        pictures.colors.clear()
        Glide.get(activity).clearMemory()
        fun look() = share().run { Bitmap.createBitmap(robot.draw(), left, top, width(), height()) }
        val icon = look()
        generateSequence { shadowOf(activity).nextStartedActivity }.count() // what the start opened
        robot.press(share(), 20)
        fun inTheRing() = with(robot) { views().filterIsInstance<RingProgressView>().firstOrNull { it.isShown } }
            ?.let { ReflectionHelpers.getField<String?>(it, "mText") }
        robot.waitFor { inTheRing() == "X" }
        assertFalse(look().sameAs(icon))
        robot.waitFor { look().sameAs(icon) }
        assertNull(shadowOf(activity).peekNextStartedActivity())
    }

    // A picture

    @Test
    fun aPostWithAPicture() {
        feed(picture("one"))
        assertEquals(listOf("Jo Doe", time, "31", "42", END), words())
        val photo = photo(robot.screen().right * 200 / 300)
        robot.waitFor { color(photo) == "FFFF0000" }
        assertEquals("FFD3D6DB", robot.color(photo.centerX(), photo.top - dp(1) / 2 - 1)) // a line under the name
        assertEquals("FFFF0000", robot.color(0, photo.top))
        assertEquals("FFFF0000", robot.color(photo.right - 1, photo.bottom - 1))
        assertEquals("FFD3D6DB", robot.color(photo.centerX(), photo.bottom + dp(1) / 2))
        assertNear(photo.bottom + dp(24), place("31").centerY())
    }

    /**
     * The tiny copy that comes with the post. An old fault: it should be dark while the picture loads, but
     * in a list that layer has no height.
     */
    @Test
    fun aPictureThatIsNotThere() {
        val tiny = ByteArrayOutputStream().also {
            Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.compress(Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        feed(picture("one").put("images", JSONArray().put("missing.jpg")).put("preloaders", JSONArray().put(Base64.encodeToString(tiny, Base64.DEFAULT))))
        val photo = photo(robot.screen().right * 200 / 300)
        assertEquals("FFFFFFFF", robot.color(photo.left + 5, photo.top + 5))
    }

    @Test
    fun aGrayPlaceUntilThePictureIsThere() {
        feed(picture("one").put("images", JSONArray().put("missing.jpg")))
        assertEquals("FFD3D6DB", photo(robot.screen().right * 200 / 300).run { robot.color(left + 5, top + 5) })
    }

    /** It never takes a like away. */
    @Test
    fun twoQuickTapsOnAPictureLikeIt() {
        feed(picture("one"))
        val photo = photo(dp(200))
        robot.taps(photo)
        assertEquals("on", fire("32"))
        robot.taps(photo)
        assertEquals("on", fire("32"))
        assertEquals(1, likes().size)
        robot.tap(photo)
        assertTrue(shown() is DiscoverHolderFragment)
    }

    @Test
    fun aLongPressOpensThePictureOnTheWholeScreen() {
        feed(picture("one"))
        fun whole() = activity.supportFragmentManager.findFragmentByTag("full_view_image_feed")
        robot.press(photo(dp(200)), 300)
        settle()
        assertNull(whole())
        robot.press(photo(dp(200)), 600)
        settle()
        assertTrue(whole() is ViewFullScreenFragment)
    }

    @Test
    fun aLongPressOnWordsDoesNothing() {
        feed(words("one"))
        robot.press(place("words of one"), 600)
        settle()
        assertNull(activity.supportFragmentManager.findFragmentByTag("full_view_image_feed"))
        assertTrue(shown() is DiscoverHolderFragment)
    }

    // A poll

    private fun box(word: String) = place(word).run { Rect(dp(4), centerY() - dp(16), robot.screen().right - dp(4), centerY() + dp(16)) }

    /** How far its color reaches, in hundredths of the box. Just under its upper edge, over the words. */
    private fun filled(word: String, color: String): Int {
        val box = box(word)
        val screen = robot.draw()
        val y = box.top + dp(4)
        return (box.left + dp(3) until box.right - dp(3)).count { "%06X".format(screen.getPixel(it, y) and 0xFFFFFF) == color }
            .let { Math.round((it + dp(3)) * 100f / box.width()) }
    }

    @Test
    fun aPollBeforeMyVote() {
        feed(words("one", likes = 5, comments = 6), poll = poll(3, 1))
        assertEquals(listOf("Lunch?", "Choice 0", "Choice 1", "4", "42"), words().take(5)) // always the first
        val page = robot.screen()
        assertNear(page.centerX(), place("Lunch?").centerX())
        assertNear(bar().bottom + dp(6 + 16), place("Lunch?").top)
        assertNear(page.centerX(), place("Choice 0").centerX())
        assertNear(place("Lunch?").bottom + dp(16 + 4 + 16), place("Choice 0").centerY())
        assertNear(dp(40), place("Choice 1").centerY() - place("Choice 0").centerY())
        assertInk(0x4F, 0x80, 0xB4, place("Lunch?"))
        assertInk(0x97, 0x97, 0x97, place("Choice 0"))
        assertEquals("FF979797", robot.color(page.centerX(), box("Choice 0").top + 2)) // its edge
        assertEquals(0, filled("Choice 0", COLORS[0]) / 2)
        val line = box("Choice 1").bottom + dp(4)
        assertEquals("FFD3D6DB", robot.color(page.centerX(), line + dp(1) / 2))
        assertNear(line + dp(24), place("4").centerY())
        assertEquals("people", robot.icon(iconBefore("4"), "people" to R.drawable.ic_team, size = dp(18)))
    }

    @Test
    fun aVoteCountsAtOnceAndOnlyOnce() {
        isConnected = true
        feed(poll = poll(3, 1))
        tap(place("Choice 1"))
        assertEquals(listOf("Lunch?", "Choice 0 (3)", "Choice 1 (2)", "5", "42"), words().take(5))
        val sent = JSONObject(polls.single().removePrefix("vote "))
        assertEquals("poll", sent.getString("poll"))
        assertEquals("option 1", sent.getString("vote"))
        assertNear(60, filled("Choice 0 (3)", COLORS[0]))
        assertNear(40, filled("Choice 1 (2)", COLORS[1]))
        assertInk(0x33, 0x33, 0x33, place("Choice 1 (2)"))
        tap(box("Choice 0 (3)"))
        assertEquals(1, polls.size)
        assertTrue(isThere("Choice 0 (3)"))
    }

    @Test
    fun withoutAConnectionThereIsNoVote() {
        feed(poll = poll(3, 1))
        tap(place("Choice 1"))
        assertTrue(polls.isEmpty())
        assertTrue(isThere("Choice 1"))
        assertEquals(activity.getString(R.string.bad_connection_text), robot.toast())
    }

    /** Mine is bold, so it is wider than the same words of another one. */
    @Test
    fun aPollAfterMyVote() {
        feed(poll = poll(1, 1, vote = "option 0"))
        assertEquals(listOf("Lunch?", "Choice 0 (1)", "Choice 1 (1)", "2", "42"), words().take(5))
        assertTrue(place("Choice 0 (1)").width() > place("Choice 1 (1)").width())
        assertNear(50, filled("Choice 0 (1)", COLORS[0]))
    }

    /** What TalkBack gets to know, in hundredths. */
    private fun shares(): List<Int> = with(robot) {
        views().filterIsInstance<ProgressBar>().filter { it.isShown && !it.isIndeterminate && it.width > 0 }.map { it.progress } +
            nodes().filter { it.layoutInfo.isPlaced }.mapNotNull { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) }
                .map { ((it.current - it.range.start) * 100 / (it.range.endInclusive - it.range.start)).roundToInt() }
    }

    @Test
    fun talkBackKnowsHowManyVotedForAChoice() {
        isConnected = true
        feed(poll = poll(3, 1))
        assertEquals(listOf(0, 0), shares())
        tap(place("Choice 1"))
        assertEquals(listOf(60, 40), shares())
    }

    @Test
    fun theCommentsOfAPoll() {
        feed(poll = poll(3, 1))
        tap(iconBefore("42"))
        assertTrue(shown() is FeedDetailPage)
        onThePostPage("Lunch?")
    }

    // The list

    /** A view counts for a post, not for a poll. */
    @Test
    fun whatIsSeenIsCounted() {
        feed(words("one"), poll = poll(3, 1))
        robot.waitFor { posts.any { it.startsWith("impressions") } }
        assertEquals(setOf("one"), posts.filter { it.startsWith("impressions") }.map { JSONObject(it.removePrefix("impressions ")).getJSONArray("events").getString(0) }.toSet())
    }

    private fun list() = with(robot) { views().filterIsInstance<RecyclerView>().first { it.isShown && it.width > 0 } }

    private fun wheels() = with(robot) { views(list()).count { it is ProgressBar && it.isShown } }

    /** Each has its own number of likes, and every third one its own picture. */
    private fun manyPosts() = (0 until 24).map {
        if (it % 3 != 1) return@map words("$it", likes = 100 + it)
        pictures.colors["photo$it.jpg"] = Color.rgb(255, it * 10, 0)
        picture("$it").put("numberOfLikes", 100 + it).put("images", JSONArray().put("photo$it.jpg"))
    }.toTypedArray()

    /** The rows are used again for other posts. */
    @Test
    fun everyRowHasItsOwnPost() {
        feed(*manyPosts())
        val seen = mutableSetOf<Int>()
        fun look() {
            val page = robot.screen()
            val screen = robot.draw()
            words().filter { it.length == 3 && it.startsWith("1") }.forEach { likes ->
                val post = likes.toInt() - 100
                val above = place(likes).centerY() - dp(24) - dp(20) // in the picture, or beside the words
                if (above < bar().bottom || above >= page.bottom) return@forEach
                val color = if (post % 3 == 1) Color.rgb(255, post * 10, 0) else Color.WHITE
                assertEquals("post $post", "%08X".format(color), "%08X".format(screen.getPixel(dp(8), above)))
                if (post % 3 != 1) assertTrue("post $post", abs(place("words of $post").centerY() - above) < dp(20))
                seen += post
            }
            assertEquals(0, wheels())
        }
        repeat(40) { look(); if (!isThere(END)) drag(-dp(300)) }
        assertTrue(isThere(END))
        assertEquals((0 until 24).toSet(), seen)
        repeat(40) { look(); if (!isThere("words of 0")) drag(dp(300)) }
        assertTrue(isThere("words of 0"))
    }

    /** In the first picture on the screen after a row was used again, before anything else can happen. */
    @Test
    fun aRowNeverShowsThePostBefore() {
        feed(*manyPosts())
        repeat(8) { time ->
            list().scrollBy(0, if (time < 4) dp(700) else -dp(700))
            val first = robot.draw()
            settle()
            val then = robot.draw()
            for (x in listOf(dp(8), dp(70), dp(85), first.width / 2)) for (y in bar().bottom until first.height - dp(90)) {
                val color = first.getPixel(x, y)
                // The place of a picture (and a face, which is left out) is gray until it is there, and a wheel turns in the middle
                val isLoading = then.getPixel(dp(8), y) != Color.WHITE && first.getPixel(dp(8), y) == 0xFFD3D6DB.toInt()
                if (!isLoading) assertEquals("time $time at $x, $y", "%08X".format(then.getPixel(x, y)), "%08X".format(color))
            }
        }
    }

    /** A tap right after that, too. */
    @Test
    fun aTapIsForThePostThatIsShown() {
        feed(*manyPosts())
        list().scrollBy(0, dp(1500))
        settle()
        val likes = words().first { it.length == 3 && place(it).centerY() in bar().bottom + dp(60)..robot.screen().bottom - dp(200) }
        val fire = iconBefore(likes)
        list().scrollBy(0, -dp(1500))
        settle()
        list().scrollBy(0, dp(1500))
        robot.press(fire, 1)
        settle()
        assertEquals("${likes.toInt() - 100}", likes().single().getString("room"))
        assertTrue(isThere("${likes.toInt() + 1}"))
    }

    /** The same address again, as after pulling down. */
    @Test
    fun aPictureThatIsThereGetsNoWheelAgain() {
        feed(picture("one"))
        val photo = photo(dp(200))
        robot.waitFor { color(photo) == "FFFF0000" && wheels() == 0 }
        repeat(3) {
            list().adapter!!.notifyDataSetChanged()
            settle()
            assertEquals(0, wheels())
            assertEquals("FFFF0000", color(photo))
        }
    }

    /** A like leaves the picture alone. */
    @Test
    fun aLikeDoesNotLoadThePictureAgain() {
        feed(picture("one"))
        robot.waitFor { color(photo(dp(200))) == "FFFF0000" }
        val asked = pictures.asked.size
        tap(iconBefore("31"))
        assertEquals("on", fire("32"))
        assertEquals(asked, pictures.asked.size)
        assertEquals(0, wheels())
    }

    @Test
    fun aFreshPostIsBelowThePoll() {
        feed(words("one"), poll = poll(3, 1))
        (shown() as DiscoverHolderFragment).addPostToFeed(Post(words("new", likes = 5)))
        settle()
        assertEquals(listOf("words of new", "words of one"), words().filter { it.startsWith("words") })
        assertTrue(place("Lunch?").top < place("words of new").top)
    }

    /** The buttons start at the left there too, and the name is on the right. */
    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun inArabic() {
        feed(words("one"))
        val page = robot.screen()
        assertNear(dp(16), place(time).left)
        assertNear(page.right - dp(56), place("Jo Doe").right)
        assertTrue(place("31").right < page.centerX())
        assertTrue(place("42").right < page.centerX())
    }

    @Test
    @Config(fontScale = 1.5f)
    fun aLargeFontDoesNotMakeTheButtonsHigher() {
        feed(words("one"))
        val line = place("words of one").bottom + dp(16)
        assertEquals("FFD3D6DB", robot.color(robot.screen().centerX(), line + dp(1) / 2))
        assertNear(line + dp(24), place("31").centerY())
    }

    private companion object {
        const val DATE = "2020-01-01T12:00:00.000Z"
        const val END = "That's all folks!"
        val COLORS = listOf("56BAC5", "F2A03D", "9B59B6")
    }
}
