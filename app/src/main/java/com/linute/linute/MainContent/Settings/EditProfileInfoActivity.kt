@file:Suppress("DEPRECATION") // the platform's own fragments, as long as the photo page is one

package com.linute.linute.MainContent.Settings

import android.app.Fragment
import android.os.Bundle
import android.view.MenuItem
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.Toolbar
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity

/** Edit Profile: a list, and a page for each thing in it. */
class EditProfileInfoActivity : BaseSocketActivity() {

    private lateinit var toolbar: Toolbar

    /** Whether the screens before have to load the profile again. */
    private var isUpdateNeeded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        toolbar = findViewById(R.id.settingactivity_toolbar)
        toolbar.setNavigationIcon(R.drawable.ic_action_navigation_arrow_back_inverted)
        setSupportActionBar(toolbar)

        if (savedInstanceState == null) {
            fragmentManager.beginTransaction().replace(R.id.setting_fragment, EditProfileListFragment()).commit()
        }

        // The platform's fragments don't go back by themselves on Android 16
        val closePage = object : OnBackPressedCallback(fragmentManager.backStackEntryCount > 0) {
            override fun handleOnBackPressed() = fragmentManager.popBackStack()
        }
        fragmentManager.addOnBackStackChangedListener { closePage.isEnabled = fragmentManager.backStackEntryCount > 0 }
        onBackPressedDispatcher.addCallback(this, closePage)
    }

    fun setTitle(title: String) {
        toolbar.title = title
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != android.R.id.home) return false
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    fun addFragmentToStack(fragment: Fragment) {
        fragmentManager.beginTransaction()
            .replace(R.id.setting_fragment, fragment)
            .addToBackStack("setting")
            .commit()
    }

    // Tells the screen before right away, not when leaving, so every way back reports it
    fun setMainActivityNeedsToUpdate(isNeeded: Boolean) {
        isUpdateNeeded = isNeeded
        setResult(if (isNeeded) RESULT_OK else RESULT_CANCELED)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("need_update", isUpdateNeeded)
        super.onSaveInstanceState(outState)
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        setMainActivityNeedsToUpdate(savedInstanceState.getBoolean("need_update"))
    }
}
