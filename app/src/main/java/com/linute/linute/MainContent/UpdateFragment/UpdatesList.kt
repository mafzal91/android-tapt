package com.linute.linute.MainContent.UpdateFragment

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton

/** The updates that are loaded, the newest first. They stay while another page is open. */
internal class UpdatesList {

    /** Unread when they were loaded. They stay here once they are read. */
    var recent by mutableStateOf(emptyList<Update>())
        private set

    var older by mutableStateOf(emptyList<Update>())
        private set

    val all get() = recent + older

    /** Older ones are still on the server. */
    var hasMore by mutableStateOf(true)

    /** The last one came in while the list was on the screen, so the others make room for it. */
    var isGrowing by mutableStateOf(false)
        private set

    private var isCounted by mutableStateOf(false)

    /** The server can count some that aren't loaded yet. */
    val hasUnread get() = isCounted || recent.any { !it.isRead }

    val scroll = LazyListState()

    /** Nothing tells this list when the number changes. */
    fun readCount() {
        isCounted = NotificationsCounterSingleton.getInstance().hasNewActivities()
    }

    fun show(updates: List<Update>) {
        isGrowing = false
        readCount()
        recent = updates.filter { !it.isRead }
        older = updates.filter { it.isRead }
        // A new list starts at the top when it is too short for the place where the old one was
        if (scroll.firstVisibleItemIndex >= updates.size) scroll.requestScrollToItem(0)
    }

    fun addMore(updates: List<Update>) {
        isGrowing = false
        readCount()
        recent += updates.filter { !it.isRead }
        older += updates.filter { it.isRead }
    }

    fun addNew(update: Update) {
        isGrowing = recent.isNotEmpty()
        readCount()
        recent = listOf(update) + recent
    }
}
