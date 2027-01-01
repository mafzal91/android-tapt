package com.linute.linute.MainContent.Settings

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher.Companion.expectValue
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.round
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.API.FakeServer
import com.linute.linute.BuildConfig
import com.linute.linute.LoginAndSignup.CollegePickerActivity
import com.linute.linute.LoginAndSignup.PreLoginActivity
import com.linute.linute.MainContent.Chat.ChatFragment
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.SquareCamera.CameraActivity
import com.linute.linute.UtilsAndHelpers.WebViewActivity
import java.util.Date
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers

/** How the Settings look and where each row leads. AnonChatSettingsRowTest has the row that comes and goes. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsScreenTest {

    @get:Rule
    val server = FakeServer()

    @get:Rule
    val rule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<SettingActivity>
    private lateinit var activity: SettingActivity

    private val preferences = FakeServer.preferences()

    @Before
    fun signIn() {
        preferences.edit().putBoolean("isLoggedIn", true).commit()
    }

    @After
    fun close() {
        scenario.close()
        TaptSocket.clear()
    }

    // Going back

    @Test
    fun theArrowGoesBack() {
        open()
        assertEquals("Navigate up", arrowLabel())
        assertFalse(activity.isFinishing)
        tap(arrow())
        assertTrue(activity.isFinishing)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    @Test
    fun theBackButtonOfThePhoneGoesBack() {
        open()
        activity.onBackPressedDispatcher.onBackPressed()
        assertTrue(activity.isFinishing)
    }

    // The rows

    @Test
    fun theRowsAndTheirHeadings() {
        open()
        assertEquals("Settings", title())
        assertEquals(ROWS, all())
    }

    /** The server only takes a college from staff. */
    @Test
    fun staffCanChangeTheCollege() {
        preferences.edit().putBoolean("isStaff", false).commit()
        open()
        assertEquals(ROWS, all())
        scenario.close()

        preferences.edit().putBoolean("isStaff", true).commit()
        open()
        assertEquals(ROWS + "Change College", all())
        assertOpens("Change College", CollegePickerActivity::class.java)
    }

    @Test
    fun eachRowOpensItsScreen() {
        open()
        assertOpens("Edit Profile", EditProfileInfoActivity::class.java)
        assertOpens("Change email", ChangeEmailActivity::class.java)
        assertOpens("Change Phone Number", ChangePhoneActivity::class.java)
        assertOpens("Change Password", ChangePasswordActivity::class.java)
        assertOpens("Manage Account", ManageAccountActivity::class.java)
        assertOpens("Notification Settings", BasicSettingsActivity::class.java, BasicSettingsActivity.ARG_TYPE to BasicSettingsActivity.NOTIFICATIONS)
        assertOpens("Content Settings", BasicSettingsActivity::class.java, BasicSettingsActivity.ARG_TYPE to BasicSettingsActivity.CONTENT)
        assertOpens("Give Feedback", FeedbackActivity::class.java)
        assertOpens("Attributions", AttributionsActivity::class.java)
        assertOpens("Privacy Policy", WebViewActivity::class.java, WebViewActivity.LOAD_URL to "https://www.tapt.mafz.al/privacy-policy")
        assertOpens("Terms of Service", WebViewActivity::class.java, WebViewActivity.LOAD_URL to "https://www.tapt.mafz.al/terms-of-service")
        assertFalse(activity.isFinishing)
    }

    @Suppress("DEPRECATION")
    private fun assertOpens(name: String, screen: Class<*>, vararg extras: Pair<String, Any>) {
        tap(row(name))
        val next = shadowOf(activity).nextStartedActivity
        assertEquals(name, screen.name, next?.component?.className)
        assertEquals(name, extras.toMap(), next.extras?.run { keySet().associateWith { get(it) } } ?: emptyMap<String, Any>())
        assertNull(name, shadowOf(activity).nextStartedActivity)
    }

    /** The chat lies over the settings, in the same window. */
    @Test
    fun talkToUsOpensAChat() {
        open()
        tap(row("Talk to Us"))
        assertNotNull(chat())
        assertTrue(views().any { it is TextView && it.isShown && it.text.trim() == "TaptHQ" })
        assertNull(shadowOf(activity).nextStartedActivity)

        activity.onBackPressedDispatcher.onBackPressed()
        settle()
        assertNull(chat())
        assertFalse(activity.isFinishing)
        assertOpens("Give Feedback", FeedbackActivity::class.java)
    }

    /** It looks like the others when it is tapped, but it leads nowhere. */
    @Test
    @Suppress("DEPRECATION")
    fun aboutShowsTheVersion() {
        open()
        tap(row("About"))
        assertNull(shadowOf(activity).nextStartedActivity)
        assertNull(chat())
        val version = "v${BuildConfig.VERSION_CODE}apiv9 @${Date(BuildConfig.TIMESTAMP).toLocaleString()}"
        assertEquals(text("About").left, text(version).left)
        assertEquals(text("About").bottom, text(version).top)
    }

    @Test
    fun logOutLeadsToTheFirstScreen() {
        open()
        tap(row("Log Out"))
        val next = shadowOf(activity).nextStartedActivity
        assertEquals(PreLoginActivity::class.java.name, next.component!!.className)
        assertEquals("no way back", Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK, next.flags)
        assertTrue(activity.isFinishing)
        assertFalse(preferences.getBoolean("isLoggedIn", true))
        assertNull(preferences.getString("userToken", null))
        assertNull(TaptSocket.getInstance())
    }

    @Test
    fun twoQuickTapsOnLogOutLogOutOnce() {
        open()
        val row = row("Log Out")
        tapQuickly(row, row)
        assertEquals(PreLoginActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertFalse(preferences.getBoolean("isLoggedIn", true))
    }

    @Test
    fun twoQuickTapsOpenOneScreen() {
        open()
        tapQuickly(row("Change email"), row("Change email"))
        assertEquals(ChangeEmailActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        assertNull(shadowOf(activity).nextStartedActivity)
        tapQuickly(row("Change Password"), row("Change email"))
        assertEquals(ChangePasswordActivity::class.java.name, shadowOf(activity).nextStartedActivity.component!!.className)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    // What the screen before hears

    @Test
    fun saysThatTheProfileWasChanged() {
        open()
        editProfile(Activity.RESULT_OK)
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
        editProfile(Activity.RESULT_CANCELED)
        assertEquals("once is enough", Activity.RESULT_OK, shadowOf(activity).resultCode)

        scenario.recreate()
        scenario.onActivity { activity = it }
        settle()
        assertEquals(Activity.RESULT_OK, shadowOf(activity).resultCode)
    }

    @Test
    fun saysNothingWhenTheProfileIsTheSame() {
        open()
        editProfile(Activity.RESULT_CANCELED)
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    /** And it doesn't count as a changed profile. */
    @Test
    fun aPictureThatIsPickedInTheChatReachesIt() {
        open()
        tap(row("Talk to Us"))
        val chat = chat()!!
        val picture = Uri.parse("content://pictures/1")
        @Suppress("DEPRECATION")
        chat.startActivityForResult(Intent("pick"), ReflectionHelpers.getStaticField(ChatFragment::class.java, "ATTACH_PHOTO_OR_IMAGE"))
        shadowOf(activity).receiveResult(
            shadowOf(activity).nextStartedActivity, Activity.RESULT_OK,
            Intent().putExtra("type", CameraActivity.IMAGE).putExtra("image", picture).putExtra("title", "Hi"),
        )
        settle()
        assertEquals(picture, ReflectionHelpers.getField(chat, "mImageUri"))
        assertEquals("Hi", ReflectionHelpers.getField(chat, "mMessageText"))
        assertEquals(Activity.RESULT_CANCELED, shadowOf(activity).resultCode)
    }

    private fun editProfile(result: Int) {
        tap(row("Edit Profile"))
        shadowOf(activity).receiveResult(shadowOf(activity).nextStartedActivity, result, null)
    }

    // Made again

    @Test
    fun staysAtItsPlaceWhenItIsMadeAgain() {
        open()
        scrollToTheEnd()
        val place = row("About")
        scenario.recreate()
        scenario.onActivity { activity = it }
        settle()
        assertEquals(place, place("About"))
        assertEquals(ROWS, all())
    }

    // The look

    @Test
    fun whereTheRowsAre() {
        open()
        assertEquals(
            """
            Settings 198-401
            ACCOUNT [44,198][1036,251]
            Edit Profile [0,254][1080,401] [44,298][256,357]
            Change email [0,404][1080,551] [44,448][312,507]
            Change Phone Number [0,554][1080,701] [44,598][496,657]
            Change Password [0,704][1080,851] [44,748][400,807]
            Manage Account [0,854][1080,1001] [44,898][375,957]
            SUPPORT [44,1048][1036,1101]
            Notification Settings [0,1104][1080,1251] [44,1148][441,1207]
            Content Settings [0,1254][1080,1401] [44,1298][368,1357]
            Talk to Us [0,1404][1080,1551] [44,1448][238,1507]
            Give Feedback [0,1554][1080,1701] [44,1598][329,1657]
            Attributions [0,1704][1080,1851] [44,1748][273,1807]
            Privacy [44,1898][1036,1951]
            Privacy Policy [0,1954][1080,2101] [44,1998][317,2057]
            Terms of Service [0,2104][1080,2251] [44,2148][373,2207]
            lines [401, 402, 403, 551, 552, 553, 701, 702, 703, 851, 852, 853, 1251, 1252, 1253, 1401, 1402, 1403, 1551, 1552, 1553, 1701, 1702, 1703, 2101, 2102, 2103]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    fun whereTheRowsAreAtTheEnd() {
        preferences.edit().putBoolean("isStaff", true).commit()
        open()
        scrollToTheEnd()
        assertEquals(
            """
            Settings 198-401
            Change Phone Number [0,40][1080,187] [44,84][496,143]
            Change Password [0,190][1080,337] [44,234][400,293]
            Manage Account [0,340][1080,487] [44,384][375,443]
            SUPPORT [44,534][1036,587]
            Notification Settings [0,590][1080,737] [44,634][441,693]
            Content Settings [0,740][1080,887] [44,784][368,843]
            Talk to Us [0,890][1080,1037] [44,934][238,993]
            Give Feedback [0,1040][1080,1187] [44,1084][329,1143]
            Attributions [0,1190][1080,1337] [44,1234][273,1293]
            Privacy [44,1384][1036,1437]
            Privacy Policy [0,1440][1080,1587] [44,1484][317,1543]
            Terms of Service [0,1590][1080,1737] [44,1634][373,1693]
            Log Out [0,1840][1080,1987] [44,1884][197,1943]
            About [0,1990][1080,2190] [44,2034][161,2093]
            Change College [0,2193][1080,2340] [44,2237][351,2296]
            lines [187, 188, 189, 337, 338, 339, 737, 738, 739, 887, 888, 889, 1037, 1038, 1039, 1187, 1188, 1189, 1587, 1588, 1589, 1987, 1988, 1989, 2190, 2191, 2192]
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
            Settings 198-401
            ACCOUNT [44,198][1036,295]
            Edit Profile [0,298][1080,489] [44,342][415,445]
            Change email [0,492][1080,683] [44,536][513,639]
            Change Phone Number [0,686][1080,877] [44,730][837,833]
            Change Password [0,880][1080,1071] [44,924][665,1027]
            Manage Account [0,1074][1080,1265] [44,1118][625,1221]
            SUPPORT [44,1312][1036,1409]
            Notification Settings [0,1412][1080,1603] [44,1456][744,1559]
            Content Settings [0,1606][1080,1797] [44,1650][616,1753]
            Talk to Us [0,1800][1080,1991] [44,1844][382,1947]
            Give Feedback [0,1994][1080,2185] [44,2038][543,2141]
            Attributions [0,2188][1080,2379] [44,2232][445,2335]
            lines [489, 490, 491, 683, 684, 685, 877, 878, 879, 1071, 1072, 1073, 1603, 1604, 1605, 1797, 1798, 1799, 1991, 1992, 1993, 2185, 2186, 2187]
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
            Settings 108-220
            ACCOUNT [24,108][456,137]
            Edit Profile [0,139][480,220] [24,163][141,196]
            Change email [0,222][480,303] [24,246][170,279]
            Change Phone Number [0,305][480,386] [24,329][270,362]
            Change Password [0,388][480,469] [24,412][217,445]
            Manage Account [0,471][480,552] [24,495][206,528]
            SUPPORT [24,578][456,607]
            Notification Settings [0,609][480,690] [24,633][242,666]
            Content Settings [0,692][480,773] [24,716][202,749]
            lines [220, 221, 303, 304, 386, 387, 469, 470, 690, 691]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    @Config(qualifiers = SMALL_PHONE)
    fun theLargestFontOnASmallPhone() {
        RuntimeEnvironment.setFontScale(2f)
        open()
        assertEquals(
            """
            Settings 108-220
            ACCOUNT [24,108][456,161]
            Edit Profile [0,163][480,268] [24,187][226,244]
            Change email [0,270][480,375] [24,294][278,351]
            Change Phone Number [0,377][480,482] [24,401][455,458]
            Change Password [0,484][480,589] [24,508][364,565]
            Manage Account [0,591][480,696] [24,615][341,672]
            lines [268, 269, 375, 376, 482, 483, 589, 590]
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
            Settings 679-882
            ACCOUNT [44,198][1036,251]
            Edit Profile [0,254][1080,401] [824,298][1036,357]
            Change email [0,404][1080,551] [768,448][1036,507]
            Change Phone Number [0,554][1080,701] [584,598][1036,657]
            Change Password [0,704][1080,851] [680,748][1036,807]
            Manage Account [0,854][1080,1001] [705,898][1036,957]
            SUPPORT [44,1048][1036,1101]
            Notification Settings [0,1104][1080,1251] [639,1148][1036,1207]
            Content Settings [0,1254][1080,1401] [712,1298][1036,1357]
            Talk to Us [0,1404][1080,1551] [842,1448][1036,1507]
            Give Feedback [0,1554][1080,1701] [751,1598][1036,1657]
            Attributions [0,1704][1080,1851] [807,1748][1036,1807]
            Privacy [44,1898][1036,1951]
            Privacy Policy [0,1954][1080,2101] [763,1998][1036,2057]
            Terms of Service [0,2104][1080,2251] [707,2148][1036,2207]
            lines [401, 402, 403, 551, 552, 553, 701, 702, 703, 851, 852, 853, 1251, 1252, 1253, 1401, 1402, 1403, 1551, 1552, 1553, 1701, 1702, 1703, 2101, 2102, 2103]
            """.trimIndent(),
            look(),
        )
    }

    @Test
    fun theColors() {
        open()
        scrollToTheEnd()
        val drawn = draw()
        val words = listOf("Privacy", "Terms of Service", "Log Out", "About").map { darkest(drawn, text(it)) }
        val version = text("About").run { Rect(left, bottom + 5, right, bottom + 45) }
        val background = listOf(drawn.getPixel(5, 5), drawn.getPixel(5, drawn.height - 5))
        assertEquals("52B9F4, 212121, CC0000, 212121, 666666, 173856, FFFFFF", (words + darkest(drawn, version) + background).joinToString { hex(it) })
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

    private fun open() {
        scenario = ActivityScenario.launch(SettingActivity::class.java)
        scenario.onActivity { activity = it }
        settle()
    }

    private fun chat() = activity.supportFragmentManager.findFragmentByTag("Chat")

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

    /** The bar, what is in sight of each row and heading, and the lines between them. */
    private fun look(): String {
        val drawn = draw()
        // Next to the words, and not where the scroll bar is
        val lines = (0 until drawn.height).filter { y -> listOf(25, 2).all { hex(drawn.getPixel(drawn.width / it, y)) == "E0E0E0" } }
        return buildList {
            add(text(title()).run { "${title()} $left-$right" })
            inSight().forEach { add(if (it in HEADINGS) "$it ${text(it).toShortString()}" else "$it ${place(it).toShortString()} ${text(it).toShortString()}") }
            add("lines $lines")
        }.joinToString("\n")
    }

    /** Where this row is, once it is in sight. */
    private fun row(name: String): Rect {
        if (name !in inSight() || place(name).bottom > activity.window.decorView.height) scrollToTheEnd()
        return place(name)
    }

    // Helpers for how this screen is made

    private fun settle() {
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
        rule.waitForIdle()
    }

    private fun SemanticsNode.place(): Rect {
        val at = positionInWindow.round()
        return Rect(at.x, at.y, at.x + size.width, at.y + size.height)
    }

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text)?.first()?.text.orEmpty()

    private fun arrowNode() = rule.onNode(expectValue(SemanticsProperties.Role, Role.Button)).fetchSemanticsNode()

    private fun arrow() = arrowNode().place()

    private fun arrowLabel() = arrowNode().config[SemanticsProperties.ContentDescription].single()

    private fun title() = "Settings".also { rule.onNodeWithText(it).assertExists() }

    private fun list() = rule.onNode(hasScrollAction())

    private fun scrollToTheEnd() {
        scenario.onActivity { list().fetchSemanticsNode().config[SemanticsActions.ScrollBy].action!!(0f, 99_999f) }
        settle()
    }

    /** Every row and heading, in their order. */
    private fun rows(): List<Pair<String, SemanticsNode>> =
        list().fetchSemanticsNode().children.map { it.words() to it }.filter { it.first.isNotEmpty() }

    private fun all(): List<String> = rows().map { it.first }

    private fun inSight(): List<String> = rows().filter { (_, row) ->
        row.place().run { bottom > arrow().bottom && top < activity.window.decorView.height }
    }.map { it.first }

    private fun place(name: String) = rows().single { it.first == name }.second.place()

    private fun text(name: String) = rule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().place()

    private fun views(parent: View = activity.window.decorView): List<View> =
        listOf(parent) + if (parent is ViewGroup) (0 until parent.childCount).flatMap { views(parent.getChildAt(it)) } else emptyList()
}

private const val PHONE = "w393dp-h851dp-port-440dpi"
private const val SMALL_PHONE = "w320dp-h480dp-port-hdpi"
private val HEADINGS = listOf("ACCOUNT", "SUPPORT", "Privacy")
private val ROWS = listOf(
    "ACCOUNT", "Edit Profile", "Change email", "Change Phone Number", "Change Password", "Manage Account",
    "SUPPORT", "Notification Settings", "Content Settings", "Talk to Us", "Give Feedback", "Attributions",
    "Privacy", "Privacy Policy", "Terms of Service",
    "Log Out", "About",
)
