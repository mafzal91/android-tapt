package com.linute.linute.MainContent.UpdateFragment

import android.content.Context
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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.net.URI
import java.util.Collections

/** The Updates screen: what it lists, and what a tap does. */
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

    /** "POST activities/read", without the lists of the feed and so on. */
    private val requests = Collections.synchronizedList(mutableListOf<String>())

    /** "viewed [a]", in the order they were sent. */
    private val events = Collections.synchronizedList(mutableListOf<String>())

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
            if (isUpdates && code == 0) throw IOException("no connection")
            val body = if (path == "activities") page(url.queryParameter("skip")).toString() else "{}"
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (isUpdates) code else 500).message("")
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

    /** The screen and the counter live as long as the app. */
    private fun forgetTheLastTest() {
        ReflectionHelpers.setStaticField(UpdatesFragment::class.java, "instance", null)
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

    // Helpers

    private fun open() {
        activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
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

    private fun hear(listener: String, message: JSONObject) {
        ReflectionHelpers.getField<Emitter.Listener>(activity, listener).call(message.toString())
        settle()
    }

    private fun arrive(entry: JSONObject) = hear("newActivity", entry)

    private fun badge(count: Int) = hear("badge", JSONObject().put("activities", count).put("messages", 0).put("anonChats", 0))
}
