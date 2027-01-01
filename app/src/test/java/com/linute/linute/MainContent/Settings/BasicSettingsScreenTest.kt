package com.linute.linute.MainContent.Settings

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.round
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.VideoClasses.SingleVideoPlaybackManager
import io.socket.client.Manager
import io.socket.client.Socket
import io.socket.emitter.Emitter
import java.net.URI
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import org.robolectric.util.ReflectionHelpers

/** How the notification and the content settings look, what they save and what they send. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BasicSettingsScreenTest {

    @get:Rule
    val server = FakeServer()

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<BasicSettingsActivity>
    private lateinit var activity: BasicSettingsActivity

    private val preferences = FakeServer.preferences()

    /** What went to the server over the socket. */
    private val sent = mutableListOf<Pair<String, JSONObject>>()
    private var isConnected = true

    @Before
    fun connect() {
        TaptSocket.initSocketConnection(ApplicationProvider.getApplicationContext())
        ReflectionHelpers.setField(TaptSocket.getInstance(), "mSocket", object : Socket(Manager(URI("http://tapt.test")), "/", null) {
            override fun connect() = this
            override fun disconnect() = this
            override fun connected() = isConnected
            override fun emit(event: String, vararg args: Any?): Emitter {
                sent += event to args[0] as JSONObject
                return this
            }
        })
    }

    @After
    fun close() {
        scenario.close()
        TaptSocket.clear()
        SingleVideoPlaybackManager.setAutoPlay(true)
    }

    // Going back

    @Test
    fun theArrowGoesBack() {
        open()
        assertEquals("Navigate up", arrowLabel())
        assertFalse(activity.isFinishing)
        tap(arrow())
        assertTrue(activity.isFinishing)
    }

    @Test
    fun theBackButtonOfThePhoneGoesBack() {
        open()
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
    }

    // Notifications

    /** All but the last are on for someone who never changed them. */
    @Test
    fun whatIsOnWithoutASavedChoice() {
        open()
        assertEquals("Notifications", title())
        assertEquals(NAMES.values.map { it to (it != CAMPUS) }, switches())
    }

    @Test
    fun showsWhatWasSaved() {
        for (key in NAMES.keys) {
            preferences.edit().apply { NAMES.keys.forEach { putBoolean("notif_$it", it == key) } }.commit()
            open()
            assertEquals(listOf(NAMES[key]), switches().filter { it.second }.map { it.first })
            scenario.close()
        }
    }

    /** Each tap sends all seven, with the new value of the one that was tapped. */
    @Test
    fun aTapSavesItAndSendsThemAll() {
        open()
        val now = NAMES.keys.associateWith { it != "campusPosts" }.toMutableMap()
        for ((key, name) in NAMES) {
            now[key] = !now.getValue(key)
            tap(row(name))
            val (event, settings) = sent.single()
            sent.clear()
            assertEquals("v9:users:notification settings", event)
            assertEquals(now, settings.keys().asSequence().associateWith { settings.get(it) })
            assertEquals(now[key], preferences.getBoolean("notif_$key", !now.getValue(key)))
            assertEquals(now.map { NAMES[it.key] to it.value }, switches())
        }
        assertNull(ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun aSecondTapTurnsItBack() {
        open()
        repeat(2) { tap(row("Mentions me")) }
        assertEquals(listOf(false, true), sent.map { it.second.get("mention") })
        assertTrue(preferences.getBoolean("notif_mention", false))
        assertTrue("Mentions me" to true in switches())
    }

    @Test
    fun twoQuickTapsCountOnce() {
        open()
        tapQuickly(row("Mentions me"), row("Mentions me"))
        assertEquals(listOf(false), sent.map { it.second.get("mention") })
        assertTrue("Mentions me" to false in switches())
        tapQuickly(row("Follows me"), row("Messages me"))
        assertEquals(2, sent.size)
        assertTrue("Follows me" to false in switches())
        assertTrue("Messages me" to true in switches())
    }

    /** The row says on or off. The switch in it would say it again. */
    @Test
    fun talkBackHearsTheStateOnce() {
        open()
        val inner = generateSequence(listOf(activity.window.decorView)) { views ->
            views.filterIsInstance<ViewGroup>().flatMap { view -> (0 until view.childCount).map { view.getChildAt(it) } }.ifEmpty { null }
        }.flatten().filter { it is Switch }.toList()
        assertEquals(NAMES.size, inner.size)
        assertFalse(inner.any { it.isImportantForAccessibility })
    }

    /** What the server doesn't get is not saved, and the switch shows what is. */
    @Test
    fun withoutAConnectionATapSaysSoAndChangesNothing() {
        isConnected = false
        open()
        tap(row("Mentions me"))
        assertEquals(emptyList<Any>(), sent)
        assertTrue(preferences.getBoolean("notif_mention", true))
        assertTrue("Mentions me" to true in switches())
        assertEquals(activity.getString(R.string.error_communicating_server), ShadowToast.getTextOfLatestToast())

        ShadowToast.reset()
        isConnected = true
        tap(row("Mentions me"))
        assertNull(ShadowToast.getTextOfLatestToast())
        assertEquals(false, sent.single().second.get("mention"))
        assertTrue("Mentions me" to false in switches())
    }

    @Test
    fun keepsTheChoiceWhenItIsMadeAgain() {
        open()
        tap(row("Follows me"))
        sent.clear()
        scenario.recreate()
        scenario.onActivity { activity = it }
        settle()
        assertEquals(listOf("Follows me", CAMPUS), switches().filter { !it.second }.map { it.first })
        tap(row("Likes my post"))
        assertEquals(false, sent.single().second.get("follow"))
    }

    // Content

    @Test
    fun videosPlayOnTheirOwnUntilItIsTurnedOff() {
        isConnected = false
        open(BasicSettingsActivity.CONTENT)
        assertEquals("Content", title())
        assertEquals(listOf(AUTO_PLAY to true), switches())

        tap(row(AUTO_PLAY))
        assertEquals(listOf(AUTO_PLAY to false), switches())
        assertFalse(preferences.getBoolean("autoPlay", true))
        assertFalse(SingleVideoPlaybackManager.autoPlay())

        tap(row(AUTO_PLAY))
        assertEquals(listOf(AUTO_PLAY to true), switches())
        assertTrue(preferences.getBoolean("autoPlay", false))
        assertTrue(SingleVideoPlaybackManager.autoPlay())
        assertEquals(emptyList<Any>(), sent)
    }

    @Test
    fun showsThatVideosDoNotPlayOnTheirOwn() {
        preferences.edit().putBoolean("autoPlay", false).commit()
        open(BasicSettingsActivity.CONTENT)
        assertEquals(listOf(AUTO_PLAY to false), switches())
    }

    // The look. The rows have gray words, only the last one of the notifications has black ones

    @Test
    fun whereTheNotificationsAre() {
        open()
        assertEquals(
            """
            Notifications 198-513
            Notify me when someone... [44,198][1036,251]
            Likes my post [0,254][1080,395] [44,298][284,351] 908-1036 at 324
            Comments on my post [0,398][1080,539] [44,442][438,495] 908-1036 at 468
            Comments on a post after me [0,542][1080,683] [44,586][564,639] 908-1036 at 612
            Mentions me [0,686][1080,827] [44,730][272,783] 908-1036 at 756
            Follows me [0,830][1080,971] [44,874][242,927] 908-1036 at 900
            Messages me [0,974][1080,1115] [44,1018][288,1071] 908-1036 at 1044
            New posts on my campus [0,1118][1080,1265] [44,1162][552,1221] 908-1036 at 1191
            lines [395, 396, 397, 539, 540, 541, 683, 684, 685, 827, 828, 829, 971, 972, 973, 1115, 1116, 1117]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    fun whereTheContentSettingsAre() {
        open(BasicSettingsActivity.CONTENT)
        assertEquals(
            """
            Content 198-393
            Video Settings [44,198][1036,251]
            Auto play videos when I am on wifi [0,254][1080,395] [44,298][642,351] 908-1036 at 324
            lines []
            """.trimIndent(),
            look(),
        )
    }

    @Test
    fun theWordsGrowWithTheFont() {
        RuntimeEnvironment.setFontScale(2f)
        open()
        assertEquals(
            """
            Notifications 198-513
            Notify me when someone... [44,198][1036,295]
            Likes my post [0,298][1080,483] [44,342][488,439] 908-1036 at 390
            Comments on my post [0,486][1080,671] [44,530][771,627] 908-1036 at 578
            Comments on a post after me [0,674][1080,944] [44,718][864,900] 908-1036 at 808
            Mentions me [0,947][1080,1132] [44,991][464,1088] 908-1036 at 1039
            Follows me [0,1135][1080,1320] [44,1179][412,1276] 908-1036 at 1227
            Messages me [0,1323][1080,1508] [44,1367][492,1464] 908-1036 at 1415
            New posts on my campus [0,1511][1080,1702] [44,1555][864,1658] 908-1036 at 1606
            lines [483, 484, 485, 671, 672, 673, 944, 945, 946, 1132, 1133, 1134, 1320, 1321, 1322, 1508, 1509, 1510]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    @Config(qualifiers = SMALL_PHONE)
    fun fitsASmallPhone() {
        open()
        assertEquals(
            """
            Notifications 108-281
            Notify me when someone... [24,108][456,137]
            Likes my post [0,139][480,216] [24,163][153,192] 384-456 at 177
            Comments on my post [0,218][480,295] [24,242][236,271] 384-456 at 256
            Comments on a post after me [0,297][480,374] [24,321][301,350] 384-456 at 335
            Mentions me [0,376][480,453] [24,400][146,429] 384-456 at 414
            Follows me [0,455][480,532] [24,479][131,508] 384-456 at 493
            Messages me [0,534][480,611] [24,558][154,587] 384-456 at 572
            New posts on my campus [0,613][480,694] [24,637][299,670] 384-456 at 653
            lines [216, 217, 295, 296, 374, 375, 453, 454, 532, 533, 611, 612]
            """.trimIndent(),
            look(),
        )
    }

    /** With the largest font the words need two lines, and the last one is cut. */
    @Test
    @Config(qualifiers = SMALL_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        open()
        assertEquals(
            """
            Notifications 108-281
            Notify me when someone... [24,108][456,207]
            Likes my post [0,209][480,310] [24,233][264,286] 384-456 at 259
            Comments on my post [0,312][480,459] [24,336][360,435] 384-456 at 385
            Comments on a post after me [0,461][480,608] [24,485][360,584] 384-456 at 534
            Mentions me [0,610][480,711] [24,634][252,687] 384-456 at 660
            Follows me [0,713][480,814] [24,737][222,790] 384-456 at 763
            lines [310, 311, 459, 460, 608, 609, 711, 712]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    @Config(qualifiers = "ar-ldrtl-$PHONE")
    fun isTurnedAroundFromRightToLeft() {
        open()
        assertEquals(
            """
            Notifications 567-882
            Notify me when someone... [44,198][1036,251]
            Likes my post [0,254][1080,395] [796,298][1036,351] 44-172 at 324
            Comments on my post [0,398][1080,539] [642,442][1036,495] 44-172 at 468
            Comments on a post after me [0,542][1080,683] [516,586][1036,639] 44-172 at 612
            Mentions me [0,686][1080,827] [808,730][1036,783] 44-172 at 756
            Follows me [0,830][1080,971] [838,874][1036,927] 44-172 at 900
            Messages me [0,974][1080,1115] [792,1018][1036,1071] 44-172 at 1044
            New posts on my campus [0,1118][1080,1265] [528,1162][1036,1221] 44-172 at 1191
            lines [395, 396, 397, 539, 540, 541, 683, 684, 685, 827, 828, 829, 971, 972, 973, 1115, 1116, 1117]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    fun theColors() {
        preferences.edit().putBoolean("notif_comment", false).commit()
        open()
        val drawn = draw()
        val words = listOf(HEADING, "Likes my post", CAMPUS).map { darkest(drawn, words(it)) }
        val switches = listOf("Likes my post", "Comments on my post").map { switch(it) }
            .flatMap { at -> listOf(1, 3).map { drawn.getPixel(at.left + at.width() * it / 4, at.centerY()) } }
        val background = listOf(drawn.getPixel(5, 5), drawn.getPixel(5, drawn.height - 5))
        assertEquals("52B9F4, 666666, 212121, D2EDFC, 50B5EF, ECECEC, C1C1C1, 173856, FFFFFF", (words + switches + background).joinToString { hex(it) })
    }

    @Test
    fun looksTheSameInDarkMode() {
        open()
        val light = draw()
        scenario.close()
        RuntimeEnvironment.setQualifiers(PHONE.replace("port", "port-night"))
        open()
        assertTrue(light.sameAs(draw()))
    }

    // Helpers

    private fun open(type: Int = BasicSettingsActivity.NOTIFICATIONS) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        scenario = ActivityScenario.launch(
            Intent(context, BasicSettingsActivity::class.java).putExtra(BasicSettingsActivity.ARG_TYPE, type),
        )
        scenario.onActivity { activity = it }
        settle()
    }

    /** A finger on the middle of this place, a moment after the last one or it would be a double tap. */
    private fun tap(place: Rect) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        touch(place)
        settle()
    }

    private fun tapQuickly(first: Rect, second: Rect) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        touch(first)
        ShadowLooper.idleMainLooper(120, TimeUnit.MILLISECONDS)
        touch(second)
        settle()
    }

    private fun touch(place: Rect) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, place.exactCenterX(), place.exactCenterY(), 0)
            activity.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    private fun draw(): Bitmap {
        val view = activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    private fun darkest(drawn: Bitmap, area: Rect): Int =
        (area.top until area.bottom).flatMap { y -> (area.left until area.right).map { drawn.getPixel(it, y) } }
            .minBy { Color.red(it) + Color.green(it) + Color.blue(it) }

    private fun hex(color: Int) = "%06X".format(color and 0xFFFFFF)

    /** The bar, the heading, each row with its words and its switch, and the lines between them. */
    private fun look(): String {
        val drawn = draw()
        // Next to the words, and not where the scroll bar is
        val lines = (0 until drawn.height).filter { y -> listOf(25, 2).all { hex(drawn.getPixel(drawn.width / it, y)) == "E0E0E0" } }
        return buildList {
            add(words(title()).run { "${title()} $left-$right" })
            val heading = if (title() == "Content") "Video Settings" else HEADING
            add("$heading ${words(heading).toShortString()}")
            for (name in switches().map { it.first }) {
                add("$name ${row(name).toShortString()} ${words(name).toShortString()} ${switch(name).run { "$left-$right at ${centerY()}" }}")
            }
            add("lines $lines")
        }.joinToString("\n")
    }

    // Helpers for how this screen is made

    private fun settle() {
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
        rule.waitForIdle()
    }

    private fun SemanticsNodeInteraction.place() = fetchSemanticsNode().place()

    private fun SemanticsNode.place(): Rect {
        val at = positionInWindow.round()
        return Rect(at.x, at.y, at.x + size.width, at.y + size.height)
    }

    private fun arrowNode() = rule.onNode(expectValue(SemanticsProperties.Role, Role.Button))

    private fun arrow() = arrowNode().place()

    private fun arrowLabel() = arrowNode().fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()

    private fun title() = rule.onAllNodes(hasText("Notifications") or hasText("Content")).fetchSemanticsNodes().single()
        .config[SemanticsProperties.Text].single().text

    private fun words(name: String) = rule.onNodeWithText(name, useUnmergedTree = true).place()

    private fun row(name: String) = rule.onNode(isToggleable() and hasText(name)).place()

    private fun switch(name: String) = androidSwitches(activity.window.decorView).single { row(name).contains(it) }

    private fun androidSwitches(view: View): List<Rect> = when (view) {
        is Switch -> IntArray(2).let { view.getLocationInWindow(it); listOf(Rect(it[0], it[1], it[0] + view.width, it[1] + view.height)) }
        is ViewGroup -> (0 until view.childCount).flatMap { androidSwitches(view.getChildAt(it)) }
        else -> emptyList()
    }

    /** What the switches in sight are called, and whether they are on. */
    private fun switches(): List<Pair<String, Boolean>> = rule.onAllNodes(isToggleable()).fetchSemanticsNodes()
        .filter { it.place().top < activity.window.decorView.height }
        .map { it.config[SemanticsProperties.Text].single().text to (it.config[SemanticsProperties.ToggleableState] == ToggleableState.On) }
}

private const val PHONE = "w393dp-h851dp-port-440dpi"
private const val SMALL_PHONE = "w320dp-h480dp-port-hdpi"
private const val HEADING = "Notify me when someone..."
private const val CAMPUS = "New posts on my campus"
private const val AUTO_PLAY = "Auto play videos when I am on wifi"

/** What the server calls them, and their words. */
private val NAMES = mapOf(
    "like" to "Likes my post",
    "comment" to "Comments on my post",
    "alsoComment" to "Comments on a post after me",
    "mention" to "Mentions me",
    "follow" to "Follows me",
    "message" to "Messages me",
    "campusPosts" to CAMPUS,
)
