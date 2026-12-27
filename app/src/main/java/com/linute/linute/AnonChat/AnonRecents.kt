package com.linute.linute.AnonChat

import android.os.Build
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** The screens that show an anonymous chat now. When one takes the place of another, both are here for a moment. */
private val screens = HashSet<Fragment>()

/**
 * Keeps this screen out of the picture that Android shows among the recent apps, while its view is
 * there and it [shows] an anonymous chat. Screenshots still work. Call it once for each view.
 *
 * Before Android 13 only FLAG_SECURE does this for certain, and that blocks screenshots too.
 */
internal fun Fragment.hideFromRecents(shows: StateFlow<Boolean> = MutableStateFlow(true)) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val screen = this
    val activity = requireActivity()
    fun set(isHidden: Boolean) {
        if (isHidden) screens += screen else screens -= screen
        activity.setRecentsScreenshotEnabled(screens.none { it.activity === activity })
    }
    viewLifecycleOwner.lifecycleScope.launch {
        try {
            shows.collect(::set)
        } finally {
            set(false)
        }
    }
}
