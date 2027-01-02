package com.linute.linute.MainContent.Global

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.fragment.app.Fragment
import androidx.media3.ui.PlayerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.android.material.appbar.AppBarLayout
import com.linute.linute.API.API_Methods
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.ScreenRobot
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.FakePictures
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
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowToast
import org.robolectric.shadows.ShadowView
import org.robolectric.util.ReflectionHelpers
import java.io.IOException
import java.net.URI
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/** Opens Global in the real main screen with a pretend server, and finds and taps what is on it. */
abstract class GlobalTest {

    private val realClient = API_Methods.CLIENT
    private val realHost = API_Methods.HOST
    protected val counter: NotificationsCounterSingleton = NotificationsCounterSingleton.getInstance()

    // What the server has
    protected val trends = mutableListOf<JSONObject>()
    protected val articles = mutableListOf<JSONObject>()

    /** What it answers to "trends" and "articles" instead of 200. 0 is no connection. */
    protected val codes: MutableMap<String, Int> = Collections.synchronizedMap(mutableMapOf())

    /** What it sends instead of its lists, or for one article. */
    protected val bodies: MutableMap<String, String> = Collections.synchronizedMap(mutableMapOf())

    /** They are answered once this is open. */
    protected val waits: MutableMap<String, CountDownLatch> = Collections.synchronizedMap(mutableMapOf())

    /** "trends" and "articles", each time they are asked for. */
    protected val requests: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** What was sent about posts: likes and views. */
    protected val posts: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** What was sent about polls. */
    protected val polls: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** Whether the live connection is there. */
    protected var isConnected = false

    @get:Rule(order = 0)
    val pictures = FakePictures()

    @get:Rule(order = 1)
    val robot = ScreenRobot { running() == 0 }

    protected val activity get() = robot.main

    @Before
    fun setUp() {
        // Or nobody hears that the wheel has come down
        ShadowView.setUseRealViewAnimations(true)
        if (Build.VERSION.SDK_INT >= 33) ShadowView.setUseRealDrawTraversals(true)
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
            val path = chain.request().url.pathSegments.drop(1).filter { it.isNotEmpty() }.joinToString("/")
            val list = when (path) {
                "trends" -> trends
                "articles" -> articles
                else -> null
            }
            if (list != null) requests += path
            waits[path]?.await(10, TimeUnit.SECONDS)
            val code = codes[path] ?: if (list == null && path !in bodies) 500 else 200
            if (code == 0) throw IOException("no connection")
            val body = bodies[path] ?: JSONObject().put(path, JSONArray(list.orEmpty())).toString()
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
                .body(body.toResponseBody("application/json".toMediaType())).build()
        }.build()

        TaptSocket.initSocketConnection(context)
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket", object : Socket(Manager(URI("http://tapt.test")), "/", null) {
            override fun connect() = this
            override fun disconnect() = this
            override fun connected() = isConnected
            override fun emit(event: String, vararg args: Any?): Emitter {
                if (":posts:" in event) posts += event.substringAfter(":posts:") + " " + args[0]
                if (":polls:" in event) polls += event.substringAfter(":polls:") + " " + args[0]
                return this
            }
        })
    }

    @After
    fun tearDown() {
        ShadowView.setUseRealViewAnimations(false)
        if (Build.VERSION.SDK_INT >= 33) ShadowView.setUseRealDrawTraversals(false)
        waits.values.forEach { it.countDown() }
        robot.close()
        API_Methods.CLIENT.dispatcher.executorService.shutdown()
        API_Methods.CLIENT = realClient
        API_Methods.HOST = realHost
        forgetTheLastTest()
    }

    private fun forgetTheLastTest() {
        GlobalFragment.forgetInstance()
        TaptSocket.clear()
        counter.setNumOfNewActivities(0)
        counter.setNumOfNewPosts(0)
        counter.setNumMessages(0)
        counter.setNumAnonChats(0)
    }

    protected fun trend(name: String, description: String = "", image: String = ""): JSONObject =
        JSONObject().put("id", "id of $name").put("name", name).put("description", description).put("image", image)

    protected fun article(title: String, source: String = "", image: String = "", views: Int = 0, showSource: Boolean = false): JSONObject =
        JSONObject().put("id", "id of $title").put("title", title).put("description", "never shown").put("author", "Author")
            .put("date", "2026-11-28T12:00:00.000Z").put("source", source).put("showSource", showSource).put("image", image)
            .put("content", JSONArray())
            .put("event", JSONObject().put("id", "post of $title").put("numberOfLikes", 2).put("numberOfComments", 1)
                .put("isLiked", false).put("numberOfImpressions", views).put("numberOfShares", 5))

    /** Without Global. */
    protected fun start() {
        robot.show(Robolectric.buildActivity(MainActivity::class.java).setup())
        settle()
    }

    protected fun open() {
        start()
        choose()
        settle()
    }

    /** Global in the menu, without waiting for the answers. */
    protected fun choose() {
        ShadowToast.reset()
        choose(MainActivity.FRAGMENT_INDEXES.GLOBAL)
    }

    protected fun choose(item: Short) {
        activity.openDrawer()
        robot.rest()
        activity.selectDrawerItem(item.toInt())
        activity.closeDrawer()
        robot.rest()
    }

    /** The menu opens no page here on a phone in Arabic. */
    protected fun openWithoutTheMenu() {
        start()
        activity.supportFragmentManager.beginTransaction()
            .replace(R.id.mainActivity_fragment_holder, GlobalFragment.getInstance()).addToBackStack(null).commit()
        settle()
    }

    private fun running() = API_Methods.CLIENT.dispatcher.run { runningCallsCount() + queuedCallsCount() }

    /** Until the requests are answered, and what they left for the main thread is done. */
    protected fun settle() {
        repeat(3) {
            shadowOf(Looper.getMainLooper()).idle()
            val end = System.nanoTime() + 10_000_000_000
            while (running() > 0) {
                assertFalse("the requests never ended", System.nanoTime() > end)
                Thread.sleep(5)
            }
            Thread.sleep(20) // for what goes to a thread of its own
            shadowOf(Looper.getMainLooper()).idle()
        }
        robot.settle()
    }

    protected fun shown(): Fragment? = activity.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)

    /** What the page that is open now was given. */
    protected fun given(): GlobalChoiceItem? {
        val arguments = shown()!!.arguments ?: return null
        @Suppress("DEPRECATION")
        return arguments.keySet().firstNotNullOfOrNull { arguments.get(it) as? GlobalChoiceItem }
    }

    // What is on the screen

    protected class Word(val text: String, val place: Rect)

    private fun View.isInAPlayer() = generateSequence(parent) { it.parent }.any { it is PlayerView }

    /** Everything to read, whatever the page is made with, from top to bottom. */
    private fun everyWord(): List<Word> = with(robot) {
        val made = views().filterIsInstance<TextView>().filter { it.isShown && !it.isInAPlayer() }.map { Word(it.text.toString(), it.place()) }
        val composed = views().filter { it is ViewRootForTest && it.isShown }
            .flatMap { (it as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = false) }
            .filter { it.layoutInfo.isPlaced }.map { Word(it.text(), it.place()) }
        (made + composed).filter { it.text.isNotBlank() && Rect.intersects(it.place, screen()) }
            .sortedWith(compareBy({ it.place.top }, { it.place.left }))
    }

    protected open fun bar(): Rect = with(robot) { views().filterIsInstance<AppBarLayout>().single().place() }

    protected fun isBarThere() = bar().bottom > robot.screen().top

    /** Below the bar. */
    private fun onThePage() = everyWord().filter { it.place.centerY() >= bar().bottom }

    protected fun wordsInTheBar() = everyWord().filter { it.place.centerY() < bar().bottom }.map { it.text }

    protected fun words() = onThePage().map { it.text }

    protected fun place(word: String) = onThePage().first { it.text == word }.place

    protected fun isThere(word: String) = word in words()

    /** At the two icons in the bar. Null is none. */
    protected fun numberAt(icon: Rect): String? = everyWord().firstOrNull { icon.contains(it.place.centerX(), it.place.centerY()) }?.text

    private val isMirrored get() = activity.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL

    protected fun bell() = iconFromTheEnd(0)

    protected fun chat() = iconFromTheEnd(1)

    protected fun menu() = bar().run { if (isMirrored) Rect(right - height(), top, right, bottom) else Rect(left, top, left + height(), bottom) }

    private fun iconFromTheEnd(number: Int) = bar().run {
        val at = number * height()
        if (isMirrored) Rect(left + at, top, left + at + height(), bottom) else Rect(right - at - height(), top, right - at, bottom)
    }

    /** A card, as wide as the page without its margins. Found by the lowest line on it. */
    protected fun card(lastWord: String): Rect {
        val bottom = place(lastWord).bottom + dp(10)
        return robot.screen().run { Rect(left + dp(4), bottom - dp(128), right - dp(4), bottom) }
    }

    protected fun dp(size: Int) = (size * activity.resources.displayMetrics.density).roundToInt()

    protected fun isRefreshing() = with(robot) { views().filterIsInstance<SwipeRefreshLayout>().single().isRefreshing }

    protected fun tap(place: Rect) {
        robot.tap(place)
        settle()
    }

    /** With a finger, in the middle of the page. */
    protected fun drag(y: Int, ms: Int = 160) = robot.screen().run { robot.swipe(centerX(), centerY(), centerX(), centerY() + y, ms) }

    protected fun pull() {
        drag(dp(300))
        settle()
    }

    protected fun hearBadge(activities: Int, messages: Int) {
        val badge = JSONObject().put("activities", activities).put("messages", messages).put("anonChats", 0)
        ReflectionHelpers.getField<Emitter.Listener>(activity, "badge").call(badge.toString())
        settle()
    }
}
