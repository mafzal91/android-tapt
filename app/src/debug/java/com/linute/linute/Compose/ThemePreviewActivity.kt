package com.linute.linute.Compose

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/**
 * Shows the theme, only in debug builds. No screen of the app links to it:
 * adb shell am start -n al.mafz.tapt/com.linute.linute.Compose.ThemePreviewActivity
 */
class ThemePreviewActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .add(android.R.id.content, ThemePreviewFragment())
                .commit()
        }
    }
}
