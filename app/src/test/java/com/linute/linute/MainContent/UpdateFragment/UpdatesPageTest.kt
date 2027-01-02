package com.linute.linute.MainContent.UpdateFragment

import android.graphics.Color
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.MainContent.Chat.RoomsActivityFragment
import com.linute.linute.MainContent.FindFriends.FindFriendsChoiceFragment
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** The Updates screen on a phone: how it looks, loads more, is pulled down and scrolled. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class UpdatesPageTest : UpdatesTest() {

    private val kinds = mapOf(
        "liked status" to "fire", "liked photo" to "fire", "liked video" to "fire", "liked comment" to "fire",
        "commented status" to "comment", "commented photo" to "comment", "commented video" to "comment",
        "mentioned" to "comment",
        "friend posted status" to "comment", "friend posted photo" to "comment", "friend posted video" to "comment",
        "also commented status" to "comment", "also commented photo" to "comment", "also commented video" to "comment",
        "follower" to "person", "friend joined" to "person", "something new" to "person",
    )

    /** The server has 50 on a page, and sends the oldest first. */
    private fun fill(count: Int) {
        entries += (1..count).map { entry("$it", isRead = true) }
        firstPageAt = maxOf(0, count - 50)
    }

    private fun lists() = requests.count { it == "GET activities" }

    private fun toTheEnd() = repeat(3) { scroll(99_999) }

    private fun drag(down: Int, ms: Int = 160) = robot.screen().run { robot.swipe(centerX(), centerY(), centerX(), centerY() + down, ms) }

    private fun pull() {
        drag(dp(300))
        settle()
    }

    // Every kind of entry

    @Test
    @Config(qualifiers = "w393dp-h2000dp-port-xhdpi")
    fun everyKindHasItsWordsAndPictures() {
        kinds.keys.forEach { entries += entry(it, it) }
        open()
        assertEquals(listOf("RECENT") + kinds.keys.reversed().map { "Name $it" }, rows())
        for ((kind, icon) in kinds) {
            val line = line("Name $kind")
            assertEquals(" did $kind", line.words)
            assertEquals(kind, icon, iconOf(line.name))
            val picture = when (kind) {
                "follower", "friend joined" -> "follow back"
                "something new" -> "FFD3D6DB" // an empty place
                else -> "quote"
            }
            assertEquals(kind, picture, pictureOf(line.name))
        }
    }

    @Test
    fun itShowsWhatWasPosted() {
        pictures.colors["posted.jpg"] = Color.GREEN
        pictures.colors["max.jpg"] = Color.RED
        entries += entry("a", "liked photo").apply {
            getJSONObject("user").put("profileImage", "max.jpg")
            getJSONObject("event").put("type", 1).put("images", JSONArray().put("posted.jpg"))
        }
        open()
        robot.waitFor { pictureOf("Name a") == "FF00FF00" }
        robot.waitFor { face("Name a").run { robot.color(centerX(), centerY()) } == "FFFF0000" }
        assertEquals("fire", iconOf("Name a"))
    }

    @Test
    fun aFollowerWhoIsFollowedHasNoButton() {
        entries += entry("a", "follower").put("friend", JSONObject().put("followedBack", true))
        entries += entry("b", "friend joined").apply { remove("friend") }
        open()
        assertEquals("nothing", pictureOf("Name a"))
        assertEquals("nothing", pictureOf("Name b"))
        tap(picture("Name a"))
        assertTrue("it belongs to the row", shown() is TaptUserProfileFragment)
        assertEquals(0, follows.get())
    }

    @Test
    @Config(qualifiers = "w393dp-h2000dp-port-xhdpi")
    fun anAnonymousEntryNeverShowsAName() {
        pictures.colors["mask.png"] = Color.BLUE
        for (kind in kinds.keys - setOf("follower", "friend joined")) {
            entries += entry(kind, kind).put("privacy", 1).apply { getJSONObject("user").put("profileImage", "max.jpg") }
        }
        entries.last().put("anonymousImage", "mask.png")
        open()
        assertEquals(listOf("RECENT") + List(entries.size) { "Anonymous" }, rows())
        assertEquals(emptyList<String>(), allWords().filter { "Name" in it })
        assertEquals(emptyList<String>(), pictures.asked.filter { it.endsWith("max.jpg") })
        robot.waitFor { face("Anonymous").run { robot.color(centerX(), centerY()) } == "FF0000FF" }
        assertTrue(pictures.asked.any { it.endsWith("profiles/anonymous/mask.png") })

        tap(face("Anonymous"))
        tap(name("Anonymous"))
        assertTrue(shown() is UpdatesFragment)
        assertEquals(emptyList<String>(), marked())
    }

    @Test
    fun aTapOnTheFaceOpensTheProfile() {
        entries += entry("a")
        open()
        tap(face("Name a"))
        assertEquals("Name a", (shown() as TaptUserProfileFragment).requireArguments().getString("NAME"))
        assertEquals(listOf("POST activities/a/read"), marked())
    }

    // The look

    @Test
    fun everythingHasItsPlace() {
        entries += listOf(entry("a", isRead = true), entry("b"))
        open()
        val density = activity.resources.displayMetrics.density
        fun inDp(line: Line) = line.run { listOf(place.left, place.top, place.right, place.height(), namePlace.left, namePlace.top - place.top) }.map { (it / density).toInt() }
        assertTrue("Updates" in allWords())
        assertEquals(listOf(0, 0, 392, 56), bar().run { listOf(left, top, right, height()) }.map { (it / density).toInt() })
        assertEquals(listOf(listOf(0, 56, 392, 50, 16, 17), listOf(0, 106, 392, 74, 72, 16)), lines().take(2).map(::inDp))
        assertEquals(Utils.getTimeAgoString(Utils.getTimeFromString("2026-11-28T12:00:00.000Z")), line("Name a").time)
        // Blue behind what is unread, and a dot beside it
        val unread = row("Name b")
        val read = row("Name a")
        assertEquals("FFEFF9FB", robot.color(unread.left + 1, unread.top + 1))
        assertEquals("FFFFFFFF", robot.color(read.left + 1, read.top + 1))
        assertEquals("FF4F80B4", robot.color(dp(8), unread.centerY()))
        assertEquals("FFFFFFFF", robot.color(dp(8), read.centerY()))
    }

    @Test
    fun longWordsAreCut() {
        entries += entry("a").put("text", "did this. ".repeat(60))
        entries += entry("b")
        open()
        val lines = (row("Name a").height() - row("Name b").height()) / (activity.resources.displayMetrics.density * 14)
        assertEquals("three lines, not one", 2, lines.toInt())
    }

    @Test
    fun aLongNameLeavesRoomForTheTime() {
        openWithALongName("Bartholomew Montgomery-Featherstonehaugh")
        assertEquals(endOfTheLine(SHORT), endOfTheLine(LONG))
    }

    @Test
    fun withTheLargestFontItDoesToo() {
        RuntimeEnvironment.setQualifiers("w320dp-h640dp-port-night-hdpi")
        RuntimeEnvironment.setFontScale(2f)
        openWithALongName("Maximiliana Montgomery")
        assertEquals(endOfTheLine(SHORT), endOfTheLine(LONG))
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-w393dp-h851dp-port-440dpi")
    fun inArabicItDoesSoOnTheOtherSide() {
        openWithALongName("Bartholomew Montgomery-Featherstonehaugh")
        assertEquals(endOfTheLine(SHORT), endOfTheLine(LONG))
    }

    /** Both are from the same time. */
    private fun openWithALongName(name: String) {
        entries += entry(SHORT, isRead = true)
        entries += entry(LONG, isRead = true).apply { getJSONObject("user").put("fullName", name) }
        longName = name
        open()
    }

    private var longName = ""

    private fun lineOf(id: String) = line(if (id == LONG) longName else "Name $id")

    /** From where the time of the short name begins up to the picture, on the line of the name. */
    private fun endOfTheLine(id: String): List<Int> {
        val isLtr = activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_LTR
        val screen = robot.draw()
        val short = lineOf(SHORT)
        val end = if (isLtr) short.place.right - dp(72) else short.place.left + dp(72)
        val afterTheName = if (isLtr) short.namePlace.right until end else short.namePlace.left - 1 downTo end
        val paper = screen.getPixel(short.place.left + 1, short.place.top + 1)
        val isInk = { x: Int -> (short.namePlace.top until short.namePlace.bottom).any { screen.getPixel(x, it) != paper } }
        val start = afterTheName.first(isInk)
        val columns = if (isLtr) start until end else end..start
        val top = lineOf(id).namePlace.top
        return (0 until short.namePlace.height()).flatMap { y -> columns.map { screen.getPixel(it, top + y) } }
    }

    @Test
    fun itFitsALargeFontASmallPhoneAndTheDark() {
        entries += listOf(entry("a", isRead = true), entry("b"))
        RuntimeEnvironment.setQualifiers("w320dp-h480dp-port-night-hdpi")
        RuntimeEnvironment.setFontScale(2f)
        open()
        assertEquals(listOf("RECENT", "Name b", "OLDER", "Name a"), rows())
        assertEquals("it stays light", "FFFFFFFF", row("Name a").run { robot.color(left + 1, top + 1) })
        assertNotNull(markAll())
        assertTrue(markAll()!!.right <= row("RECENT").right)
        assertEquals("quote", pictureOf("Name b"))
    }

    // Loading more

    @Test
    fun moreLoadsAtTheEnd() {
        fill(120)
        open()
        assertEquals("Name 120", rows()[1])
        assertEquals(1, lists())
        assertFalse(hasSmallWheel())
        toTheEnd()
        assertEquals("Name 1", rows().last())
        assertEquals(3, lists())
        assertFalse("there is no more", hasSmallWheel())
        scroll(-200)
        toTheEnd()
        assertEquals(3, lists())
    }

    @Test
    fun theWheelTurnsWhileMoreLoads() {
        fill(60)
        open()
        val late = CountDownLatch(1)
        listWait = late
        scrollOnly(99_999)
        assertTrue(hasSmallWheel())
        assertEquals("Name 11", rows().last())
        late.countDown()
        settle()
        scroll(99_999)
        assertEquals("Name 1", rows().last())
    }

    @Test
    fun withoutAConnectionMoreLoadsTheNextTime() = failsToLoadMore(0, R.string.bad_connection_text)

    @Test
    fun afterHalfAnAnswerMoreLoadsTheNextTime() = failsToLoadMore(FakeServer.BREAKS_OFF, R.string.bad_connection_text)

    @Test
    fun afterAnErrorMoreLoadsTheNextTime() = failsToLoadMore(500, R.string.error_communicating_server)

    private fun failsToLoadMore(failure: Int, text: Int) {
        fill(60)
        open()
        code = failure
        toTheEnd()
        assertEquals(activity.getString(text), ShadowToast.getTextOfLatestToast())
        code = 200
        scroll(-3000)
        toTheEnd()
        assertEquals("Name 1", rows().last())
        assertFalse(hasSmallWheel())
    }

    /** What is unread goes to the other unread ones, above. */
    @Test
    fun moreGoesToBothParts() {
        fill(60)
        entries[9].put("isRead", false)
        entries[59].put("isRead", false)
        open()
        toTheEnd()
        scroll(-99_999)
        assertEquals(listOf("RECENT", "Name 60", "Name 10", "OLDER", "Name 59"), rows().take(5))
    }

    /** What is unread on an older page goes to the top. */
    @Test
    fun theListKeepsItsPlaceWhenMoreIsAddedAbove() {
        fill(60)
        entries[9].put("isRead", false)
        entries[59].put("isRead", false)
        open()
        val late = CountDownLatch(1)
        listWait = late
        scrollOnly(99_999)
        val before = rows().first()
        val place = row(before)
        late.countDown()
        settle()
        assertEquals(before, rows().first())
        assertEquals(place, row(before))
    }

    // Pulled down

    @Test
    fun pullingLoadsTheListAgain() {
        fill(3)
        open()
        entries += entry("new")
        pull()
        assertEquals(listOf("RECENT", "Name new", "OLDER", "Name 3", "Name 2", "Name 1"), rows())
        assertEquals(2, lists())
        assertFalse(isRefreshing())
    }

    @Test
    fun aPullOfNinetyIsEnough() {
        fill(3)
        open()
        drag(dp(80))
        settle()
        assertEquals(1, lists())
        drag(dp(90))
        settle()
        assertEquals(2, lists())
    }

    @Test
    fun theWheelStaysUntilTheListIsThere() {
        fill(3)
        open()
        val late = CountDownLatch(1)
        listWait = late
        drag(dp(300))
        assertTrue(isRefreshing())
        assertEquals(listOf("OLDER", "Name 3", "Name 2", "Name 1"), rows())
        drag(dp(300))
        late.countDown()
        settle()
        assertFalse(isRefreshing())
        assertEquals(2, lists())
    }

    @Test
    fun aShortPullDoesNothing() {
        fill(3)
        open()
        drag(dp(60))
        settle()
        assertEquals(1, lists())
        assertFalse(isRefreshing())
    }

    @Test
    fun whenPullingFailsTheListStays() {
        fill(3)
        open()
        val lost = R.string.bad_connection_text
        for ((failure, text) in listOf(0 to lost, FakeServer.BREAKS_OFF to lost, 500 to R.string.error_communicating_server)) {
            code = failure
            pull()
            assertEquals(activity.getString(text), ShadowToast.getTextOfLatestToast())
            assertEquals(listOf("OLDER", "Name 3", "Name 2", "Name 1"), rows())
            assertFalse(isRefreshing())
        }
    }

    @Test
    fun theEmptyPageCanBePulledToo() {
        open()
        fill(1)
        pull()
        assertEquals(listOf("OLDER", "Name 1"), rows())
        assertFalse(isEmptyPage())
    }

    @Test
    fun pullingInTheMiddleOnlyScrolls() {
        fill(40)
        open()
        scroll(dp(1500))
        pull()
        assertEquals(1, lists())
        assertFalse(isRefreshing())
    }

    // Scrolled

    @Test
    fun theBarGoesAwayAndComesBack() {
        fill(40)
        open()
        assertEquals(0, bar().top)
        drag(-dp(300))
        assertEquals(-bar().height(), bar().top)
        drag(dp(100))
        assertEquals("before the top of the list", 0, bar().top)
        assertFalse("Name 40" in rows())
    }

    /** As slow as 40 pixels in a second, and still moving when it lifts. It needs the density of a real phone. */
    @Test
    @Config(qualifiers = "w392dp-h800dp-440dpi")
    fun aVerySlowFingerDoesNotLeaveTheBarHalfOpen() {
        fill(40)
        open()
        drag(-dp(25), ms = 1700)
        assertEquals("less than half away", 0, bar().top)
        drag(-dp(50), ms = 3400)
        assertEquals("more than half away", -bar().height(), bar().top)
        drag(dp(25), ms = 1700)
        assertEquals("less than half back", -bar().height(), bar().top)
        drag(dp(50), ms = 3400)
        assertEquals("more than half back", 0, bar().top)
    }

    @Test
    fun aShortListAndAnEmptyOneBringTheBarBackToo() {
        for (count in listOf(3, 0)) {
            entries.clear()
            fill(count)
            open()
            drag(-dp(200))
            assertEquals("$count", -bar().height(), bar().top)
            drag(dp(60))
            assertEquals("$count", 0, bar().top)
            assertFalse(isRefreshing())
            assertEquals("$count", 1, lists())
            robot.close()
            requests.clear()
        }
    }

    @Test
    fun aTapOnTheBarGoesToTheTop() {
        fill(40)
        open()
        scroll(dp(1500))
        assertFalse("Name 40" in rows())
        tap(bar())
        assertEquals(listOf("OLDER", "Name 40"), rows().take(2))
        assertEquals(1, lists())
    }

    @Test
    fun anEntryThatArrivesDoesNotMoveTheList() {
        fill(40)
        open()
        arrive(entry("new"))
        assertEquals(listOf("RECENT", "Name new", "OLDER", "Name 40"), rows().take(4))
        scroll(dp(1500))
        val before = rows()
        val place = row(before[3])
        arrive(entry("newer"))
        assertEquals(before, rows())
        assertEquals(place, row(before[3]))
        scroll(-99_999)
        assertEquals(listOf("RECENT", "Name newer", "Name new", "OLDER"), rows().take(4))
    }

    @Test
    fun thePlaceIsKeptWhileAPostIsOpen() {
        fill(40)
        open()
        scroll(dp(1500))
        val before = rows()
        val place = row(before[3])
        tap(place)
        assertFalse(shown() is UpdatesFragment)
        back()
        assertEquals(before, rows())
        assertEquals(place, row(before[3]))
    }

    @Test
    fun afterLeavingBeforeTheListIsThereItLoadsAgain() {
        entries += entry("a", isRead = true)
        leaveBeforeTheListIsThere().countDown()
        settle()
        activity.addActivityFragment()
        settle()
        assertEquals(2, lists())
        assertEquals(listOf("OLDER", "Name a"), rows())
        assertFalse(isEmptyPage())
        assertFalse(isRefreshing())
    }

    @Test
    fun withoutAConnectionItDoesNotSayThatThereAreNone() {
        entries += entry("a", isRead = true)
        leaveBeforeTheListIsThere().countDown()
        settle()
        code = 0
        activity.addActivityFragment()
        settle()
        assertEquals(activity.getString(R.string.bad_connection_text), ShadowToast.getTextOfLatestToast())
        assertFalse(isEmptyPage())
        assertFalse(isRefreshing())
        code = 200
        back()
        activity.addActivityFragment()
        settle()
        assertEquals(listOf("OLDER", "Name a"), rows())
    }

    @Test
    fun comingBackBeforeTheListIsThereWaitsForIt() {
        entries += entry("a", isRead = true)
        val late = leaveBeforeTheListIsThere()
        activity.addActivityFragment()
        robot.settle()
        assertFalse(isEmptyPage())
        assertTrue(isRefreshing())
        late.countDown()
        settle()
        assertFalse(isRefreshing())
        assertEquals(listOf("OLDER", "Name a"), rows())
        assertFalse(isEmptyPage())
        assertEquals(1, lists())
    }

    @Test
    fun withoutUpdatesItSaysSoAgainTheNextTime() {
        open()
        assertTrue(isEmptyPage())
        back()
        activity.addActivityFragment()
        settle()
        assertTrue(isEmptyPage())
        assertFalse(isRefreshing())
        assertEquals("it looks again, there may be some now", 2, lists())
    }

    /** The one that arrives is not the whole list. */
    @Test
    fun anEntryThatArrivesAfterLeavingEarlyIsNotAlone() {
        fill(1)
        leaveBeforeTheListIsThere().countDown()
        settle()
        val new = entry("new")
        entries += new
        arrive(new)
        activity.addActivityFragment()
        settle()
        assertEquals(listOf("RECENT", "Name new", "OLDER", "Name 1"), rows())
        assertFalse(isRefreshing())
        assertEquals(2, lists())
    }

    @Test
    fun anEntryThatArrivesAfterALostConnectionBringsTheWholeList() {
        fill(120)
        code = 0
        open()
        assertEquals(1, lists())
        code = 200
        val new = entry("new")
        entries += new
        firstPageAt++
        arrive(new)
        assertEquals(listOf("RECENT", "Name new", "OLDER", "Name 120"), rows().take(4))
        assertEquals(2, lists())
        toTheEnd()
        assertEquals("Name 1", rows().last())
        assertEquals("the two older pages", 4, lists())
        assertEquals(listOf("new") + (120 downTo 1).map { "$it" }, all())
    }

    /** Or the older page and the new list would mix. */
    @Test
    fun comingBackDuringAPullNothingOlderLoadsBeforeTheAnswer() {
        fill(220)
        open()
        repeat(2) { scroll(99_999) }
        assertEquals(150, all().size)
        scroll(-99_999)
        val late = CountDownLatch(1)
        listWait = late
        drag(dp(300))
        assertTrue(isRefreshing())
        activity.onBackPressedDispatcher.onBackPressed()
        robot.settle()
        activity.addActivityFragment()
        robot.settle()
        val later = CountDownLatch(1)
        listWait = later
        scrollOnly(99_999)
        late.countDown()
        robot.waitFor { all().size == 50 }
        later.countDown()
        settle()
        assertFalse(isRefreshing())
        repeat(2) { toTheEnd() }
        assertEquals((220 downTo 1).map { "$it" }, all())
    }

    /** What is loaded, also what is not on the screen. */
    private fun all() = ReflectionHelpers.getField<UpdatesList>(shown(), "list").all.map { it.actionID }

    @Test
    fun theWheelEndsWhenThePageIsLeftWhileItTurns() = leftDuringAPull { activity.onBackPressedDispatcher.onBackPressed() }

    @Test
    fun theWheelEndsWhenAnotherPageIsOpenedWhileItTurns() =
        leftDuringAPull { activity.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false)) }

    private fun leftDuringAPull(leave: () -> Unit) {
        fill(3)
        open()
        val late = CountDownLatch(1)
        listWait = late
        drag(dp(300))
        assertTrue(isRefreshing())
        leave()
        robot.settle()
        assertFalse(shown() is UpdatesFragment)
        late.countDown()
        settle()
        if (shown() is FindFriendsChoiceFragment) back() else activity.addActivityFragment()
        settle()
        assertTrue(shown() is UpdatesFragment)
        assertFalse(isRefreshing())
        entries += entry("new")
        pull()
        assertEquals(listOf("RECENT", "Name new", "OLDER", "Name 3", "Name 2", "Name 1"), rows())
        assertFalse(isRefreshing())
    }

    /** The server answers once this is counted down. */
    private fun leaveBeforeTheListIsThere(): CountDownLatch {
        start()
        val late = CountDownLatch(1)
        listWait = late
        activity.addActivityFragment()
        robot.settle()
        activity.onBackPressedDispatcher.onBackPressed()
        robot.settle()
        return late
    }

    // Around the list

    @Test
    fun theArrowGoesBackToTheFeed() {
        open()
        activity.addFragmentToContainer(FindFriendsChoiceFragment.newInstance(false))
        settle()
        activity.addActivityFragment()
        settle()
        tap(backArrow())
        assertEquals(1, activity.supportFragmentManager.backStackEntryCount)
    }

    @Test
    fun theChatIconCountsMessagesAndOpensTheChats() {
        open()
        assertNull(messages())
        hear("badge", JSONObject().put("activities", 0).put("messages", 7).put("anonChats", 0))
        assertEquals("7", messages())
        hear("badge", JSONObject().put("activities", 0).put("messages", 100).put("anonChats", 0))
        assertEquals("+", messages())
        tap(chatIcon())
        assertTrue(shown() is RoomsActivityFragment)
        back()
        assertEquals("it is still there", "+", messages())
        hear("badge", JSONObject().put("activities", 0).put("messages", 0).put("anonChats", 0))
        assertNull(messages())
    }

    @Test
    fun theEmptyPageLeadsToFindFriends() {
        open()
        assertTrue(activity.getString(R.string.updates_no_updates) in allWords())
        tap(emptyButton())
        repeat(10) {
            ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
            robot.draw()
        }
        settle()
        assertTrue(shown() is FindFriendsChoiceFragment)
    }

    @Test
    fun theFirstEntryEndsTheEmptyPage() {
        open()
        assertTrue(isEmptyPage())
        arrive(entry("a"))
        assertFalse(isEmptyPage())
        assertEquals(listOf("RECENT", "Name a"), rows())
    }

    private companion object {
        const val SHORT = "a"
        const val LONG = "b"
    }
}
