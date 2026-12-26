package com.linute.linute.AnonChat

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.linute.linute.AnonChat.AnonTermsGate.State
import com.linute.linute.Compose.TaptTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class)
class AnonTermsDialogTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val terms = AnonChatTerms("https://tapt.test/terms", "1")
    private var state by mutableStateOf<State>(State.Loading)
    private val taps = mutableListOf<String>()

    @Before
    fun setUp() {
        rule.setContent {
            TaptTheme {
                AnonTermsDialog(state, { taps += it }, { taps += "agree" }, { taps += "again" }, { taps += "not now" })
            }
        }
    }

    private fun show(new: State) {
        state = new
        rule.waitForIdle()
    }

    @Test
    fun loading() {
        rule.onNodeWithText("House rules first").assertIsDisplayed()
        rule.onNodeWithText("I agree").assertIsNotEnabled()
        rule.onNodeWithText("Read the terms").assertDoesNotExist()
        rule.onNodeWithText("Not now").performClick()
        assertEquals(listOf("not now"), taps)
    }

    @Test
    fun shown() {
        show(State.Shown(terms))
        rule.onNodeWithText("Before you chat, read our terms. The short version: a mask is no excuse to be awful.")
            .assertIsDisplayed()
        rule.onNodeWithText("The rules just changed. Have another look.").assertDoesNotExist()
        rule.onNodeWithText("Read the terms").performScrollTo().performClick()
        rule.onNodeWithText("I agree").performClick()
        assertEquals(listOf(terms.url, "agree"), taps)
    }

    @Test
    fun changedSendingAndFailed() {
        show(State.Shown(terms, changed = true))
        rule.onNodeWithText("The rules just changed. Have another look.").assertIsDisplayed()

        show(State.Shown(terms, sending = true))
        rule.onNodeWithText("I agree").assertIsNotEnabled()

        show(State.Shown(terms, sendFailed = true))
        rule.onNodeWithText("Error communicating with server.", substring = true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("I agree").assertIsEnabled()
    }

    @Test
    fun loadFailed() {
        show(State.LoadFailed)
        rule.onNodeWithText("I agree").assertDoesNotExist()
        rule.onNodeWithText("Try again").performClick()
        assertEquals(listOf("again"), taps)
    }

    @Test
    fun backIsNotNow() {
        rule.runOnUiThread { ShadowDialog.getLatestDialog().onBackPressed() }
        rule.waitForIdle()
        assertEquals(listOf("not now"), taps)
    }

    @Test
    fun theLinkOpensTheBrowserAndNothingElse() {
        val app = shadowOf(rule.activity)
        openTerms(rule.activity, "intent://tapt.test#Intent;scheme=file;end")
        openTerms(rule.activity, "javascript:alert(1)")
        assertNull(app.nextStartedActivity)

        openTerms(rule.activity, terms.url)
        val intent = app.nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals(terms.url, intent.dataString)
    }
}
