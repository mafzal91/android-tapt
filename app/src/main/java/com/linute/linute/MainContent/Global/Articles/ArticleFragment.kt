package com.linute.linute.MainContent.Global.Articles

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.fragment.app.Fragment
import com.linute.linute.API.API_Methods
import com.linute.linute.API.LSDKGlobal
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.MainContent.FeedDetailFragment.FeedDetailPage
import com.linute.linute.Socket.TaptSocket
import com.linute.linute.UtilsAndHelpers.BaseTaptActivity
import com.linute.linute.UtilsAndHelpers.ImpressionHelper
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * An article. Its likes and comments belong to a post.
 *
 * Created by mikhail on 10/25/16.
 */
class ArticleFragment : Fragment() {

    private var article by mutableStateOf<Article?>(null)
    private var numbers by mutableStateOf<ArticleNumbers?>(null)

    private var isCounted = false

    private val userId: String
        get() = requireContext().getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE).getString("userID", "").orEmpty()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val arguments = arguments ?: return
        @Suppress("DEPRECATION") // the typed read needs Android 13
        article = arguments.getParcelable(ARG_ARTICLE)
        if (article == null) load(arguments.getString(ARG_ARTICLE_ID))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        show()
        return ComposeView(requireContext()).apply {
            setContent { TaptTheme { ArticlePage(article, numbers, ::goBack, ::toggleLike, ::openComments) } }
        }
    }

    private fun show() {
        val article = article ?: return
        // The comments may have changed them
        numbers = ArticleNumbers(article)
        if (!isCounted) {
            isCounted = true
            ImpressionHelper.sendImpressionsAsync(null, userId, article.postId)
        }
    }

    private fun load(id: String?) {
        LSDKGlobal(requireContext()).getArticle(id, object : Callback {
            override fun onFailure(call: Call, e: IOException) = fail(e)

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                        Article(JSONObject(it.body.string()))
                    }
                } catch (e: IOException) {
                    return fail(e)
                } catch (e: JSONException) {
                    return fail(e)
                }
                onMain {
                    article = answer
                    show()
                }
            }

            private fun fail(e: Exception) {
                Log.w(TAG, "Couldn't load", e)
                onMain { Utils.showServerErrorToast(context) }
            }

            private fun onMain(run: () -> Unit) {
                activity?.runOnUiThread { if (isAdded) run() }
            }
        })
    }

    private fun goBack() {
        val activity = activity ?: return
        // A deep-linked article is the first screen of ArticleActivity, with nothing to pop
        if (activity is ArticleActivity) activity.finish() else activity.supportFragmentManager.popBackStack()
    }

    private fun toggleLike() {
        val article = article ?: return
        article.isPostLiked = !article.isPostLiked
        if (article.isPostLiked) article.incrementLikes() else article.decrementLikes()
        numbers = ArticleNumbers(article)
        val like = JSONObject().put("user", userId).put("room", article.postId)
        TaptSocket.getInstance()?.emit(API_Methods.VERSION + ":posts:like", like)
    }

    private fun openComments() {
        val post = article?.post ?: return
        (activity as BaseTaptActivity?)?.addFragmentToContainer(FeedDetailPage.newInstance(post, false))
    }

    companion object {
        private val TAG = ArticleFragment::class.java.simpleName

        private const val ARG_ARTICLE = "article"
        private const val ARG_ARTICLE_ID = "articleid"

        @JvmStatic
        fun newInstance(article: Article) = ArticleFragment().apply {
            arguments = Bundle().apply { putParcelable(ARG_ARTICLE, article) }
        }

        @JvmStatic
        fun newInstance(articleId: String?) = ArticleFragment().apply {
            arguments = Bundle().apply { putString(ARG_ARTICLE_ID, articleId) }
        }
    }
}
