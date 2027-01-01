package com.linute.linute.MainContent.FindFriends

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.linute.linute.API.LSDKFriendSearch
import com.linute.linute.MainContent.FindFriends.FindFriendsFragment.FriendSearchUser
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * The people on one tab: those the server suggests, or those with a name. It stays while another page
 * is open.
 *
 * @param filters what else the server should look at, besides the name
 * @param screen null when it is gone
 */
internal class FriendSearch(private val filters: Map<String, String>, private val screen: () -> Activity?) {

    var people by mutableStateOf(emptyList<FriendSearchUser>())
        private set

    var hasMore by mutableStateOf(false)
        private set

    /** While the first ones load. */
    var isLoading by mutableStateOf(false)
        private set

    /** The server knows nobody. */
    var isEmpty by mutableStateOf(false)
        private set

    /** Nothing loaded while the list was still empty. */
    var hasFailed by mutableStateOf(false)
        private set

    /** Whether the server has answered at all. */
    var hasAnswer = false
        private set

    /** The next ones didn't load, and wait for a tap. */
    var waitsForTap by mutableStateOf(false)
        private set

    val scroll = LazyListState()

    private val main = Handler(Looper.getMainLooper())
    private val typing = Handler(Looper.getMainLooper())

    private var name = ""
    private var lastName: String? = null
    private var skip = 0
    private var limit = 0

    /** The list without a name, which comes back when the name is cleared. */
    private var first: Answer? = null
    private var firstCall: Call? = null
    private var call: Call? = null

    private class Answer(val people: List<FriendSearchUser>, val skip: Int, val limit: Int, val hasMore: Boolean)

    /** Loads the first list, until there is one. */
    fun open() {
        name = ""
        if (first == null) load()
    }

    /** Tries again what didn't load. */
    fun reload(name: String) {
        this.name = name
        typing.removeCallbacksAndMessages(null)
        load()
    }

    private fun load() {
        isEmpty = false
        hasFailed = false
        isLoading = true
        ask(isMore = false)
    }

    /** Waits a moment for the next letter. */
    fun search(name: String) {
        this.name = name
        typing.removeCallbacksAndMessages(null)
        typing.postDelayed({ ask(isMore = false) }, 300)
    }

    /** The end of the list is on the screen. */
    fun loadMore() {
        if (!hasMore || waitsForTap) return
        typing.removeCallbacksAndMessages(null)
        ask(isMore = true)
    }

    fun reloadMore() {
        waitsForTap = false
        loadMore()
    }

    fun close() {
        typing.removeCallbacksAndMessages(null)
        firstCall?.cancel()
        call?.cancel()
    }

    /** The same name again changes nothing: its answer is there, or on its way. */
    private fun ask(isMore: Boolean) {
        val screen = screen() ?: return
        if (name == lastName && !isMore) return
        call?.cancel()
        lastName = name
        if (!isMore) hasMore = false // the list on the screen is not the one that is searched

        if (name.isNotBlank() || isMore) {
            if (!isMore) {
                skip = 0
                limit = first?.limit ?: 0
            }
            call = send(screen, isMore) { show(it, isMore) }
            return
        }
        val first = first
        if (first != null) {
            show(first, isMore = false)
        } else {
            firstCall?.cancel()
            skip = 0
            firstCall = send(screen, isMore = false) {
                this.first = it
                // It waits when there is a name by now
                if (name.isBlank()) show(it, isMore = false)
            }
        }
    }

    private fun send(screen: Activity, isMore: Boolean, onAnswer: (Answer) -> Unit): Call {
        val asked = name
        fun fail(tell: (Activity) -> Unit) = main.post { fail(asked, isMore, tell) }
        val question = mutableMapOf<String, Any?>("filters" to filters + ("fullName" to name), "skip" to skip)
        if (limit > 0) question["limit"] = limit
        return LSDKFriendSearch(screen).searchFriendByName(question, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!call.isCanceled()) fail(Utils::showBadConnectionToast)
            }

            override fun onResponse(call: Call, response: Response) {
                val body = try {
                    response.body.string()
                } catch (e: IOException) {
                    return onFailure(call, e) // lost in the middle
                }
                if (!response.isSuccessful) {
                    Log.d("FriendSearch", body)
                    fail(Utils::showServerErrorToast)
                    return
                }
                try {
                    val answer = read(JSONObject(body))
                    main.post { onAnswer(answer) }
                } catch (e: JSONException) {
                    e.printStackTrace()
                    fail(Utils::showServerErrorToast)
                }
            }
        })
    }

    private fun read(answer: JSONObject): Answer {
        val friends = answer.getJSONArray("friends")
        val people = (0 until friends.length()).mapNotNull {
            try {
                FriendSearchUser(friends.getJSONObject(it))
            } catch (e: JSONException) {
                e.printStackTrace()
                null
            }
        }
        // Without "lastRequest" there is nothing more
        return Answer(people, answer.getInt("skip"), answer.getInt("limit"), !answer.optBoolean("lastRequest", true))
    }

    private fun show(answer: Answer, isMore: Boolean) {
        skip = answer.skip
        limit = answer.limit
        if (screen() == null) return
        isLoading = false
        hasFailed = false
        waitsForTap = false
        isEmpty = answer.people.isEmpty() && !isMore
        hasAnswer = true
        hasMore = answer.hasMore
        people = if (isMore) people + answer.people else answer.people
        // A new list starts at the top when it is too short for the place where the old one was
        if (scroll.firstVisibleItemIndex >= people.size) scroll.requestScrollToItem(0)
    }

    private fun fail(asked: String, isMore: Boolean, tell: (Activity) -> Unit) {
        val screen = screen() ?: return
        tell(screen)
        if (isMore) {
            waitsForTap = true
            return
        }
        // Something else is searched by now, and ends the wheel itself
        if (asked != lastName) return
        lastName = null // so that it can be asked for again
        isLoading = false
        isEmpty = false
        hasFailed = people.isEmpty()
    }
}
