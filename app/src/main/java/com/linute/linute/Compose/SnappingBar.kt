package com.linute.linute.Compose

import android.content.Context
import android.util.AttributeSet
import android.view.View
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import com.google.android.material.appbar.AppBarLayout

/**
 * For a bar that goes away above a list made with Compose, so that it never stays half open.
 *
 * After a very slow finger, Compose tells of a fling too short to have a direction. The bar
 * says no to it, but would still wait for its end before it opens or closes, and there is none.
 */
class SnappingBar(context: Context, attrs: AttributeSet) : AppBarLayout.Behavior(context, attrs) {

    override fun onStartNestedScroll(
        parent: CoordinatorLayout,
        child: AppBarLayout,
        directTargetChild: View,
        target: View,
        nestedScrollAxes: Int,
        type: Int,
    ) = nestedScrollAxes != ViewCompat.SCROLL_AXIS_NONE &&
        super.onStartNestedScroll(parent, child, directTargetChild, target, nestedScrollAxes, type)
}
