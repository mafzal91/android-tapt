package com.linute.linute.AnonChat

import android.app.Activity
import android.os.Build
import android.view.View
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The screens and banners that show an anonymous chat now, and where. When one takes the place of
 * another, both are here for a moment.
 */
private val showing = HashMap<Any, Activity>()

/** Before Android 13 only FLAG_SECURE does this for certain, and that blocks screenshots too. */
private fun Activity.hideFromRecents(what: Any, isShown: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    if (isShown) showing[what] = this else showing -= what
    setRecentsScreenshotEnabled(this !in showing.values)
}

/**
 * Keeps this screen out of the picture that Android shows among the recent apps, while its view is
 * there and it [shows] an anonymous chat. Screenshots still work. Call it once for each view.
 */
internal fun Fragment.hideFromRecents(shows: StateFlow<Boolean> = MutableStateFlow(true)) {
    val screen = this
    val activity = requireActivity()
    viewLifecycleOwner.lifecycleScope.launch {
        try {
            shows.collect { activity.hideFromRecents(screen, it) }
        } finally {
            activity.hideFromRecents(screen, false)
        }
    }
}

/** The same for a banner, which can come up on any screen of the [activity]. Call it before it shows. */
internal fun View.hideFromRecents(activity: Activity) = addOnAttachStateChangeListener(
    object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(banner: View) = activity.hideFromRecents(banner, true)

        override fun onViewDetachedFromWindow(banner: View) = activity.hideFromRecents(banner, false)
    },
)
