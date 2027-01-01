package com.linute.linute.MainContent.UpdateFragment

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.emitter.Emitter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.net.URI
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The Updates screen: what it lists, what a tap does, and what counts as read. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w392dp-h1600dp")
class UpdatesFragmentTest {

    private val realClient = API_Methods.CLIENT
    private val realHost = API_Methods.HOST
    private val counter = NotificationsCounterSingleton.getInstance()

    /** What the server has, the oldest first. */
    private val entries = mutableListOf<JSONObject>()

    /** The first page starts here. Above 0 there is an older one. */
    private var firstPageAt = 0

    /** What the server answers. 0 is no connection. */
    @Volatile
    private var code = 200

    /** The next request that marks something is answered once this is open. */
    @Volatile
    private var wait: CountDownLatch? = null

    // The same for following back
    @Volatile
    private var followWait: CountDownLatch? = null
    private var followCode = 200
    private val follows = AtomicInteger()

    /** "POST activities/read", without the lists of the feed and so on. */
    private val requests = Collections.synchronizedList(mutableListOf<String>())

    /** "viewed [a]", in the order they were sent. */
    private val events = Collections.synchronizedList(mutableListOf<String>())

    private lateinit var controller: ActivityController<MainActivity>
    private lateinit var activity: MainActivity

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("isLoggedIn", true)
            .putString("userToken", "token").putString("userID", "me")
            .putString("collegeId", "college").putString("collegeName", "College").commit()
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ANDROID_ID, "device")
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        forgetTheLastTest()

        API_Methods.HOST = "tapt.test"
        API_Methods.CLIENT = OkHttpClient.Builder().addInterceptor { chain ->
            val url = chain.request().url
            val path = url.pathSegments.drop(1).filter { it.isNotEmpty() }.joinToString("/")
            val isUpdates = path.startsWith("activities")
            if (isUpdates) requests += "${chain.request().method} $path"
            if (path.endsWith("read")) wait?.await(10, TimeUnit.SECONDS)
            if (isUpdates && code == 0) throw IOException("no connection")
            if (path == "friends") {
                follows.incrementAndGet()
                followWait?.await(10, TimeUnit.SECONDS)
            }
            val body = if (path == "activities") page(url.queryParameter("skip")).toString() else "{}"
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (isUpdates) code else if (path == "friends") followCode else 500).message("")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()

        TaptSocket.initSocketConnection(context)
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket", object : Socket(Manager(URI("http://tapt.test")), "/", null) {
            override fun connect() = this
            override fun disconnect() = this
            override fun emit(event: String, vararg args: Any?): Emitter {
                val name = event.substringAfter(':')
                if (name.startsWith("activities:")) {
                    events += name.substringAfter(':') + " " + (args[0] as JSONObject).getJSONArray("activities").join(",").replace("\"", "")
                } else if (name == "badge") {
                    events += name
                }
                return this
            }
        })
    }

    @After
    fun tearDown() {
        API_Methods.CLIENT.dispatcher.executorService.shutdown()
        API_Methods.CLIENT = realClient
        API_Methods.HOST = realHost
        forgetTheLastTest()
    }

    /**
     * The screen, the counter and the line of banners live as long as the app. A banner that waits
     * behind one of the last test may never show, because nothing else holds on to it.
     */
    private fun forgetTheLastTest() {
        ReflectionHelpers.setStaticField(UpdatesFragment::class.java, "instance", null)
        ReflectionHelpers.setStaticField(Class.forName("com.linute.linute.UtilsAndHelpers.CustomSnackbarManager"), "sSnackbarManager", null)
        TaptSocket.clear()
        counter.setNumOfNewActivities(0)
        counter.setUpdatesNeedsRefreshing(false)
    }

    private fun page(skip: String?): JSONObject {
        val from = skip?.toInt() ?: firstPageAt
        val to = if (skip == null) entries.size else firstPageAt
        return JSONObject().put("skip", from).put("activities", JSONArray(entries.subList(from, to)))
    }

    private fun entry(id: String, action: String = "liked status", isRead: Boolean = false, post: String = "post of $id"): JSONObject {
        val jo = JSONObject().put("id", "them").put("fullName", "Name $id").put("profileImage", "")
        return JSONObject().put("id", id).put("action", action).put("text", "did $id").put("date", "2026-11-28T12:00:00.000Z")
            .put("isRead", isRead).put("isViewed", isRead).put("privacy", 0).put("anonymousImage", "").put("user", jo)
            .put("friend", JSONObject().put("followedBack", false))
            .put("event", JSONObject().put("id", post).put("type", 0).put("title", "Hello").put("date", "").put("privacy", 0)
                .put("isAnonymousCommentsDisabled", false).put("anonymousImage", "").put("images", JSONArray()).put("owner", jo))
    }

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
        assertTrue(activity.findViewById<View>(R.id.empty_view).isShown)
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
        row("Name a").performClick()
        settle()
        assertTrue(shown() is FeedDetailPage)
        assertEquals(listOf("viewed a"), events.filter { it.startsWith("viewed") })
    }

    @Test
    fun aTapOnThePictureOpensThePost() {
        entries += entry("a")
        open()
        row("Name a").findViewById<View>(R.id.updatesFragment_update_picture).performClick()
        settle()
        assertTrue(shown() is FeedDetailPage)
    }

    @Test
    fun aTapOnAFollowerOpensTheProfile() {
        entries += entry("a", "follower")
        open()
        row("Name a").performClick()
        settle()
        assertTrue(shown() is TaptUserProfileFragment)
        assertEquals(listOf("viewed a"), events.filter { it.startsWith("viewed") })
    }

    @Test
    fun aTapOnTheNameOpensTheProfile() {
        entries += entry("a")
        open()
        row("Name a").findViewById<View>(R.id.updatesFragment_name_text).performClick()
        settle()
        assertTrue(shown() is TaptUserProfileFragment)
    }

    @Test
    fun aTapOnAnAnonymousNameDoesNothing() {
        entries += entry("a").put("privacy", 1)
        open()
        row("Anonymous").findViewById<View>(R.id.updatesFragment_name_text).performClick()
        settle()
        assertTrue(shown() is UpdatesFragment)
    }

    /** They joined, and there is nothing to open. */
    @Test
    fun aTapOnAFriendWhoJoinedStaysHere() {
        entries += entry("a", "friend joined")
        open()
        row("Name a").performClick()
        settle()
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
        row("Name b").performClick()
        settle()
        assertEquals(listOf("POST activities/b/read"), marked())
        assertEquals("asks for the new number", listOf("viewed b", "badge"), events)

        back()
        assertEquals(listOf("RECENT", "Name b", "Name a"), rows())
        assertEquals(listOf("Name a"), unread())
        row("Name b").performClick()
        settle()
        assertEquals("only once", 1, marked().size)
    }

    @Test
    fun anyTapThatLeadsSomewhereMarksIt() {
        entries += listOf(entry("a"), entry("b"), entry("c", "follower"), entry("d", "friend joined"), entry("e", "follower"))
        open()
        for ((name, view) in listOf("a" to R.id.updatesFragment_update_picture, "b" to R.id.updatesFragment_name_text, "c" to null, "d" to null)) {
            val row = row("Name $name")
            (if (view == null) row else row.findViewById(view)).performClick()
            settle()
            if (shown() !is UpdatesFragment) back()
        }
        // To follow them back
        row("Name e").findViewById<View>(R.id.updatesFragment_update_picture).performClick()
        settle()
        assertEquals(listOf("a", "b", "c", "d", "e").map { "POST activities/$it/read" }, marked())
        assertEquals(emptyList<String>(), unread())
    }

    @Test
    fun aTapOnAnAnonymousNameMarksNothing() {
        entries += entry("a").put("privacy", 1)
        open()
        row("Anonymous").findViewById<View>(R.id.updatesFragment_name_text).performClick()
        settle()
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
        row("Name a").performClick()
        settle()
        back()
        assertEquals(listOf("Name g", "Name f"), unread())
        assertEquals(1, marked().size)
    }

    @Test
    fun openingThatAFriendPostedAlsoMarksTheOthersAboutThePost() {
        entries += listOf(entry("a", "friend posted photo", post = "p"), entry("b", "liked photo", post = "p"), entry("c"))
        open()
        row("Name a").performClick()
        settle()
        back()
        assertEquals(listOf("Name c"), unread())
    }

    @Test
    fun aDeletedEntryCountsAsRead() {
        entries += entry("a", "friend joined")
        open()
        code = 404
        row("Name a").performClick()
        settle()
        assertEquals(emptyList<String>(), unread())
    }

    @Test
    fun whenItFailsTheEntryStaysUnreadAndCanBeOpenedAgain() {
        entries += entry("a", "friend joined")
        open()
        for (failure in listOf(0, 500)) {
            code = failure
            row("Name a").performClick()
            settle()
            assertEquals(listOf("Name a"), unread())
        }
        code = 200
        row("Name a").performClick()
        settle()
        assertEquals(emptyList<String>(), unread())
        assertEquals(3, marked().size)
    }

    @Test
    fun theAnswerCanArriveAfterTheScreenIsGone() {
        entries += entry("a")
        open()
        val late = CountDownLatch(1)
        wait = late
        row("Name a").performClick()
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
        followBack().performClick()
        waitUntil { unread().isEmpty() }
        assertFalse("the list was drawn again", followBack().isShown)
        late.countDown()
        settle()
        assertFalse(followBack().isShown)
        assertEquals(1, follows.get())
    }

    @Test
    fun theFollowBackButtonComesBackWhenItFails() {
        entries += entry("a", "follower")
        open()
        followCode = 500
        followBack().performClick()
        settle()
        assertTrue(followBack().isShown)
        followCode = 200
        followBack().performClick()
        settle()
        assertFalse(followBack().isShown)
        assertEquals(2, follows.get())
    }

    @Test
    fun theDotIsReadAloud() {
        entries += entry("a")
        open()
        assertEquals("Unread", row("Name a").findViewById<View>(R.id.updatesFragment_unread).contentDescription)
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
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle()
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
        assertEquals("Mark all as read", markAll()!!.text.toString())
        events.clear()
        markAll()!!.performClick()
        settle()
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
            markAll()!!.performClick()
            settle()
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
        markAll()!!.performClick()
        markAll()!!.performClick()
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
        assertTrue(markAll()!!.isShown)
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
        row("Name b").performClick()
        settle()
        badge(1)
        back()
        assertEquals(1, requests.count { it == "GET activities" })

        row("Name a").performClick()
        settle()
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
        activity.findViewById<View>(R.id.toolbar).performClick()
        settle()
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
        row("Name b").performClick()
        settle()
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
            row("Name b").performClick()
            settle()
            badge(1)
            back()
            assertEquals(kind, 1, requests.count { it == "GET activities" })
            assertEquals(kind, listOf("Name a"), unread())

            entries[1].put("isRead", true)
            entries += entry("c")
            leaveTheAppAndReturn(2)
            assertEquals(kind, listOf("RECENT", "Name c", "Name a", "OLDER", "Name b"), rows())
            controller.pause().stop().destroy()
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

    // Helpers

    private fun open() {
        controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        activity = controller.get()
        settle()
        activity.addActivityFragment()
        settle()
    }

    /** Until the requests are answered, and what they left for the main thread is done. */
    private fun settle() {
        repeat(3) {
            shadowOf(Looper.getMainLooper()).idle()
            val end = System.nanoTime() + 10_000_000_000
            while (API_Methods.CLIENT.dispatcher.run { runningCallsCount() + queuedCallsCount() } > 0) {
                assertFalse("the requests never ended", System.nanoTime() > end)
                Thread.sleep(5)
            }
            Thread.sleep(20) // for what goes to a thread of its own
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun shown(): Fragment? = activity.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)

    private fun list(): RecyclerView = activity.findViewById(R.id.updatesFragment_recycler_view)

    private fun views(): List<View> = list().let { list -> (0 until list.childCount).map { list.getChildAt(it) } }

    /** The headings and names, from top to bottom. */
    private fun rows(): List<String> = views().mapNotNull { row ->
        val text: TextView? = row.findViewById(R.id.updateFragment_section_title) ?: row.findViewById(R.id.updatesFragment_name_text)
        text?.text?.toString()
    }

    private fun row(name: String): View = views().first { it.findViewById<TextView>(R.id.updatesFragment_name_text)?.text?.toString() == name }

    /** Those that look unread. */
    private fun unread(): List<String> = views().filter { it.findViewById<View>(R.id.updatesFragment_unread)?.visibility == View.VISIBLE }
        .map { it.findViewById<TextView>(R.id.updatesFragment_name_text).text.toString() }

    private fun markAll(): TextView? = views().firstNotNullOfOrNull { row ->
        row.findViewById<TextView>(R.id.updateFragment_mark_all)?.takeIf { it.visibility == View.VISIBLE }
    }

    /** Every way to mark something as read. */
    private fun marked(): List<String> = requests.filter { it.startsWith("POST") } + events.filter { it.startsWith("read") }

    private fun followBack(): View = row("Name a").findViewById(R.id.updatesFragment_update_picture)

    private fun waitUntil(done: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!done()) {
            assertFalse("it never happened", System.nanoTime() > end)
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }

    private fun tapBanner() {
        waitUntil { activity.findViewById<View>(R.id.snackbar_text) != null }
        (activity.findViewById<View>(R.id.snackbar_text).parent as View).performClick()
        settle()
    }

    private fun push(intent: Intent) {
        controller.newIntent(intent)
        settle()
    }

    /** The server says how many are unread when the app connects again. */
    private fun leaveTheAppAndReturn(unread: Int) {
        controller.pause().stop()
        settle()
        controller.restart().start().resume()
        badge(unread)
        controller.pause().resume()
        settle()
    }

    private fun back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    private fun hear(listener: String, message: JSONObject) {
        ReflectionHelpers.getField<Emitter.Listener>(activity, listener).call(message.toString())
        settle()
    }

    private fun arrive(entry: JSONObject) = hear("newActivity", entry)

    private fun badge(count: Int) = hear("badge", JSONObject().put("activities", count).put("messages", 0).put("anonChats", 0))
}
