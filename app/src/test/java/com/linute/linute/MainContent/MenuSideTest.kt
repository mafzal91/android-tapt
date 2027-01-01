package com.linute.linute.MainContent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.linute.linute.API.FakeServer
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

/** The menu is on the left, and on the right in languages that are read from right to left. */
@RunWith(AndroidJUnit4::class)
class MenuSideTest {

    @get:Rule
    val server = FakeServer()

    private val controller by lazy { Robolectric.buildActivity(MainActivity::class.java) }
    private val main get() = controller.get()
    private val drawer by lazy { main.findViewById<DrawerLayout>(R.id.mainActivity_drawerLayout) }
    private val menu by lazy { main.findViewById<View>(R.id.mainActivity_navigation_view) }
    private val page get() = main.supportFragmentManager.findFragmentById(R.id.mainActivity_fragment_holder)

    @Before
    fun open() {
        FakeServer.preferences().edit().putBoolean("isLoggedIn", true)
            .putString("collegeId", "campus").putString("collegeName", "College").commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(ApplicationProvider.getApplicationContext<Context>())
        TaptSocket.clear()
        controller.setup()
        settle()
    }

    @After
    fun leave() {
        controller.pause().stop().destroy()
        TaptSocket.clear()
    }

    @Test
    fun english() {
        assertEquals(0, openMenu())
        pagesOpenAndCloseTheMenu()
    }

    @Test
    @Config(qualifiers = "+ar-ldrtl")
    fun arabic() {
        assertEquals(drawer.width - menu.width, openMenu())
        pagesOpenAndCloseTheMenu()
    }

    @Test
    @Config(qualifiers = "+iw-ldrtl")
    fun hebrew() {
        assertEquals(drawer.width - menu.width, openMenu())
        pagesOpenAndCloseTheMenu()
    }

    private fun pagesOpenAndCloseTheMenu() {
        opens { main.addFragmentToContainer(it) }
        opens { main.addFragmentToContainer(it, "page") }
        opens { main.addFragmentOnTop(it, "page") }

        // With the menu closed
        Fragment().let {
            main.addFragmentToContainer(it)
            settle()
            assertSame(it, page)
        }

        // This one waits for the menu, or the menu would stutter
        openMenu()
        val next = Fragment()
        main.replaceContainerWithFragment(next)
        settle()
        assertNotSame(next, page)
        main.closeDrawer()
        settle()
        assertSame(next, page)
        assertFalse(drawer.isDrawerOpen(menu))

        main.lockDrawer(DrawerLayout.LOCK_MODE_LOCKED_CLOSED)
        assertEquals(DrawerLayout.LOCK_MODE_LOCKED_CLOSED, drawer.getDrawerLockMode(menu))
        main.lockDrawer(DrawerLayout.LOCK_MODE_UNLOCKED)
        assertEquals(DrawerLayout.LOCK_MODE_UNLOCKED, drawer.getDrawerLockMode(menu))
    }

    private fun opens(how: (Fragment) -> Unit) {
        openMenu()
        val next = Fragment()
        how(next)
        settle()
        assertSame(next, page)
        assertFalse(drawer.isDrawerOpen(menu))
    }

    /** Where its left edge is then. */
    private fun openMenu(): Int {
        main.openDrawer()
        settle()
        assertTrue(drawer.isDrawerOpen(menu))
        return menu.left
    }

    /** The menu only moves while it is drawn. */
    private fun settle() = repeat(10) {
        ShadowLooper.idleMainLooper(60, TimeUnit.MILLISECONDS)
        main.window.decorView.run { draw(Canvas(Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888))) }
    }
}
