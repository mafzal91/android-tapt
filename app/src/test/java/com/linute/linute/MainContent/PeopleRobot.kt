package com.linute.linute.MainContent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.unit.round
import androidx.core.content.ContextCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ApplicationProvider
import androidx.viewpager.widget.ViewPager
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.android.material.tabs.TabLayout
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.FakePictures
import com.linute.linute.UtilsAndHelpers.RoundImageView
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Opens a page with lists of people in the main screen, and finds, reads and taps what is on it. Find
 * Friends still has the old views, the friends list is made with Compose.
 */
class PeopleRobot(private val server: FakeServer, private val pictures: FakePictures) : ExternalResource() {

    private lateinit var controller: ActivityController<MainActivity>
    lateinit var main: MainActivity
        private set

    private val compose = createEmptyComposeRule()

    override fun apply(base: Statement, description: Description) = compose.apply(super.apply(base, description), description)

    override fun after() {
        if (::controller.isInitialized) controller.pause().stop().destroy()
        TaptSocket.clear()
    }

    /** Without the page, and with nothing on the way from the feed below it. */
    fun start() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true)
            .putString("collegeId", "campus").putString("collegeName", "College").commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        TaptSocket.clear()
        show(Robolectric.buildActivity(MainActivity::class.java).setup())
        ShadowToast.reset()
        pictures.asked.clear()
    }

    private fun show(controller: ActivityController<MainActivity>) {
        this.controller = controller
        main = controller.get()
        answers()
    }

    fun open(page: Fragment) {
        start()
        main.addFragmentToContainer(page)
        answers()
    }

    fun page(): Fragment = main.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)!!

    fun back() {
        main.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    fun leave() {
        controller.pause()
        settle()
    }

    fun comeBack() {
        controller.resume()
        settle()
    }

    fun toast(): String? = ShadowToast.getTextOfLatestToast()

    /** Until everything that was asked for is there. */
    fun answers() = waitFor { server.isDone }

    fun waitFor(what: () -> Boolean) {
        settle()
        val end = System.nanoTime() + 10_000_000_000
        while (!what()) {
            assertTrue("it never happened", System.nanoTime() < end)
            Thread.sleep(5)
            settle()
        }
        settle()
    }

    fun settle() {
        ShadowLooper.idleMainLooper(400, TimeUnit.MILLISECONDS)
        if (isCompose()) compose.waitForIdle() // without Compose it would wait two seconds
    }

    private fun isCompose() = views(main.window.decorView).any { it is ViewRootForTest }

    // Fingers

    /** On the middle of this place, a moment after the last one or it would be a double tap. */
    fun tap(place: Rect) = swipe(place.centerX(), place.centerY(), place.centerX(), place.centerY())

    fun swipe(fromX: Int, fromY: Int, toX: Int, toY: Int) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        val down = SystemClock.uptimeMillis()
        fun touch(action: Int, part: Float) {
            val event = MotionEvent.obtain(
                down, SystemClock.uptimeMillis(), action, fromX + (toX - fromX) * part, fromY + (toY - fromY) * part, 0,
            )
            main.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        touch(MotionEvent.ACTION_DOWN, 0f)
        if (fromX != toX || fromY != toY) for (step in 1..10) {
            ShadowLooper.idleMainLooper(16, TimeUnit.MILLISECONDS)
            touch(MotionEvent.ACTION_MOVE, step / 10f)
        }
        touch(MotionEvent.ACTION_UP, 1f)
        rest()
    }

    /** What was pushed comes to rest. Pages, lists and the menu only move on while they are drawn. */
    private fun rest() = repeat(10) {
        ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS)
        draw()
        if (isCompose()) compose.waitForIdle()
    }

    fun nextTab() = screen().run { swipe(right - 20, bottom - 20, left + 20, bottom - 20) }

    fun dragList() = screen().run { swipe(centerX(), centerY() + 100, centerX(), centerY()) }

    // What is drawn

    fun screen() = page().requireView().place()

    fun draw(): Bitmap {
        val view = main.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    fun color(x: Int, y: Int) = "%08X".format(draw().getPixel(x, y))

    /** Which of these icons is drawn in the middle of this place, give or take a pixel. */
    private fun icon(place: Rect, vararg icons: Pair<String, Int>): String? {
        val screen = draw()
        val background = screen.getPixel(place.left, place.top)
        return icons.firstOrNull { (_, id) ->
            val drawable = ContextCompat.getDrawable(main, id)!!
            val icon = Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
            icon.eraseColor(background)
            drawable.setBounds(0, 0, icon.width, icon.height)
            drawable.draw(Canvas(icon))
            val left = place.centerX() - icon.width / 2
            val top = place.centerY() - icon.height / 2
            (-1..1).any { x -> (-1..1).any { y -> looksLike(screen, icon, left + x, top + y, background) } }
        }?.first
    }

    private fun looksLike(screen: Bitmap, icon: Bitmap, left: Int, top: Int, background: Int): Boolean {
        var different = 0
        var ink = 0
        for (y in 0 until icon.height) for (x in 0 until icon.width) {
            val a = icon.getPixel(x, y)
            val b = screen.getPixel(left + x, top + y)
            if (a != background) ink++
            if (abs(Color.red(a) - Color.red(b)) + abs(Color.green(a) - Color.green(b)) > 60) different++
        }
        return different < ink / 20
    }

    fun keyboard() = shadowOf(main.getSystemService(InputMethodManager::class.java)).isSoftInputVisible

    fun drawerLock() = main.findViewById<DrawerLayout>(R.id.mainActivity_drawerLayout).getDrawerLockMode(android.view.Gravity.LEFT)

    fun isDrawerOpen() = main.findViewById<DrawerLayout>(R.id.mainActivity_drawerLayout).isDrawerOpen(android.view.Gravity.LEFT)

    fun views(parent: View = page().requireView()): List<View> =
        listOf(parent) + if (parent is ViewGroup) (0 until parent.childCount).flatMap { views(parent.getChildAt(it)) } else emptyList()

    fun View.place(): Rect {
        val at = IntArray(2).also { getLocationInWindow(it) }
        return Rect(at[0], at[1], at[0] + width, at[1] + height)
    }

    // What is made with Compose

    private fun nodes(): List<SemanticsNode> = views().filter { it is ViewRootForTest }
        .flatMap { (it as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    private fun SemanticsNode.place(): Rect {
        val at = positionInWindow.round()
        return Rect(at.x, at.y, at.x + size.width, at.y + size.height)
    }

    private fun SemanticsNode.role() = config.getOrNull(SemanticsProperties.Role)

    private fun SemanticsNode.text() = config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString { it.text }

    /** Not on the page beside it. */
    private fun isInSight(place: Rect) = place.left >= 0 && place.right <= main.window.decorView.width

    // The bar and the tabs

    private fun arrow() = nodes().first { it.role() == Role.Button }

    fun barPlace() = if (isCompose()) arrow().place().run { Rect(0, top, main.window.decorView.width, bottom) } else oldBar().place()

    fun title() = if (isCompose()) nodes().first { it.text().isNotEmpty() && barPlace().contains(it.place()) }.text() else oldBar().title.toString()

    fun tapNavigation() = tap(navigation())

    private fun navigation() = if (isCompose()) arrow().place() else oldNavigation().place()

    /** "back", "menu" or "menu with a dot". */
    fun navigationIcon() = icon(
        navigation(),
        "back" to R.drawable.ic_action_navigation_arrow_back_inverted,
        "menu" to R.drawable.ic_action_navigation_menu,
        "menu with a dot" to R.drawable.nav_icon,
    )

    private fun tabs() = nodes().filter { it.role() == Role.Tab }

    /** Their names, with a star at the one that is open. */
    fun tabNames(): List<String> =
        if (isCompose()) tabs().map { it.text() + if (it.config[SemanticsProperties.Selected]) "*" else "" } else oldTabNames()

    fun tapTab(name: String) = tap(if (isCompose()) tabs().first { it.text() == name }.place() else oldTab(name))

    // The search

    private fun field() = views().first { it is EditText } as EditText

    fun searchPlace() = field().place()

    fun searchText() = field().text.toString()

    fun type(text: String) {
        connection().commitText(text, 1)
        ShadowLooper.idleMainLooper()
    }

    fun clear() {
        connection().deleteSurroundingText(100, 100)
        ShadowLooper.idleMainLooper()
    }

    fun tapSearchKey() {
        connection().performEditorAction(EditorInfo.IME_ACTION_SEARCH)
        ShadowLooper.idleMainLooper()
    }

    private fun connection(): InputConnection {
        if (!field().hasFocus()) tap(searchPlace())
        return main.window.decorView.findFocus()!!.onCreateInputConnection(EditorInfo())!!
    }

    /** What the keyboard is told: which keys it shows, and what its last key does. */
    fun keyboardKind(): String {
        if (!field().hasFocus()) tap(searchPlace())
        val info = EditorInfo()
        main.window.decorView.findFocus()!!.onCreateInputConnection(info)
        return "%X %X".format(info.inputType, info.imeOptions and EditorInfo.IME_MASK_ACTION)
    }

    // The list that is open

    private fun list() = nodes().first { SemanticsProperties.VerticalScrollAxisRange in it.config && isInSight(it.place()) }

    private fun rows() = list().children.filter { it.layoutInfo.isPlaced && it.role() == null && SemanticsActions.OnClick in it.config }
        .sortedBy { it.place().top }

    /** The words of each row that is on the screen. */
    fun people(): List<String> = if (isCompose()) rows().map { it.text() } else oldPeople()

    fun row(person: String) = if (isCompose()) rows().first { it.text() == person }.place() else oldRow(person).place()

    fun picture(person: String) = row(person).let { row ->
        views().filter { it is RoundImageView }.map { it.place() }.first { row.contains(it) }
    }

    /** "add" or "message". */
    fun button(person: String) = icon(oldButton(person), "add" to R.drawable.add_friend, "message" to R.drawable.message_friend)

    fun tapButton(person: String) = tap(oldButton(person))

    fun scrollToTheEnd() = repeat(3) { scroll(99_999) }

    fun scrollToTheTop() = scroll(-99_999)

    private fun scroll(y: Int) {
        if (isCompose()) list().config[SemanticsActions.ScrollBy].action!!(0f, y.toFloat()) else recycler().scrollBy(0, y)
        settle()
    }

    private fun wheels() = views().filter { it is ProgressBar && it.isShown }.map { it.place() }.filter(::isInSight)

    private fun Rect.isSmall() = height() < 40 * main.resources.displayMetrics.density

    /** The wheel below the last person. */
    fun hasSmallWheel() = wheels().any { it.isSmall() }

    /** The wheel of the whole page. */
    fun wheel() = wheels().firstOrNull { !it.isSmall() }

    /** The button below the last person. */
    fun reload() = if (isCompose()) nodes().firstOrNull { it.text() == "Reload" }?.place() else oldReload()

    private fun notes() = list().run {
        nodes().filter { it.text().isNotEmpty() && it.place().top >= place().top && isInSight(it.place()) && it !in children }
    }

    /** What else is written on the page. */
    fun words(): List<String> = if (isCompose()) notes().map { it.text() } else oldNotes().map { it.text.toString().trim() }

    fun tapWords(text: String) =
        tap(if (isCompose()) notes().first { it.text() == text }.place() else oldNotes().first { it.text.toString() == text }.place())

    // The old views

    private fun oldBar() = views().first { it is Toolbar } as Toolbar

    private fun oldNavigation() = views(oldBar()).first { it is ImageView && it.isClickable }

    private fun oldTabs() = views().firstOrNull { it is TabLayout && it.isShown } as TabLayout?

    private fun oldTabNames(): List<String> = oldTabs()?.run {
        (0 until tabCount).map { getTabAt(it)!!.run { "$text" + if (isSelected) "*" else "" } }
    }.orEmpty()

    private fun oldTab(name: String) = oldTabs()!!.run {
        (0 until tabCount).map { getTabAt(it)!! }.first { it.text == name }.view.place()
    }

    private fun oldList(): View {
        val pager = views().first { it is ViewPager } as ViewPager
        return (0 until pager.childCount).map { pager.getChildAt(it) }.first { it.place().left == pager.place().left }
    }

    private fun recycler() = views(oldList()).first { it is RecyclerView } as RecyclerView

    private fun oldRows() = (0 until recycler().childCount).map { recycler().getChildAt(it) }
        .filter { row -> views(row).any { it is TextView && it !is Button && it.isShown } }

    private fun words(view: View) = views(view).filter { it is TextView && it.isShown && it !is Button }.map { (it as TextView).text.toString() }

    private fun oldPeople(): List<String> = oldRows().map { words(it).filter(String::isNotEmpty).joinToString() }

    private fun oldRow(person: String) = oldRows().first { words(it).first() == person }

    private fun oldButton(person: String) = views(oldRow(person)).last { it is ImageView }.place()

    private fun oldReload() = views(recycler()).firstOrNull { it is Button && it.isShown }?.place()

    private fun oldNotes() = views(oldList()).filter { it !in views(recycler()) && it is TextView && it.isShown }.map { it as TextView }

    companion object {
        const val NO_CONNECTION = "Could not connect with server"
        const val SERVER_ERROR = "Error communicating with server. Please try again."
    }
}
