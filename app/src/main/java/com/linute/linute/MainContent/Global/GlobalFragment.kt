package com.linute.linute.MainContent.Global

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.appbar.AppBarLayout
import com.linute.linute.API.LSDKGlobal
import com.linute.linute.Compose.Menu
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.MainContent.Chat.RoomsActivityFragment
import com.linute.linute.MainContent.EventBuses.NewMessageBus
import com.linute.linute.MainContent.EventBuses.NotificationEvent
import com.linute.linute.MainContent.EventBuses.NotificationEventBus
import com.linute.linute.MainContent.EventBuses.NotificationsCounterSingleton
import com.linute.linute.MainContent.Global.Articles.Article
import com.linute.linute.MainContent.Global.Articles.ArticleFragment
import com.linute.linute.MainContent.MainActivity
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseFragment
import com.linute.linute.UtilsAndHelpers.ImpressionHelper
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.schedulers.Schedulers
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Hottest and Friends, the trends, and the news. */
class GlobalFragment : BaseFragment() {

    private var items by mutableStateOf(emptyList<GlobalChoiceItem>())
    private var isEmpty by mutableStateOf(false)
    private val scroll = LazyListState()

    private var menu by mutableStateOf(Menu.PLAIN)

    /** At the icons in the bar. Null is none. */
    private var messages by mutableStateOf<Int?>(null)
    private var updates by mutableStateOf<Int?>(null)

    private var bar: AppBarLayout? = null
    private var wheel: SwipeRefreshLayout? = null

    // News and Trends load separately and each fills its own section, so a trends
    // failure leaves News and the Hottest and Friends shortcuts alone
    private var articles = emptyList<GlobalChoiceItem>()
    private var trends = emptyList<GlobalChoiceItem>()
    private var isLoadingArticles = false
    private var isLoadingTrends = false

    private var sourceOpenedAt = -SAME_VISIT_MS

    private val counter get() = NotificationsCounterSingleton.getInstance()
    private val main get() = activity as MainActivity?
    private val news = CompositeDisposable()

    override fun onAttach(context: Context) {
        super.onAttach(context)
        items = emptyList()
        load()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        isEmpty = false
        showMenu(counter.hasNewPosts())
        val root = inflater.inflate(R.layout.fragment_global_choices, container, false)
        bar = root.findViewById(R.id.appbar_layout)
        wheel = root.findViewById<SwipeRefreshLayout>(R.id.global_refresh).apply {
            setOnRefreshListener(::load)
            // While the bar is away, a pull brings it back first
            setOnChildScrollUpCallback { _, _ -> scroll.canScrollBackward || (bar?.top ?: 0) < 0 }
            // Half of Android's own way, because only half of a pull on a Compose list counts
            setDistanceToTriggerSync((32 * resources.displayMetrics.density).toInt())
        }
        root.findViewById<ComposeView>(R.id.global_bar).setContent {
            TaptTheme {
                GlobalBar(
                    menu,
                    messages,
                    updates,
                    onMenu = { main?.openDrawer() },
                    onBar = ::resetFragment,
                    onChats = { main?.addFragmentToContainer(RoomsActivityFragment.getInstance(), RoomsActivityFragment.TAG) },
                    onUpdates = { main?.addActivityFragment() },
                )
            }
        }
        root.findViewById<ComposeView>(R.id.global_list).setContent { TaptTheme { Global(items, scroll, ::goToTrend) } }
        root.findViewById<ComposeView>(R.id.global_empty).setContent { TaptTheme { if (isEmpty) NothingIsTrending() } }
        return root
    }

    override fun onResume() {
        super.onResume()
        if (fragmentState == FragmentState.NEEDS_UPDATING) {
            wheel?.run { post { isRefreshing = true } }
            load()
        } else if (items.isEmpty()) {
            isEmpty = true
        }

        countMessages(counter.hasMessage())
        countUpdates()
        news.add(
            NewMessageBus.getInstance().observable
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe { countMessages(it.hasNewMessage()) },
        )
        news.add(
            NotificationEventBus.getInstance().observable
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe {
                    if (it.type == NotificationEvent.DISCOVER) showMenu(it.hasNotification())
                    else if (it.type == NotificationEvent.ACTIVITY) countUpdates()
                },
        )
    }

    private fun showMenu(hasNews: Boolean) {
        menu = if (hasNews) Menu.WITH_NEWS else Menu.PLAIN
    }

    private fun countMessages(hasSome: Boolean) {
        messages = if (hasSome) counter.numMessages else null
    }

    private fun countUpdates() {
        updates = counter.numOfNewActivities.takeIf { it > 0 }
    }

    override fun onPause() {
        super.onPause()
        bar?.setExpanded(true, false)
        news.clear()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        bar = null
        wheel = null
    }

    override fun resetFragment() = scroll.requestScrollToItem(0)

    // What is loaded

    private fun load() {
        getArticles()
        getTrends()
    }

    private fun getArticles() {
        fragmentState = FragmentState.LOADING_DATA
        isLoadingArticles = true

        LSDKGlobal(requireContext()).getArticles(object : Callback {
            override fun onFailure(call: Call, e: IOException) = fail(Utils::showBadConnectionToast)

            override fun onResponse(call: Call, response: Response) {
                val answer = read(response, ::articlesFrom) ?: return fail(Utils::showServerErrorToast)
                finish {
                    articles = answer
                    show()
                    // So it loads again each time the page is opened
                    fragmentState = FragmentState.NEEDS_UPDATING
                }
            }

            private fun fail(tell: (Context?) -> Unit) = finish { tell(activity) }

            private fun finish(then: () -> Unit) = onMain {
                isLoadingArticles = false
                stopWheelWhenLoaded()
                then()
            }
        })
    }

    // A failed load keeps the trends already shown, or none the first time. It shows no
    // toast: News already reports a bad connection, and Global works without trends.
    private fun getTrends() {
        isLoadingTrends = true

        LSDKGlobal(requireContext()).getTrending(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                Log.w(TAG, "Couldn't load trends", e)
                finish(null)
            }

            override fun onResponse(call: Call, response: Response) = finish(read(response, GlobalSections::trendsFrom))

            private fun finish(answer: List<GlobalChoiceItem>?) = onMain {
                isLoadingTrends = false
                stopWheelWhenLoaded()
                if (answer != null) {
                    trends = answer
                    show()
                }
            }
        })
    }

    /** Null when it is an error. */
    private fun read(response: Response, parse: (JSONObject) -> List<GlobalChoiceItem>): List<GlobalChoiceItem>? = response.use {
        if (!it.isSuccessful) {
            Log.w(TAG, "Couldn't load: HTTP ${it.code}")
            return null
        }
        try {
            parse(JSONObject(it.body.string()))
        } catch (e: JSONException) {
            Log.w(TAG, "Couldn't read the answer", e)
            null
        }
    }

    private fun articlesFrom(response: JSONObject): List<GlobalChoiceItem> {
        val articles = response.getJSONArray("articles")
        return (0 until articles.length()).mapNotNull {
            try {
                Article(articles.getJSONObject(it))
            } catch (e: JSONException) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun onMain(run: () -> Unit) {
        activity?.runOnUiThread(run)
    }

    private fun show() {
        items = GlobalSections.build(trends, articles)
        isEmpty = false
    }

    private fun stopWheelWhenLoaded() {
        if (!isLoadingArticles && !isLoadingTrends) wheel?.isRefreshing = false
    }

    // What is tapped

    fun goToTrend(item: GlobalChoiceItem) {
        val main = main ?: return
        if (item !is Article) main.addFragmentToContainer(TrendingPostsFragment.newInstance(item), "TREND")
        else if (!openSource(main, item)) main.addFragmentToContainer(ArticleFragment.newInstance(item))
    }

    /** Opens the article's source in the browser, or returns false when the article itself should open. */
    private fun openSource(main: MainActivity, article: Article): Boolean {
        val link = article.sourceLink() ?: return false
        if (SystemClock.elapsedRealtime() - sourceOpenedAt < SAME_VISIT_MS) return true
        try {
            main.startActivity(Intent(Intent.ACTION_VIEW, link))
        } catch (_: ActivityNotFoundException) {
            // A phone without a browser
            return false
        }
        sourceOpenedAt = SystemClock.elapsedRealtime()

        // ArticleFragment counts the view of an article that opens in the app
        val userId = main.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).getString("userID", "")
        ImpressionHelper.sendImpressionsAsync(null, userId, article.postId)
        return true
    }

    companion object {
        private val TAG = GlobalFragment::class.java.simpleName

        /** The browser takes a moment to cover the card, and a second tap in it is the same visit. */
        private const val SAME_VISIT_MS = 1000L

        private var instance: GlobalFragment? = null

        @JvmStatic
        fun getInstance(): GlobalFragment = instance ?: GlobalFragment().also { instance = it }

        /** The next one starts empty. */
        @JvmStatic
        fun forgetInstance() {
            instance = null
        }
    }
}
