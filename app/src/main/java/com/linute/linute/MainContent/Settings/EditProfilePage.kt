@file:Suppress("DEPRECATION") // the platform's own fragments, as long as the photo page is one

package com.linute.linute.MainContent.Settings

import android.app.Fragment
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ProgressBar
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.edit
import com.linute.linute.API.LSDKUser
import com.linute.linute.Compose.TaptButton
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.UtilsAndHelpers.LinuteConstants
import com.linute.linute.UtilsAndHelpers.LinuteUser
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/**
 * A page of Edit Profile, which changes one thing and saves it.
 *
 * @param isShownElsewhere whether the screens before have to load the profile again
 */
abstract class EditProfilePage(private val title: String, private val isShownElsewhere: Boolean) : Fragment() {

    private val screen get() = activity as EditProfileInfoActivity?

    protected lateinit var saved: SharedPreferences
        private set

    private var isSaving by mutableStateOf(false)
    private var closesOnResume = false

    @Composable
    protected abstract fun Page(isSaving: Boolean)

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val screen = screen!!
        saved = screen.getSharedPreferences(LinuteConstants.SHARED_PREF_NAME, Context.MODE_PRIVATE)
        screen.setTitle(title)
        return ComposeView(screen).apply {
            // Or what was changed would get lost between this page and the list when Android makes them again
            setTag(androidx.compose.ui.R.id.compose_view_saveable_id_tag, title)
            setContent { TaptTheme { Page(isSaving) } }
        }
    }

    /** Sends [info], and keeps what the server answers. Then the page closes. */
    protected fun save(info: Map<String, String>, keep: SharedPreferences.Editor.(LinuteUser) -> Unit) {
        isSaving = true
        LSDKUser(screen!!).updateUserInfo(info, null, object : Callback {
            override fun onFailure(call: Call, e: IOException) = finish { Utils.showBadConnectionToast(it) }

            override fun onResponse(call: Call, response: Response) {
                val body = response.body!!.string()
                val user = try {
                    if (response.isSuccessful) LinuteUser(JSONObject(body)) else null.also { Log.e("EditProfilePage", body) }
                } catch (e: JSONException) {
                    e.printStackTrace()
                    null
                }
                if (user == null) return finish { Utils.showServerErrorToast(it) }

                // Also when the page is gone by now
                saved.edit { keep(user) }
                finish {
                    Utils.showSavedToast(it)
                    if (isShownElsewhere) it.setMainActivityNeedsToUpdate(true)
                    if (isResumed) fragmentManager.popBackStack()
                    else closesOnResume = true // going back now would crash
                }
            }
        })
    }

    /** Nothing happens when the page is gone by now. */
    private fun finish(then: (EditProfileInfoActivity) -> Unit) {
        screen?.runOnUiThread {
            val screen = screen ?: return@runOnUiThread
            isSaving = false
            then(screen)
        }
    }

    override fun onResume() {
        super.onResume()
        if (closesOnResume) {
            closesOnResume = false
            fragmentManager.popBackStack()
        }
    }

    override fun onStop() {
        super.onStop()
        screen!!.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view?.windowToken, 0)
    }
}

/** Android leaves out half a pixel, Compose would go up. */
val CenterOfAPage = Alignment.Horizontal { size, space, _ -> (space - size) / 2 }

/** At the bottom. */
@Composable
fun BoxScope.SaveButton(onSave: () -> Unit) =
    TaptButton("Save Changes", onSave, Modifier.align(Alignment.BottomCenter).fillMaxWidth())

/** Android's own small one, instead of the button. */
@Composable
fun SavingWheel(modifier: Modifier = Modifier) =
    AndroidView({ ProgressBar(it, null, android.R.attr.progressBarStyleSmall) }, modifier)
