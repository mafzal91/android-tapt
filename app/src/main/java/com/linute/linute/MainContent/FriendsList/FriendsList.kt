package com.linute.linute.MainContent.FriendsList

import android.app.Activity
import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.linute.linute.API.LSDKFriends
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * The people who follow someone, or the ones they follow, 25 more at a time. It stays while another
 * page is open.
 *
 * @param screen null when it is gone
 */
internal class FriendsList(
    private val owner: String?,
    val isFollowing: Boolean,
    private val screen: () -> Activity?,
) {
    var people by mutableStateOf(emptyList<Friend>())
        private set

    /** While the first ones load. */
    var isLoading by mutableStateOf(false)
        private set

    /** The server says that there is nobody. */
    var isEmpty by mutableStateOf(false)
        private set

    /** The first ones didn't load. */
    var hasFailed by mutableStateOf(false)
        private set

    var hasMore by mutableStateOf(false)
        private set

    /** The next ones didn't load, and wait for a tap. */
    var waitsForTap by mutableStateOf(false)
        private set

    val scroll = LazyListState()

    private var skip = 0
    private var wasOpened = false
    private var isBusy = false

    /** Loads the list the first time, and finds it again after that. */
    fun open() {
        if (!wasOpened) {
            wasOpened = true
            load()
        } else {
            // Also after a failure, as it has always been
            isEmpty = people.isEmpty() && !isBusy
            hasFailed = false
        }
    }

    fun load() {
        isEmpty = false
        isLoading = true
        ask(0, onProblem = { screen, problem ->
            isLoading = false
            // Without a word after an error of the server, as it has always been
            if (problem != Problem.SERVER) problem.tell(screen)
            if (problem != Problem.UNREADABLE) hasFailed = true
        }) {
            isLoading = false
            add(it)
            if (people.isEmpty()) {
                isEmpty = true
                hasFailed = false
            }
        }
    }

    /** The end of the list is on the screen. */
    fun reachEnd() {
        if (!waitsForTap) loadMore()
    }

    fun tapReload() {
        waitsForTap = false
        loadMore()
    }

    private fun loadMore() {
        if (isBusy) return
        ask(skip, onProblem = { screen, problem ->
            problem.tell(screen)
            waitsForTap = true
        }) { add(it) }
    }

    private fun add(friends: List<Friend>) {
        people = people + friends
        skip += PART
        hasMore = friends.size >= PART
    }

    private fun ask(skip: Int, onProblem: (Activity, Problem) -> Unit, onPeople: (List<Friend>) -> Unit) {
        val screen = screen() ?: return
        isBusy = true
        LSDKFriends(screen).getFriends(owner, isFollowing, "$skip", object : Callback {
            override fun onFailure(call: Call, e: IOException) = fail(Problem.NO_CONNECTION)

            override fun onResponse(call: Call, response: Response) {
                val answer = response.body.string()
                if (!response.isSuccessful) {
                    Log.e("FriendsList", answer)
                    return fail(Problem.SERVER)
                }
                try {
                    val people = JSONObject(answer).getJSONArray("activities")
                    val friends = (0 until people.length()).map { Friend(people.getJSONObject(it)) }
                    finish { onPeople(friends) }
                } catch (e: JSONException) {
                    e.printStackTrace()
                    fail(Problem.UNREADABLE)
                }
            }

            private fun fail(problem: Problem) = finish { onProblem(it, problem) }
        })
    }

    private fun finish(then: (Activity) -> Unit) {
        screen()?.runOnUiThread {
            isBusy = false
            screen()?.let(then)
        }
    }

    private enum class Problem {
        NO_CONNECTION, SERVER, UNREADABLE;

        fun tell(screen: Activity) =
            if (this == NO_CONNECTION) Utils.showBadConnectionToast(screen) else Utils.showServerErrorToast(screen)
    }

    private companion object {
        const val PART = 25
    }
}
