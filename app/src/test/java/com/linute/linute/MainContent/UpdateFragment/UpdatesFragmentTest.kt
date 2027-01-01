package com.linute.linute.MainContent.UpdateFragment

import android.content.Intent
import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import io.socket.emitter.Emitter
import java.util.concurrent.CountDownLatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers

/** The Updates screen: what it lists, what a tap does, and what counts as read. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w392dp-h1600dp")
class UpdatesFragmentTest : UpdatesTest() {

    // What it lists

    @Test
    fun unreadEntriesAreRecentAndReadOnesOlderTheNewestFirst() {
        entries += listOf(entry("a", isRead = true), entry("b"), entry("c", isRead = true), entry("d"))
        open()
        assertEquals(listOf("RECENT", "Name d", "Name b", "OLDER", "Name c", "Name a"), rows())
    }

    @Test
    fun readEntriesAloneAreOlder() {
        entries += entry("a", isRead = true)
        open()
        assertEquals(listOf("OLDER", "Name a"), rows())
    }

    @Test
    fun withoutEntriesItSaysSo() {
        open()
        assertEquals(emptyList<String>(), rows())
        assertTrue(isEmptyPage())
    }

    @Test
    fun theNextPageIsAddedToBothLists() {
        entries += listOf(entry("a", isRead = true), entry("b"), entry("c", isRead = true), entry("d"))
        firstPageAt = 2
        open()
        assertEquals(listOf("RECENT", "Name d", "Name b", "OLDER", "Name c", "Name a"), rows())
        assertEquals(2, requests.count { it == "GET activities" })
    }

    @Test
    fun anEntryThatArrivesIsOnTop() {
        entries += entry("a")
        open()
        arrive(entry("b"))
        assertEquals(listOf("RECENT", "Name b", "Name a"), rows())
        assertEquals(1, requests.count { it == "GET activities" })
    }

    @Test
    fun withoutAConnectionItSaysSo() {
        code = 0
        open()
        assertEquals(emptyList<String>(), rows())
        assertEquals(activity.getString(R.string.bad_connection_text), ShadowToast.getTextOfLatestToast())
    }

    // What a tap does

    @Test
    fun aTapOpensThePost() {
        entries += entry("a")
        open()
        tap(row("Name a"))
        assertTrue(shown() is FeedDetailPage)
        assertEquals(listOf("viewed a"), events.filter { it.startsWith("viewed") })
    }

    @Test
    fun aTapOnThePictureOpensThePost() {
        entries += entry("a")
        open()
        tap(picture("Name a"))
        assertTrue(shown() is FeedDetailPage)
    }

    @Test
    fun aTapOnAFollowerOpensTheProfile() {
        entries += entry("a", "follower")
        open()
        tap(row("Name a"))
        assertTrue(shown() is TaptUserProfileFragment)
        assertEquals(listOf("viewed a"), events.filter { it.startsWith("viewed") })
    }

    @Test
    fun aTapOnTheNameOpensTheProfile() {
        entries += entry("a")
        open()
        tap(name("Name a"))
        assertTrue(shown() is TaptUserProfileFragment)
    }

    @Test
    fun aTapOnAnAnonymousNameDoesNothing() {
        entries += entry("a").put("privacy", 1)
        open()
        tap(name("Anonymous"))
        assertTrue(shown() is UpdatesFragment)
    }

    /** They joined, and there is nothing to open. */
    @Test
    fun aTapOnAFriendWhoJoinedStaysHere() {
        entries += entry("a", "friend joined")
        open()
        tap(row("Name a"))
        assertTrue(shown() is UpdatesFragment)
    }

    // What counts as read

    @Test
    fun openingTheScreenMarksNothing() {
        entries += listOf(entry("a"), entry("b", isRead = true), entry("c"), entry("d"))
        firstPageAt = 2
        counter.setNumOfNewActivities(3)
        open()
        assertEquals(listOf("Name d", "Name c", "Name a"), unread())
        assertEquals(emptyList<String>(), marked())
        assertEquals("the number stays until the server says another", 3, counter.numOfNewActivities)
        assertTrue("badge" in events)

        arrive(entry("e"))
        assertEquals(listOf("Name e", "Name d", "Name c", "Name a"), unread())
        assertEquals(emptyList<String>(), marked())
    }

    @Test
    fun openingAnEntryMarksOnlyThatOne() {
        entries += listOf(entry("a"), entry("b"))
        open()
        events.clear()
        tap(row("Name b"))
        assertEquals(listOf("POST activities/b/read"), marked())
        assertEquals("asks for the new number", listOf("viewed b", "badge"), events)

        back()
        assertEquals(listOf("RECENT", "Name b", "Name a"), rows())
        assertEquals(listOf("Name a"), unread())
        tap(row("Name b"))
        assertEquals("only once", 1, marked().size)
    }

    @Test
    fun anyTapThatLeadsSomewhereMarksIt() {
        entries += listOf(entry("a"), entry("b"), entry("c", "follower"), entry("d", "friend joined"), entry("e", "follower"))
        open()
        for (place in listOf({ picture("Name a") }, { name("Name b") }, { row("Name c") }, { row("Name d") })) {
            tap(place())
            if (shown() !is UpdatesFragment) back()
        }
        // To follow them back
        tap(picture("Name e"))
        assertEquals(listOf("a", "b", "c", "d", "e").map { "POST activities/$it/read" }, marked())
        assertEquals(emptyList<String>(), unread())
    }

    @Test
    fun aTapOnAnAnonymousNameMarksNothing() {
        entries += entry("a").put("privacy", 1)
        open()
        tap(name("Anonymous"))
        assertEquals(emptyList<String>(), marked())
    }

    /** The server does so when a post is opened. */
    @Test
    fun openingAPostAlsoMarksTheOthersAboutIt() {
        entries += listOf(
            entry("a", post = "p"), entry("b", "commented status", post = "p"),
            entry("c", "friend posted status", post = "p"), entry("d", "friend posted photo", post = "p"),
            entry("e", "friend posted video", post = "p"), entry("f", "friend posted status", post = "q"), entry("g"),
        )
        open()
        tap(row("Name a"))
        back()
        assertEquals(listOf("Name g", "Name f"), unread())
        assertEquals(1, marked().size)
    }

    @Test
    fun openingThatAFriendPostedAlsoMarksTheOthersAboutThePost() {
        entries += listOf(entry("a", "friend posted photo", post = "p"), entry("b", "liked photo", post = "p"), entry("c"))
        open()
        tap(row("Name a"))
        back()
        assertEquals(listOf("Name c"), unread())
    }

    @Test
    fun aDeletedEntryCountsAsRead() {
        entries += entry("a", "friend joined")
        open()
        code = 404
        tap(row("Name a"))
        assertEquals(emptyList<String>(), unread())
    }

    @Test
    fun whenItFailsTheEntryStaysUnreadAndCanBeOpenedAgain() {
        entries += entry("a", "friend joined")
        open()
        for (failure in listOf(0, 500)) {
            code = failure
            tap(row("Name a"))
            assertEquals(listOf("Name a"), unread())
        }
        code = 200
        tap(row("Name a"))
        assertEquals(emptyList<String>(), unread())
        assertEquals(3, marked().size)
    }

    @Test
    fun theAnswerCanArriveAfterTheScreenIsGone() {
        entries += entry("a")
        open()
        val late = CountDownLatch(1)
        wait = late
        tap(row("Name a"))
        shadowOf(Looper.getMainLooper()).idle()
        activity.finish()
        shadowOf(Looper.getMainLooper()).idle()
        late.countDown()
        settle()
        assertEquals(1, marked().size)
    }

    @Test
    fun theFollowBackButtonStaysAwayWhileTheServerAnswers() {
        entries += entry("a", "follower")
        open()
        val late = CountDownLatch(1)
        followWait = late
        robot.tap(picture("Name a"))
        robot.waitFor { unread().isEmpty() }
        assertFalse("the list was drawn again", canFollowBack("Name a"))
        late.countDown()
        settle()
        assertFalse(canFollowBack("Name a"))
        assertEquals(1, follows.get())
    }

    @Test
    fun theFollowBackButtonComesBackWhenItFails() {
        entries += entry("a", "follower")
        open()
        followCode = 500
        tap(picture("Name a"))
        assertTrue(canFollowBack("Name a"))
        followCode = 200
        tap(picture("Name a"))
        assertFalse(canFollowBack("Name a"))
        assertEquals(2, follows.get())
    }

    // Opened from the banner or from a push

    @Test
    fun aPostOpenedFromItsBannerIsRead() {
        entries += entry("a")
        open()
        arrive(entry("b"))
        tapBanner()
        assertTrue(shown() is FeedDetailPage)
        assertEquals(listOf("POST activities/b/read"), marked())
        back()
        assertEquals(listOf("RECENT", "Name b", "Name a"), rows())
        assertEquals(listOf("Name a"), unread())
        assertEquals("the list kept its place", 1, requests.count { it == "GET activities" })
    }

    @Test
    fun aFollowerOpenedFromTheBannerIsRead() {
        open()
        arrive(entry("b", "follower"))
        tapBanner()
        assertTrue(shown() is TaptUserProfileFragment)
        assertEquals(listOf("POST activities/b/read"), marked())
        back()
        assertEquals(emptyList<String>(), unread())
    }

    /** Then the list is loaded on the way back. */
    @Test
    fun theBannerWorksBeforeUpdatesWasOpen() {
        start()
        arrive(entry("b", "follower"))
        entries += entry("b", "follower", isRead = true)
        tapBanner()
        assertEquals(listOf("POST activities/b/read"), marked())
        back()
        assertEquals(listOf("OLDER", "Name b"), rows())
    }

    /** The server marks the entries of the post. A push doesn't say which entry it is about. */
    @Test
    fun afterAPushTheListIsLoadedAgain() {
        entries += entry("a", post = "p")
        open()
        push(Intent().putExtra("NOTIFICATION", LinuteConstants.FEED_DETAIL).putExtra("event", "p"))
        assertTrue(shown() is FeedDetailPage)
        entries[0].put("isRead", true)
        entries += entry("b", "follower")
        back()
        assertEquals(listOf("RECENT", "Name b", "OLDER", "Name a"), rows())

        push(Intent().putExtra("NOTIFICATION", LinuteConstants.PROFILE).putExtra("user", "them"))
        assertTrue(shown() is TaptUserProfileFragment)
        entries += entry("c")
        back()
        assertEquals(listOf("Name c", "Name b"), unread())
        assertEquals(emptyList<String>(), marked())
    }

    // Mark all as read

    @Test
    fun markAllMarksAll() {
        entries += listOf(entry("a", isRead = true), entry("b"), entry("c"))
        open()
        events.clear()
        tap(markAll()!!)
        assertEquals(listOf("POST activities/read"), marked())
        assertEquals(emptyList<String>(), unread())
        assertEquals(listOf("RECENT", "Name c", "Name b", "OLDER", "Name a"), rows())
        assertEquals(listOf("badge"), events)
        assertEquals(null, markAll())
    }

    @Test
    fun whenMarkAllFailsAllStaysUnreadAndItSaysSo() {
        entries += listOf(entry("a"), entry("b"))
        open()
        for ((failure, text) in listOf(0 to R.string.bad_connection_text, 500 to R.string.error_communicating_server)) {
            code = failure
            tap(markAll()!!)
            assertEquals(listOf("Name b", "Name a"), unread())
            assertEquals(activity.getString(text), ShadowToast.getTextOfLatestToast())
        }
    }

    @Test
    fun oneThatArrivesDuringMarkAllStaysUnread() {
        entries += entry("a")
        open()
        val late = CountDownLatch(1)
        wait = late
        repeat(2) { robot.tap(markAll()!!) }
        ReflectionHelpers.getField<Emitter.Listener>(activity, "newActivity").call(entry("b").toString())
        shadowOf(Looper.getMainLooper()).idle()
        late.countDown()
        settle()
        assertEquals(listOf("Name b"), unread())
        assertEquals("one request for two taps", 1, marked().size)
    }

    /** They can be on a page that isn't loaded, or about a post that is hidden now. */
    @Test
    fun markAllIsThereWhileTheServerCountsSome() {
        entries += entry("a", isRead = true)
        open()
        assertEquals(null, markAll())
        badge(2)
        assertNotNull(markAll())
        badge(0)
        assertEquals(null, markAll())
    }

    // The number on the bell

    @Test
    fun theNumberIsWhatTheServerCounts() {
        entries += entry("a", isRead = true)
        open()
        badge(3)
        assertEquals(3, counter.numOfNewActivities)
        assertTrue(counter.updatesNeedsRefreshing())
    }

    @Test
    fun anEntryThatArrivesCounts() {
        open()
        val before = counter.numOfNewActivities
        arrive(entry("a"))
        assertEquals(before + 1, counter.numOfNewActivities)
    }

    @Test
    fun theOtherScreensHearWhenNoneIsLeft() {
        open()
        val heard = NotificationEventBus.getInstance().observable.test()
        badge(2)
        badge(0)
        assertEquals(listOf(true, false), heard.values().map { it.hasNotification() })
        assertEquals(0, counter.numOfNewActivities)
        heard.dispose()
    }

    @Test
    fun comingBackFromAnEntryKeepsTheListUnlessThereIsMore() {
        entries += listOf(entry("a"), entry("b"))
        open()
        badge(2)
        tap(row("Name b"))
        badge(1)
        back()
        assertEquals(1, requests.count { it == "GET activities" })

        tap(row("Name a"))
        badge(5)
        back()
        assertEquals(2, requests.count { it == "GET activities" })
    }

    @Test
    fun comingBackToTheAppKeepsTheListUnlessThereIsMore() {
        entries += listOf(entry("a"), entry("b"))
        open()
        badge(2)
        repeat(2) { leaveTheAppAndReturn(2) }
        tap(bar())
        assertEquals(1, requests.count { it == "GET activities" })

        entries += entry("c")
        leaveTheAppAndReturn(3)
        assertEquals(2, requests.count { it == "GET activities" })
        assertEquals(listOf("Name c", "Name b", "Name a"), unread())
    }

    /** One is opened and another one arrives, so the number is the same as before. */
    @Test
    fun anEntryThatWasMissedIsLoaded() {
        entries += listOf(entry("a"), entry("b"))
        open()
        badge(2)
        tap(row("Name b"))
        badge(1)
        entries[1].put("isRead", true)
        entries += entry("c")
        leaveTheAppAndReturn(2)
        back()
        assertEquals(listOf("RECENT", "Name c", "Name a", "OLDER", "Name b"), rows())
    }

    /** The server counts a like of a comment and that a friend posted like the others. */
    @Test
    fun anEntryThatWasMissedIsLoadedAfterAnyKind() {
        for (kind in listOf("liked comment", "friend posted status")) {
            entries.clear()
            requests.clear()
            entries += listOf(entry("a"), entry("b", kind))
            open()
            badge(2)
            tap(row("Name b"))
            badge(1)
            back()
            assertEquals(kind, 1, requests.count { it == "GET activities" })
            assertEquals(kind, listOf("Name a"), unread())

            entries[1].put("isRead", true)
            entries += entry("c")
            leaveTheAppAndReturn(2)
            assertEquals(kind, listOf("RECENT", "Name c", "Name a", "OLDER", "Name b"), rows())
            robot.close()
        }
    }

    @Test
    fun openingTheScreenAgainLoadsWhatWasReadElsewhere() {
        entries += entry("a")
        open()
        badge(1)
        back()
        entries[0].put("isRead", true)
        badge(0)
        activity.addActivityFragment()
        settle()
        assertEquals(listOf("OLDER", "Name a"), rows())
    }
}
