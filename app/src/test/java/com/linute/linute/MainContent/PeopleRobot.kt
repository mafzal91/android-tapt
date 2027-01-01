package com.linute.linute.MainContent

import android.content.Context
import android.graphics.Rect
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ProgressBar
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.FakePictures
import com.linute.linute.UtilsAndHelpers.RoundImageView
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast

/** Opens a page with lists of people in the main screen, and finds, reads and taps what is on it. */
class PeopleRobot(server: FakeServer, private val pictures: FakePictures) : ScreenRobot({ server.isDone }) {

    /** Without the page, and with nothing on the way from the feed below it. */
    fun start() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true)
            .putString("collegeId", "campus").putString("collegeName", "College").commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        TaptSocket.clear()
        show(Robolectric.buildActivity(MainActivity::class.java).setup().windowFocusChanged(true))
        ShadowToast.reset()
        pictures.asked.clear()
    }

    fun open(page: Fragment) {
        start()
        main.addFragmentToContainer(page)
        answers()
    }

    fun nextTab() = screen().run { swipe(right - 20, bottom - 20, left + 20, bottom - 20) }

    fun dragList() = screen().run { swipe(centerX(), centerY() + 100, centerX(), centerY()) }

    // What is drawn

    fun keyboard() = shadowOf(main.getSystemService(InputMethodManager::class.java)).isSoftInputVisible

    fun drawerLock() = main.findViewById<DrawerLayout>(R.id.mainActivity_drawerLayout).getDrawerLockMode(android.view.Gravity.LEFT)

    fun isDrawerOpen() = main.findViewById<DrawerLayout>(R.id.mainActivity_drawerLayout).isDrawerOpen(android.view.Gravity.LEFT)

    /** Not on the page beside it. */
    private fun isInSight(place: Rect) = place.left >= 0 && place.right <= main.window.decorView.width

    // The bar and the tabs

    private fun arrow() = nodes().filter { it.role() == Role.Button }.minBy { it.place().top }

    fun barPlace() = arrow().place().run { Rect(0, top, main.window.decorView.width, bottom) }

    fun title() = nodes().first { it.text().isNotEmpty() && barPlace().contains(it.place()) }.text()

    fun tapNavigation() = tap(navigation())

    private fun navigation() = arrow().place()

    /** "back", "menu" or "menu with a dot". */
    fun navigationIcon() = icon(
        navigation(),
        "back" to R.drawable.ic_action_navigation_arrow_back_inverted,
        "menu" to R.drawable.ic_action_navigation_menu,
        "menu with a dot" to R.drawable.nav_icon,
    )

    private fun tabs() = nodes().filter { it.role() == Role.Tab }

    /** Their names, with a star at the one that is open. */
    fun tabNames(): List<String> = tabs().map { it.text() + if (it.config[SemanticsProperties.Selected]) "*" else "" }

    fun tapTab(name: String) = tap(tabs().first { it.text() == name }.place())

    // The search

    private fun field() = nodes().first { SemanticsProperties.EditableText in it.config }

    fun searchPlace() = field().place()

    fun searchText() = field().config[SemanticsProperties.EditableText].text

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
        if (field().config.getOrNull(SemanticsProperties.Focused) != true) tap(searchPlace())
        return main.window.decorView.findFocus()!!.onCreateInputConnection(EditorInfo())!!
    }

    /** What the keyboard is told: which keys it shows, and what its last key does. */
    fun keyboardKind(): String {
        if (field().config.getOrNull(SemanticsProperties.Focused) != true) tap(searchPlace())
        val info = EditorInfo()
        main.window.decorView.findFocus()!!.onCreateInputConnection(info)
        return "%X %X".format(info.inputType, info.imeOptions and EditorInfo.IME_MASK_ACTION)
    }

    // The list that is open

    private fun list() = nodes().first { SemanticsProperties.VerticalScrollAxisRange in it.config && isInSight(it.place()) }

    private fun rows() = list().children.filter { it.layoutInfo.isPlaced && it.role() == null && SemanticsActions.OnClick in it.config }
        .sortedBy { it.place().top }

    /** The words of each row that is on the screen. */
    fun people(): List<String> = rows().map { it.text() }

    private fun rowOf(person: String) = rows().first { it.config[SemanticsProperties.Text].first().text == person }

    fun row(person: String) = rowOf(person).place()

    fun picture(person: String) = row(person).let { row ->
        views().filter { it is RoundImageView }.map { it.place() }.first { row.contains(it) }
    }

    /** "add" or "message". */
    fun button(person: String) = icon(buttonPlace(person), "add" to R.drawable.add_friend, "message" to R.drawable.message_friend)

    fun tapButton(person: String) = tap(buttonPlace(person))

    private fun buttonPlace(person: String) = rowOf(person).children.single { SemanticsActions.OnClick in it.config }.place()

    fun scrollToTheEnd() = repeat(3) { scroll(99_999) }

    fun scrollToTheTop() = scroll(-99_999)

    private fun scroll(y: Int) {
        list().config[SemanticsActions.ScrollBy].action!!(0f, y.toFloat())
        settle()
    }

    private fun wheels() = views().filter { it is ProgressBar && it.isShown }.map { it.place() }.filter(::isInSight)

    private fun Rect.isSmall() = height() < 40 * main.resources.displayMetrics.density

    /** The wheel below the last person. */
    fun hasSmallWheel() = wheels().any { it.isSmall() }

    /** The wheel of the whole page. */
    fun wheel() = wheels().firstOrNull { !it.isSmall() }

    /** The button below the last person. */
    fun reload() = nodes().firstOrNull { it.text() == "Reload" }?.place()

    private fun notes() = list().run {
        nodes().filter { it.text().isNotEmpty() && it.place().top >= place().top && isInSight(it.place()) && children.none { row -> row.id == it.id } }
    }

    /** What else is written on the page. */
    fun words(): List<String> = notes().map { it.text() }

    fun tapWords(text: String) = tap(notes().first { it.text() == text }.place())

    companion object {
        const val NO_CONNECTION = "Could not connect with server"
        const val SERVER_ERROR = "Error communicating with server. Please try again."
    }
}
