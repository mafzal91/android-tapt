package com.linute.linute.MainContent.Settings

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.view.inspector.WindowInspector
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.widget.Toolbar
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.round
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.linute.linute.API.FakeServer
import com.linute.linute.Socket.TaptSocket
import org.junit.Assert.assertTrue
import org.junit.rules.ExternalResource
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.TimeUnit

/** Opens Edit Profile and its pages, and finds, reads and taps what is on them. */
class EditProfileRobot : ExternalResource() {

    private var scenario: ActivityScenario<EditProfileInfoActivity>? = null
    lateinit var activity: EditProfileInfoActivity
        private set

    private val compose = createEmptyComposeRule()

    override fun apply(base: Statement, description: Description) = compose.apply(super.apply(base, description), description)

    override fun after() {
        close()
        TaptSocket.clear()
    }

    fun open() {
        scenario = ActivityScenario.launch(EditProfileInfoActivity::class.java)
        scenario!!.onActivity { activity = it }
        settle()
    }

    /** From the list, with a tap on its row. */
    fun open(page: String) {
        open()
        tap(row(page))
        check(title() == page) { "$page did not open" }
    }

    fun makeAgain() {
        scenario!!.recreate()
        scenario!!.onActivity { activity = it }
        settle()
    }

    fun close() {
        scenario?.close()
        scenario = null
    }

    fun back() {
        activity.onBackPressedDispatcher.onBackPressed()
        settle()
    }

    /** As when another app is opened: Android saves the state of the screen. */
    fun leave() {
        scenario!!.moveToState(Lifecycle.State.CREATED)
        InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(activity, Bundle())
        settle()
    }

    fun comeBack() {
        scenario!!.moveToState(Lifecycle.State.RESUMED)
        settle()
    }

    fun toast(): String? = ShadowToast.getTextOfLatestToast()

    fun waitFor(what: () -> Boolean) {
        val end = System.nanoTime() + 10_000_000_000
        while (!what()) {
            assertTrue("it never happened", System.nanoTime() < end)
            Thread.sleep(5)
            settle()
        }
    }

    /** A finger on the middle of this place, a moment after the last one or it would be a double tap. */
    fun tap(place: Rect) {
        ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS)
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, place.exactCenterX(), place.exactCenterY(), 0)
            activity.window.decorView.dispatchTouchEvent(event)
            event.recycle()
        }
        settle()
    }

    fun result() = shadowOf(activity).resultCode

    // What is drawn

    fun draw(): Bitmap {
        val view = activity.window.decorView
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    /** Where something else than white is drawn in this part of the screen. */
    fun ink(part: Rect = Rect(0, toolbar().bottom, activity.window.decorView.width, activity.window.decorView.height)): Rect {
        val drawn = draw()
        val ink = Rect()
        for (y in part.top until part.bottom) for (x in part.left until part.right) {
            if (drawn.getPixel(x, y) != Color.WHITE) ink.union(x, y, x + 1, y + 1)
        }
        return ink
    }

    fun color(x: Int, y: Int) = "%06X".format(draw().getPixel(x, y) and 0xFFFFFF)

    /** Where the window with the words under the red mark is, or null when there is none. */
    fun bubble(): Rect? {
        val view = WindowInspector.getGlobalWindowViews().firstOrNull { it !== activity.window.decorView && it.isShown }
        val at = view?.layoutParams as? WindowManager.LayoutParams ?: return null
        return Rect(at.x, at.y, at.x + view.width, at.y + view.height)
    }

    fun keyboard() = shadowOf(activity.getSystemService(InputMethodManager::class.java)).isSoftInputVisible

    // The frame, which stays as it is

    fun settle() {
        ShadowLooper.idleMainLooper(300, TimeUnit.MILLISECONDS)
        if (views().any { it is ViewRootForTest }) compose.waitForIdle() // without Compose it would wait two seconds
    }

    fun views(parent: View = activity.window.decorView): List<View> =
        listOf(parent) + if (parent is ViewGroup) (0 until parent.childCount).flatMap { views(parent.getChildAt(it)) } else emptyList()

    fun View.place(): Rect {
        val at = IntArray(2).also { getLocationInWindow(it) }
        return Rect(at[0], at[1], at[0] + width, at[1] + height)
    }

    private fun bar() = views().first { it is Toolbar } as Toolbar

    fun toolbar() = bar().place()

    fun title() = bar().title.toString()

    fun arrow() = views(bar()).first { it.isClickable }.place()

    // What is made with Compose

    private fun nodes(): List<SemanticsNode> = views().filter { it is ViewRootForTest && it.isShown }
        .flatMap { (it as ViewRootForTest).semanticsOwner.getAllSemanticsNodes(mergingEnabled = true) }

    private fun SemanticsNode.words() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun SemanticsNode.place(): Rect {
        val at = positionInWindow.round()
        return Rect(at.x, at.y, at.x + size.width, at.y + size.height)
    }

    // The list

    private fun list() = nodes().first { SemanticsActions.ScrollBy in it.config }

    private fun rowNode(name: String) = list().children.first { it.words().firstOrNull() == name }

    /** Where this row is, once it is in sight. */
    fun row(name: String): Rect {
        if (rowNode(name).place().bottom > activity.window.decorView.height) scrollToTheEnd()
        return rowNode(name).place()
    }

    /** The words under the name of a row. */
    fun note(name: String) = rowNode(name).words().getOrNull(1)

    /** Every heading, and every row with its words and its place. */
    fun rows(): List<String> = list().children.filter { it.words().isNotEmpty() }.map {
        if (SemanticsActions.OnClick in it.config) "${it.words()} ${it.place().top}-${it.place().bottom}"
        else it.words().single()
    }

    fun scrollToTheEnd() {
        list().config[SemanticsActions.ScrollBy].action!!(0f, 99_999f)
        settle()
    }

    // The pages

    private fun button() = nodes().firstOrNull { it.words() == listOf("Save Changes") }?.place()

    fun buttonPlace() = button()!!

    fun hasButton() = button() != null

    fun save() = tap(buttonPlace())

    fun progressPlace() = views().firstOrNull { it is ProgressBar && it.isShown }?.place()

    /** The field with this hint. */
    private fun field(hint: String) = nodes().first { SemanticsProperties.EditableText in it.config && hint in it.words() }

    fun fieldPlace(hint: String) = field(hint).place()

    fun text(hint: String) = field(hint).config[SemanticsProperties.EditableText].text

    fun cursor(hint: String) = field(hint).config[SemanticsProperties.TextSelectionRange].run { check(collapsed); start }

    fun error(hint: String): String? = field(hint).config.getOrNull(SemanticsProperties.Error)

    fun inUse(hint: String) = field(hint).config.getOrNull(SemanticsProperties.Focused) == true

    private fun input(hint: String): InputConnection {
        if (!inUse(hint) || !activity.window.decorView.findFocus().onCheckIsTextEditor()) tap(fieldPlace(hint))
        return activity.window.decorView.findFocus()!!.onCreateInputConnection(EditorInfo())
    }

    fun tapWithTalkBack(hint: String) {
        field(hint).config[SemanticsActions.OnClick].action!!()
        settle()
    }

    /** What the keyboard is told about the field: which keys it shows, and what its last key does. */
    fun keyboardKind(hint: String): String {
        if (!inUse(hint)) tap(fieldPlace(hint))
        val info = EditorInfo()
        activity.window.decorView.findFocus()!!.onCreateInputConnection(info)
        return "%X %X".format(info.inputType, info.imeOptions)
    }

    /** As a keyboard on the screen does it. */
    fun type(hint: String, text: String) {
        input(hint).commitText(text, 1)
        settle()
    }

    fun clear(hint: String) {
        input(hint).deleteSurroundingText(1000, 1000)
        settle()
    }
}

const val EDIT_PHONE = "w393dp-h851dp-port-440dpi"
const val SMALL_EDIT_PHONE = "w320dp-h480dp-port-hdpi"
