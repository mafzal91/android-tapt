package com.linute.linute.Compose

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The first Compose screen: it draws in a fragment, reacts, and has the app's colors. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class ThemePreviewTest {

    @get:Rule
    val rule = createAndroidComposeRule<ThemePreviewActivity>()

    @Test
    fun showsColorsAndFonts() {
        for (text in listOf("Primary", "Secondary", "Error", "Header", "Body", "Small", "Veneer", "Abadi")) {
            rule.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun reactsToTapsAndTyping() {
        rule.onNodeWithText("Tapped 0").performScrollTo().performClick()
        rule.onNodeWithText("Tapped 1").assertIsDisplayed()

        rule.onNodeWithText("Type here").performScrollTo().performTextInput("hello")
        rule.onNodeWithText("hello").assertIsDisplayed()
    }

    @Test
    fun keepsItsStateWhenAndroidMakesTheScreenAgain() {
        rule.onNodeWithText("Tapped 0").performScrollTo().performClick()
        rule.activityRule.scenario.recreate()
        rule.onNodeWithText("Tapped 1").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun stopsWhenTheFragmentsViewIsGone() {
        rule.waitForIdle()
        lateinit var view: ComposeView
        rule.runOnUiThread {
            val manager = rule.activity.supportFragmentManager
            val fragment = manager.fragments.single()
            view = fragment.requireView() as ComposeView
            assertTrue(view.hasComposition)
            manager.beginTransaction().remove(fragment).commitNow()
        }
        assertFalse(view.hasComposition)
    }

    @Test
    fun themeHasTheAppsColorsAndTextSizes() {
        lateinit var colors: ColorScheme
        lateinit var type: Typography
        rule.runOnUiThread {
            val fragment = rule.activity.supportFragmentManager.fragments.single()
            (fragment.requireView() as ComposeView).setContent {
                TaptTheme {
                    colors = MaterialTheme.colorScheme
                    type = MaterialTheme.typography
                }
            }
        }
        rule.waitForIdle()

        assertEquals(Color(0xFF173856), colors.primary)
        assertEquals(Color(0xFF52B9F4), colors.secondary)
        assertEquals(Color.White, colors.background)
        assertEquals(16.sp, type.bodyLarge.fontSize)
        assertEquals(14.sp, type.bodyMedium.fontSize)
        assertEquals(12.sp, type.bodySmall.fontSize)
    }
}
