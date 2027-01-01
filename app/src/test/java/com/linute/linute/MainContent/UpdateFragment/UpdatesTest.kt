package com.linute.linute.MainContent.UpdateFragment

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.linute.linute.API.API_Methods
import com.linute.linute.API.FakeServer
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
import java.io.IOException
import java.net.URI
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowView
import org.robolectric.util.ReflectionHelpers

/** Opens Updates in the real main screen with a pretend server, and finds and taps what is on it. */
abstract class UpdatesTest {

    private val realClient = API_Methods.CLIENT
    private val realHost = API_Methods.HOST
    protected val counter = NotificationsCounterSingleton.getInstance()

    /** What the server has, the oldest first. */
    protected val entries = mutableListOf<JSONObject>()

    /** The first page starts here. Above 0 there is an older one. */
    protected var firstPageAt = 0

    /** What the server answers. 0 is no connection, [FakeServer.BREAKS_OFF] one that is lost in the middle. */
    @Volatile
    protected var code = 200

    /** The next request that marks something is answered once this is open. */
    @Volatile
    protected var wait: CountDownLatch? = null

    /** The next list, once this is open. */
    @Volatile
    protected var listWait: CountDownLatch? = null

    // The same for following back
    @Volatile
    protected var followWait: CountDownLatch? = null
    protected var followCode = 200
    protected val follows = AtomicInteger()

    /** "POST activities/read", without the lists of the feed and so on. */
    protected val requests = Collections.synchronizedList(mutableListOf<String>())

    /** "viewed [a]", in the order they were sent. */
    protected val events = Collections.synchronizedList(mutableListOf<String>())

    @get:Rule(order = 0)
    val pictures = FakePictures()

    @get:Rule(order = 1)
    val robot = ScreenRobot { API_Methods.CLIENT.dispatcher.run { runningCallsCount() + queuedCallsCount() } == 0 }

    protected val controller get() = robot.controller
    protected val activity get() = robot.main

    @Before
    fun setUp() {
        // Or nobody hears that the wheel has come down
        ShadowView.setUseRealViewAnimations(true)
        ShadowView.setUseRealDrawTraversals(true)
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
            if (path == "activities") listWait?.await(10, TimeUnit.SECONDS)
            if (path.endsWith("read")) wait?.await(10, TimeUnit.SECONDS)
            if (isUpdates && code == 0) throw IOException("no connection")
            if (path == "friends") {
                follows.incrementAndGet()
                followWait?.await(10, TimeUnit.SECONDS)
            }
            if (path == "activities" && code == FakeServer.BREAKS_OFF) {
                return@addInterceptor Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("").body(FakeServer.brokenOff()).build()
            }
            val body = if (path == "activities") page(url.queryParameter("skip"), url.queryParameter("limit")!!.toInt()).toString() else "{}"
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
        ShadowView.setUseRealViewAnimations(false)
        ShadowView.setUseRealDrawTraversals(false)
        robot.close()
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

    protected fun page(skip: String?, limit: Int): JSONObject {
        val from = skip?.toInt() ?: firstPageAt
        val to = if (skip == null) entries.size else minOf(from + limit, entries.size)
        return JSONObject().put("skip", from).put("activities", JSONArray(entries.subList(from, to)))
    }

    protected fun entry(id: String, action: String = "liked status", isRead: Boolean = false, post: String = "post of $id"): JSONObject {
        val jo = JSONObject().put("id", "them").put("fullName", "Name $id").put("profileImage", "")
        return JSONObject().put("id", id).put("action", action).put("text", "did $id").put("date", "2026-11-28T12:00:00.000Z")
            .put("isRead", isRead).put("isViewed", isRead).put("privacy", 0).put("anonymousImage", "").put("user", jo)
            .put("friend", JSONObject().put("followedBack", false))
            .put("event", JSONObject().put("id", post).put("type", 0).put("title", "Hello").put("date", "").put("privacy", 0)
                .put("isAnonymousCommentsDisabled", false).put("anonymousImage", "").put("images", JSONArray()).put("owner", jo))
    }

    /** Without Updates. */
    protected fun start() {
        robot.show(Robolectric.buildActivity(MainActivity::class.java).setup())
        settle()
    }

    protected fun open() {
        start()
        activity.addActivityFragment()
        settle()
    }

    /** Until the requests are answered, and what they left for the main thread is done. */
    protected fun settle() {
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
        robot.settle()
    }

    protected fun shown(): Fragment? = activity.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)

    // What is on the screen

    /** One line of the list: an entry, or a heading with its words as the name. */
    protected class Line(val name: String, val place: Rect, val namePlace: Rect, val time: String?, val words: String?, val isUnread: Boolean)

    private fun list() = robot.nodes().first { SemanticsProperties.VerticalScrollAxisRange in it.config }

    private fun SemanticsNode.isClickable() = SemanticsActions.OnClick in config

    protected fun lines(): List<Line> = with(robot) {
        val list = list()
        val (rows, rest) = list.children.filter { it.layoutInfo.isPlaced }.sortedBy { it.place().top }.partition { it.isClickable() && it.text() != MARK_ALL }
        val headings = rest.filter { it.text().isNotEmpty() && it.text() != MARK_ALL }.map { heading ->
            // It is as high as the room between the rows
            val above = rows.map { it.place().bottom }.filter { it <= heading.place().top }.maxOrNull() ?: list.place().top
            val below = rows.map { it.place().top }.filter { it >= heading.place().bottom }.minOrNull() ?: list.place().bottom
            Line(heading.text(), Rect(list.place().left, above, list.place().right, below), heading.place(), null, null, false)
        }
        val updates = rows.map { row ->
            val name = row.children.first { it.isClickable() && it.text().isNotEmpty() }
            val (time, words) = row.config[SemanticsProperties.Text].map { it.text }
            Line(name.text(), row.place(), name.place(), time, words, row.config.getOrNull(SemanticsProperties.ContentDescription) == listOf("Unread"))
        }
        (headings + updates).sortedBy { it.place.top }
    }

    /** "Mark all as read", or null when it isn't there. */
    protected fun markAll(): Rect? = with(robot) {
        list().children.firstOrNull { it.layoutInfo.isPlaced && it.text() == MARK_ALL }?.place()
    }

    /** A finger would move the bar too. */
    protected fun scroll(y: Int) {
        scrollOnly(y)
        settle()
    }

    /** Without waiting for what loads then. */
    protected fun scrollOnly(y: Int) {
        ReflectionHelpers.getField<UpdatesList>(shown(), "list").scroll.dispatchRawDelta(y.toFloat())
        robot.settle()
    }

    /** The wheel below the last entry. The list goes on below the screen while the bar is there. */
    protected fun hasSmallWheel() = robot.views().any { it is ProgressBar && it.isShown }

    protected fun isRefreshing() = with(robot) { views().filterIsInstance<SwipeRefreshLayout>().single().isRefreshing }

    /** Everything that can be read on the page, also by TalkBack. */
    protected fun allWords(): List<String> = with(robot) {
        nodes().flatMap { listOf(it.text()) + it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.filter { it.isNotEmpty() }
    }

    /** The number at the chat icon, or null. */
    protected fun messages(): String? = with(robot) { nodes().first { it.place() == chatIcon() }.text().ifEmpty { null } }

    protected fun chatIcon() = bar().run { Rect(right - height(), top, right, bottom) }

    protected fun backArrow() = bar().run { square(left + dp(4), top + dp(4), dp(48)) }

    private fun findFriends() = with(robot) { nodes().firstOrNull { it.text() == "Find friends" } }

    protected fun emptyButton() = with(robot) { findFriends()!!.place() }

    protected fun isEmptyPage() = findFriends() != null

    protected fun bar() = with(robot) { nodes().first { "Updates" in it.text() && it.isClickable() }.place() }

    /** The headings and names, from top to bottom. */
    protected fun rows(): List<String> = lines().map { it.name }

    protected fun line(name: String) = lines().first { it.name == name }

    protected fun row(name: String) = line(name).place

    protected fun name(name: String) = line(name).namePlace

    protected fun face(name: String) = row(name).run { square(left + dp(16), top + dp(16), dp(40)) }

    /** On its other side: what was posted, or the button to follow back. */
    protected fun picture(name: String) = row(name).run { square(right - dp(56), top + dp(16), dp(40)) }

    private fun square(left: Int, top: Int, side: Int) = Rect(left, top, left + side, top + side)

    protected fun dp(size: Int) = (size * activity.resources.displayMetrics.density).roundToInt()

    /** Those that look unread. */
    protected fun unread(): List<String> = lines().filter { it.isUnread }.map { it.name }

    protected fun tap(place: Rect) {
        robot.tap(place)
        settle()
    }

    protected fun canFollowBack(name: String) = pictureOf(name) == "follow back"

    /** What is drawn in the picture of the entry: "quote", "follow back", "nothing", or its color. */
    protected fun pictureOf(name: String): String {
        val place = picture(name)
        val screen = robot.draw()
        val inside = (place.top + 2 until place.bottom - 2).flatMap { y -> (place.left + 2 until place.right - 2).map { x -> screen.getPixel(x, y) } }
        return when {
            inside.any { it != inside[0] } ->
                listOf("quote" to R.drawable.quotation2, "follow back" to R.drawable.follow_back).first { isDrawn(screen, place, it.second, padding = 1) }.first
            inside[0] == screen.getPixel(place.left - 4, place.top) -> "nothing"
            else -> "%08X".format(inside[0])
        }
    }

    /** The small icon on the picture of the person. */
    protected fun iconOf(name: String): String {
        val place = row(name).run { square(left + dp(44), top + dp(44), dp(16)) }
        val screen = robot.draw()
        return listOf("fire" to R.drawable.fire_icon_updates, "comment" to R.drawable.icon_comment, "person" to R.drawable.icon_user)
            .first { isDrawn(screen, place, it.second, padding = 0) }.first
    }

    /** Whether an ImageView with this picture looks the same, where it isn't transparent. */
    private fun isDrawn(screen: Bitmap, place: Rect, picture: Int, padding: Int): Boolean {
        val view = ImageView(activity).apply {
            setImageResource(picture)
            if (padding > 0) scaleType = ImageView.ScaleType.CENTER_CROP
            setPadding(padding, padding, padding, padding)
            measure(View.MeasureSpec.makeMeasureSpec(place.width(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(place.height(), View.MeasureSpec.EXACTLY))
            layout(0, 0, place.width(), place.height())
        }
        val expected = Bitmap.createBitmap(place.width(), place.height(), Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        var ink = 0
        var different = 0
        for (y in 0 until place.height()) for (x in 0 until place.width()) {
            val a = expected.getPixel(x, y)
            if (Color.alpha(a) < 255) continue
            ink++
            val b = screen.getPixel(place.left + x, place.top + y)
            if (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) + abs(Color.blue(a) - Color.blue(b)) > 60) different++
        }
        return different < ink / 20
    }

    /** Every way to mark something as read. */
    protected fun marked(): List<String> = requests.filter { it.startsWith("POST") } + events.filter { it.startsWith("read") }

    protected fun tapBanner() {
        robot.waitFor { activity.findViewById<View>(R.id.snackbar_text) != null }
        (activity.findViewById<View>(R.id.snackbar_text).parent as View).performClick()
        settle()
    }

    protected fun push(intent: Intent) {
        controller.newIntent(intent)
        settle()
    }

    /** The server says how many are unread when the app connects again. */
    protected fun leaveTheAppAndReturn(unread: Int) {
        controller.pause().stop()
        settle()
        controller.restart().start().resume()
        badge(unread)
        controller.pause().resume()
        settle()
    }

    protected fun back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    protected fun hear(listener: String, message: JSONObject) {
        ReflectionHelpers.getField<Emitter.Listener>(activity, listener).call(message.toString())
        settle()
    }

    protected fun arrive(entry: JSONObject) = hear("newActivity", entry)

    protected fun badge(count: Int) = hear("badge", JSONObject().put("activities", count).put("messages", 0).put("anonChats", 0))

    private companion object {
        const val MARK_ALL = "Mark all as read"
    }
}
