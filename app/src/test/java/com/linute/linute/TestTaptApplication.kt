package com.linute.linute

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import com.linute.linute.Socket.TaptSocket
import org.robolectric.Shadows.shadowOf
import org.robolectric.TestLifecycleApplication
import java.lang.reflect.Method

/**
 * Robolectric takes this one for its name. After each test it closes the screens that are still
 * open, and their connections. They would stay in memory, until there is none left for the last tests.
 */
class TestTaptApplication : TaptApplication(), TestLifecycleApplication, Application.ActivityLifecycleCallbacks {

    private val screens = mutableMapOf<Activity, Lifecycle.State>()
    private val sockets = mutableSetOf<TaptSocket>()

    override fun beforeTest(method: Method) = registerActivityLifecycleCallbacks(this)

    override fun prepareTest(test: Any) = Unit

    override fun afterTest(method: Method) {
        for ((screen, state) in screens.toList().asReversed()) close(screen, state)
        for (socket in sockets) socket.forceDisconnect()
        shadowOf(Looper.getMainLooper()).idle() // Compose ends a bit later
    }

    private fun close(screen: Activity, state: Lifecycle.State) {
        val system = InstrumentationRegistry.getInstrumentation()
        if (state == Lifecycle.State.RESUMED) system.callActivityOnPause(screen)
        if (state >= Lifecycle.State.STARTED) system.callActivityOnStop(screen)
        system.callActivityOnDestroy(screen)
        val views = screen.window.peekDecorView()
        if (views?.isAttachedToWindow == true) screen.windowManager.removeViewImmediate(views)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        screens[activity] = Lifecycle.State.CREATED
    }

    override fun onActivityStarted(activity: Activity) {
        screens[activity] = Lifecycle.State.STARTED
        TaptSocket.getInstance()?.let { sockets += it }
    }

    override fun onActivityResumed(activity: Activity) {
        screens[activity] = Lifecycle.State.RESUMED
    }

    override fun onActivityPaused(activity: Activity) {
        screens[activity] = Lifecycle.State.STARTED
    }

    override fun onActivityStopped(activity: Activity) {
        screens[activity] = Lifecycle.State.CREATED
    }

    override fun onActivityDestroyed(activity: Activity) {
        screens -= activity
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
