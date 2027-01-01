package com.linute.linute.MainContent.Global

import android.view.View
import android.view.animation.AnimationUtils
import androidx.drawerlayout.widget.DrawerLayout
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.TutorialAnimations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/**
 * The button of an empty feed. The first time a dot shows the way to Hottest through the menu.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h851dp-port-440dpi")
class TutorialTest : GlobalTest() {

    /** It never runs backwards, and would stand still until this test has been running as long as the last ones. */
    @Before
    fun startTheClockOfTheAnimationsAgain() =
        ReflectionHelpers.getStaticField<ThreadLocal<*>>(AnimationUtils::class.java, "sAnimationState").remove()

    @Test
    fun theDotLeadsFromAnEmptyFeedToHottest() {
        for (feed in listOf("discover", "hot")) bodies["events/$feed"] = """{"events":[],"skip":0}"""
        start()
        val dot = activity.findViewById<View>(R.id.fairy_tutorial)
        val button = activity.findViewById<View>(R.id.empty_view_button)
        assertTrue(button.isShown)
        robot.tap(with(robot) { button.place() })
        assertTrue(dot.isShown)
        assertTrue(TutorialAnimations.isEmptyFeedPlayed(activity))

        // Drawn all the time, or the menu is still on its way when the dot chooses something in it
        repeat(20) { if (shown() !is TrendingPostsFragment) robot.rest() }
        assertEquals("Hottest", given()!!.title)
        assertEquals("TREND", shown()!!.tag)
        assertEquals(View.GONE, dot.visibility)
        val menu = robot.views(activity.window.decorView).filterIsInstance<DrawerLayout>().single()
        assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, menu.getDrawerLockMode(menu.getChildAt(1)))
        robot.back()
        assertTrue(shown() is GlobalFragment)
    }
}
