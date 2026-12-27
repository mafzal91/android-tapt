@file:Suppress("DEPRECATION") // the settings page uses Android's old preferences

package com.linute.linute.AnonChat

import android.content.Intent
import android.preference.Preference
import android.preference.PreferenceCategory
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.linute.linute.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The way into the anonymous chat settings. It is there only while the server has the feature. */
object AnonChatSettingsRow {

    const val KEY = "anon_chat"

    /** Asks the server each time [activity] comes to the front, and shows or hides the row. */
    @JvmStatic
    fun attach(activity: AppCompatActivity, category: PreferenceCategory) {
        val row = Preference(activity).apply {
            key = KEY
            order = -1 // above the others
            isPersistent = false
            setTitle(R.string.anon_chat_title)
            setOnPreferenceClickListener {
                activity.startActivity(Intent(activity, AnonChatSettingsActivity::class.java))
                true
            }
        }
        activity.lifecycleScope.launch {
            AnonChats.store.state.map { it.isOn }.distinctUntilChanged().collect { on ->
                if (on) category.addPreference(row) else category.removePreference(row)
            }
        }
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.STARTED) { AnonChats(activity).loadSettings() }
        }
    }
}
