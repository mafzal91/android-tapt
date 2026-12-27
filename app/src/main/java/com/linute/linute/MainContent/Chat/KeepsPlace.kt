package com.linute.linute.MainContent.Chat

import android.view.View
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.OrientationHelper
import androidx.recyclerview.widget.RecyclerView

/**
 * Keeps the place in the list when its height changes, for example when the keyboard opens. At the
 * newest message it stays there, and anywhere else the message at the top stays at the top.
 *
 * The list can't do that alone: its parent measures it twice, and then it moves too far.
 */
class KeepsPlace private constructor(
    private val list: RecyclerView,
    private val manager: LinearLayoutManager,
) : RecyclerView.OnScrollListener(), View.OnLayoutChangeListener {

    // Counts in the margins and the padding
    private val edges = OrientationHelper.createVerticalHelper(manager)

    private var isAtNewest = true
    private var first = 0
    private var offset = 0
    private var isMoving = false

    override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
        // It is 0 when only the layout changed, and then the old place still counts
        if (dy != 0) remember()
    }

    override fun onLayoutChange(
        view: View, left: Int, top: Int, right: Int, bottom: Int,
        oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int,
    ) {
        if (bottom - top == oldBottom - oldTop) return remember()
        if (isMoving) return
        isMoving = true
        // Not in the middle of a layout
        list.post {
            isMoving = false
            if (isAtNewest) manager.scrollToPosition(manager.itemCount - 1)
            else manager.scrollToPositionWithOffset(first, offset)
        }
    }

    private fun remember() {
        // The keyboard can change the height more than once. Until the list has moved, it is not in its place.
        if (isMoving) return
        val last = manager.findViewByPosition(manager.itemCount - 1)
        isAtNewest = manager.itemCount == 0 || last != null && edges.getDecoratedEnd(last) <= edges.endAfterPadding
        first = manager.findFirstVisibleItemPosition()
        offset = manager.findViewByPosition(first)?.let { edges.getDecoratedStart(it) - edges.startAfterPadding } ?: 0
    }

    companion object {
        @JvmStatic
        fun attach(list: RecyclerView, manager: LinearLayoutManager) {
            val place = KeepsPlace(list, manager)
            list.addOnScrollListener(place)
            list.addOnLayoutChangeListener(place)
        }
    }
}
