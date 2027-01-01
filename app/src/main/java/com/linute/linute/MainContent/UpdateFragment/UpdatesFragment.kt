package com.linute.linute.MainContent.UpdateFragment

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.appbar.AppBarLayout
import com.linute.linute.API.API_Methods
import com.linute.linute.API.LSDKActivity
import com.linute.linute.API.LSDKPeople
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.MainContent.Chat.RoomsActivityFragment
import com.linute.linute.MainContent.EventBuses.NewMessageBus
import com.linute.linute.MainContent.EventBuses.NotificationEvent
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.MainContent.TaptUser.TaptUserProfileFragment
import com.linute.linute.R
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseFragment
import com.linute.linute.UtilsAndHelpers.Utils
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import io.reactivex.rxjava3.schedulers.Schedulers
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** What others did: liked or commented on my posts, followed me, joined. What is opened counts as read. */
class UpdatesFragment : BaseFragment() {

    private val list = UpdatesList()
    private var isEmpty by mutableStateOf(false)

    /** At the chat icon. Null is none. */
    private var messages by mutableStateOf<Int?>(null)

    private var bar: AppBarLayout? = null
    private var wheel: SwipeRefreshLayout? = null

    /** The server's number that the list stands for. -1 is none, then it loads again. */
    private var knownUnread = -1

    /** The list was just loaded, and the next number is the one it stands for. */
    private var asksForCount = false

    @Volatile
    private var isMarkingAll = false

    @Volatile
    private var isLoadingMore = false

    /** Where the next page starts. */
    @Volatile
    private var skip = 0

    private val counter get() = NotificationsCounterSingleton.getInstance()
    private val main get() = activity as MainActivity?
    private val handler = Handler(Looper.getMainLooper())
    private var counts: Disposable? = null
    private var chats: Disposable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        counts = NotificationEventBus.getInstance().observable
            .filter { it.type == NotificationEvent.ACTIVITY }
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe {
                if (asksForCount) knownUnread = counter.numOfNewActivities
                asksForCount = false
                list.readCount()
            }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        isEmpty = false
        list.readCount()
        val root = inflater.inflate(R.layout.fragment_updates, container, false)
        bar = root.findViewById(R.id.appbar_layout)
        wheel = root.findViewById<SwipeRefreshLayout>(R.id.updates_refresh).apply {
            setOnRefreshListener(::load)
            isSaveEnabled = false // or it turns again after coming back, and nothing stops it
            // While the bar is away, a pull brings it back first
            setOnChildScrollUpCallback { _, _ -> list.scroll.canScrollBackward || (bar?.top ?: 0) < 0 }
            // Half of Android's own way, because only half of a pull on a Compose list counts
            setDistanceToTriggerSync((32 * resources.displayMetrics.density).toInt())
        }
        root.findViewById<ComposeView>(R.id.updates_bar).setContent {
            TaptTheme {
                UpdatesBar(
                    messages,
                    onBack = ::goToTheFeed,
                    onBar = ::goToTheTop,
                    onChats = { open(RoomsActivityFragment.getInstance(), RoomsActivityFragment.TAG) },
                )
            }
        }
        root.findViewById<ComposeView>(R.id.updates_list).setContent {
            TaptTheme {
                Updates(list, onEnd = ::loadMore, onMarkAll = ::markAllRead, ::open, ::openPerson, ::openPicture)
            }
        }
        root.findViewById<ComposeView>(R.id.updates_empty).setContent {
            TaptTheme { if (isEmpty) NoUpdates(::findFriends) }
        }
        return root
    }

    override fun onResume() {
        super.onResume()
        countMessages(counter.hasMessage())
        chats = NewMessageBus.getInstance().observable
            .subscribeOn(Schedulers.io())
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe { countMessages(it.hasNewMessage()) }

        // An empty list can also be one whose answer came after the page was left
        if (fragmentState != FragmentState.FINISHED_UPDATING || list.all.isEmpty() || isOutdated()) {
            wheel?.run { post { isRefreshing = true } }
            load()
        }
    }

    private fun countMessages(hasSome: Boolean) {
        messages = if (hasSome) counter.numMessages else null
    }

    /** Otherwise the list keeps its place and the pages it has. */
    private fun isOutdated() = counter.updatesNeedsRefreshing() && counter.numOfNewActivities > knownUnread

    override fun onPause() {
        super.onPause()
        chats?.dispose()
        bar?.setExpanded(true, false)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        bar = null
        wheel = null
    }

    override fun onDestroy() {
        super.onDestroy()
        counts?.dispose()
        knownUnread = -1
        asksForCount = false
    }

    // What is tapped

    private fun goToTheFeed() {
        val pages: FragmentManager = parentFragmentManager
        repeat(pages.backStackEntryCount - 1) { pages.popBackStackImmediate() }
    }

    private fun goToTheTop() {
        resetFragment()
        if (isOutdated() && wheel?.isRefreshing == false) {
            wheel?.isRefreshing = true
            load()
        }
    }

    override fun resetFragment() = list.scroll.requestScrollToItem(0)

    /** The menu opens, and Find Friends is chosen in it. */
    private fun findFriends() {
        val main = main ?: return
        main.supportFragmentManager.popBackStack()
        handler.postDelayed(main::openDrawer, 600)
        handler.postDelayed({ main.selectDrawerItem(MainActivity.FRAGMENT_INDEXES.FIND_FRIENDS.toInt()) }, 1200)
        handler.postDelayed(main::closeDrawer, 1600)
    }

    private fun open(page: Fragment, tag: String? = null) {
        main?.addFragmentToContainer(page, tag)
    }

    private fun open(update: Update) {
        val post = update.post
        if (update.updateType == Update.UpdateType.FOLLOWER) openProfile(update)
        else if (post != null) open(FeedDetailPage.newInstance(post))
        if (!update.isViewed) {
            sendViewed(update.actionID)
            update.markViewed()
        }
        markRead(main, update, post?.id)
    }

    /** The name or the picture of the person. */
    private fun openPerson(update: Update) {
        if (update.isAnon) return
        openProfile(update)
        markRead(main, update, null)
    }

    private fun openProfile(update: Update) = open(TaptUserProfileFragment.newInstance(update.userFullName, update.userId))

    /** The post, or the button to follow back. */
    private fun openPicture(update: Update) {
        val post = update.post
        if (post == null) {
            followBack(update)
            return
        }
        open(FeedDetailPage.newInstance(post))
        update.markViewed()
        markRead(main, update, post.id)
    }

    private fun sendViewed(id: String) {
        Schedulers.single().scheduleDirect {
            TaptSocket.getInstance()?.emit(API_Methods.VERSION + ":activities:viewed", JSONObject().put("activities", JSONArray().put(id)))
        }
    }

    /** The button goes away at once, and comes back when it didn't work. */
    private fun followBack(update: Update) {
        val main = main ?: return
        update.followedBack = true
        markRead(main, update, null)
        LSDKPeople(main).postFollow(mapOf("user" to update.userId), object : Callback {
            override fun onFailure(call: Call, e: IOException) = undo(Utils::showBadConnectionToast)

            override fun onResponse(call: Call, response: Response) {
                response.close()
                if (!response.isSuccessful) undo(Utils::showServerErrorToast)
            }

            private fun undo(tell: (MainActivity) -> Unit) = main.runOnUiThread {
                update.followedBack = false
                tell(main)
            }
        })
    }

    // What is read

    /**
     * Also for one that was opened from its banner.
     *
     * @param postId of the post that was opened with it
     */
    fun markRead(activity: MainActivity?, opened: Update, postId: String?) {
        val id = opened.actionID
        if (activity == null || opened.isRead || id.isEmpty()) return

        LSDKActivity(activity).markActivityRead(id, object : Callback {
            // It stays unread, to be opened once more
            override fun onFailure(call: Call, e: IOException) = Unit

            override fun onResponse(call: Call, response: Response) {
                response.close()
                // 404: it was deleted
                if (!response.isSuccessful && response.code != 404) return
                activity.runOnUiThread {
                    for (update in list.all) {
                        if (update.actionID != id && (postId == null || !update.isReadWithPost(postId))) continue
                        if (!update.isRead && knownUnread > 0) knownUnread--
                        update.markRead()
                    }
                    opened.markRead()
                    list.readCount()
                    askForCount()
                }
            }
        })
    }

    private fun markAllRead() {
        val main = main ?: return
        if (isMarkingAll) return

        isMarkingAll = true
        // One that arrives while the server answers stays unread
        val updates = list.all
        LSDKActivity(main).markAllActivitiesRead(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                isMarkingAll = false
                stopWheel(Utils::showBadConnectionToast)
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
                isMarkingAll = false
                if (!response.isSuccessful) {
                    stopWheel(Utils::showServerErrorToast)
                    return
                }
                main.runOnUiThread {
                    updates.forEach { it.markRead() }
                    if (knownUnread > 0) knownUnread = 0
                    list.readCount()
                    askForCount()
                }
            }
        })
    }

    /** The server only says how many are unread when it is asked. MainActivity hears the answer. */
    private fun askForCount() {
        TaptSocket.getInstance()?.emit(API_Methods.VERSION + ":badge")
    }

    // What is loaded

    private fun load() {
        val context = activity ?: return
        if (fragmentState == FragmentState.LOADING_DATA) return
        fragmentState = FragmentState.LOADING_DATA

        LSDKActivity(context).getActivities(-1, PAGE, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                fragmentState = FragmentState.FINISHED_UPDATING
                stopWheel(Utils::showBadConnectionToast)
            }

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    read(response)
                } catch (e: IOException) {
                    return onFailure(call, e) // lost in the middle
                }
                if (answer == null) {
                    stopWheel(Utils::showServerErrorToast)
                } else activity?.let {
                    skip = answer.skip - PAGE
                    it.runOnUiThread { show(answer) }
                }
                fragmentState = FragmentState.FINISHED_UPDATING
            }
        })
    }

    private fun show(answer: Answer) {
        counter.setUpdatesNeedsRefreshing(false)
        knownUnread = counter.numOfNewActivities
        asksForCount = true
        askForCount()
        list.show(answer.updates)
        list.hasMore = answer.skip > 0
        isEmpty = answer.updates.isEmpty()
        wheel?.isRefreshing = false
    }

    /** The end of the list is on the screen. What didn't load is asked for the next time. */
    private fun loadMore() {
        val context = activity ?: return
        if (!list.hasMore || wheel?.isRefreshing == true || isLoadingMore) return
        isLoadingMore = true

        // The last page is shorter
        val from = maxOf(skip, 0)
        LSDKActivity(context).getActivities(from, PAGE + minOf(skip, 0), object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                isLoadingMore = false
                tell(Utils::showBadConnectionToast)
            }

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    read(response)
                } catch (e: IOException) {
                    return onFailure(call, e) // lost in the middle
                }
                if (answer == null) {
                    tell(Utils::showServerErrorToast)
                } else activity?.let {
                    skip -= PAGE
                    it.runOnUiThread {
                        list.addMore(answer.updates)
                        if (from <= 0) list.hasMore = false
                        wheel?.isRefreshing = false
                    }
                }
                isLoadingMore = false
            }
        })
    }

    private class Answer(val updates: List<Update>, val skip: Int)

    /**
     * Null when it is an error.
     *
     * @throws IOException when the connection is lost in the middle
     */
    private fun read(response: Response): Answer? {
        val body = response.body.string()
        if (!response.isSuccessful) {
            Log.e(TAG, "onResponse: $body")
            return null
        }
        return try {
            val answer = JSONObject(body)
            val entries = answer.getJSONArray("activities")
            // The server sends the oldest first
            val updates = (entries.length() - 1 downTo 0).mapNotNull {
                try {
                    Update(entries.getJSONObject(it))
                } catch (e: JSONException) {
                    e.printStackTrace()
                    null
                }
            }
            Answer(updates, answer.getInt("skip"))
        } catch (e: JSONException) {
            e.printStackTrace()
            null
        }
    }

    private fun tell(message: (MainActivity) -> Unit) {
        main?.run { runOnUiThread { message(this) } }
    }

    private fun stopWheel(message: (MainActivity) -> Unit) = tell {
        wheel?.isRefreshing = false
        message(it)
    }

    /** One that arrives while the app is open. */
    fun addItemToRecents(update: Update) {
        if (fragmentState != FragmentState.FINISHED_UPDATING || wheel?.isRefreshing == true) return
        if (knownUnread < 0 && list.all.isEmpty()) { // nothing has loaded yet, so this one is not the whole list
            if (isResumed) load()
            return
        }
        if (knownUnread >= 0) knownUnread++
        list.addNew(update)
        isEmpty = false
    }

    companion object {
        @JvmField
        val TAG: String = UpdatesFragment::class.java.simpleName

        private const val PAGE = 50

        private var instance: UpdatesFragment? = null

        @JvmStatic
        fun getInstance(): UpdatesFragment = instance ?: UpdatesFragment().also { instance = it }

        /** The next one starts empty. */
        @JvmStatic
        fun forgetInstance() {
            instance = null
        }
    }
}
