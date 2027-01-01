package com.linute.linute.MainContent.Settings

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.linute.linute.API.LSDKUser
import com.linute.linute.Compose.TaptButton
import com.linute.linute.Compose.TaptTextField
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.Utils
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import java.io.IOException

/** Sends a few words to the people who make Tapt. */
class FeedbackActivity : AppCompatActivity() {

    private var sending by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(ComposeView(this).apply {
            setContent {
                TaptTheme { FeedbackScreen(sending, onBack = { onBackPressedDispatcher.onBackPressed() }, onSend = ::send) }
            }
        })
    }

    private fun send(text: String) {
        if (sending) return // two taps before the button is drawn as off
        sending = true
        LSDKUser(this).sendFeedback(text, object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                e.printStackTrace()
                failed()
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
                if (!response.isSuccessful) return failed()
                runOnUiThread {
                    Toast.makeText(
                        this@FeedbackActivity,
                        "Thank you for the feedback. TaptHQ will take a look at it soon",
                        Toast.LENGTH_LONG,
                    ).show()
                    finish()
                }
            }
        })
    }

    private fun failed() = runOnUiThread {
        Utils.showServerErrorToast(this)
        sending = false
    }
}

@Composable
private fun FeedbackScreen(sending: Boolean, onBack: () -> Unit, onSend: (String) -> Unit) {
    val text = rememberTextFieldState()
    var isMissing by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        TaptToolbar("Send Feedback", onBack, elevation = 4.dp)
        TaptTextField(
            text,
            hint = "Tell us what we could do to provide the best experience for you...",
            Modifier
                .padding(dimensionResource(R.dimen.activity_horizontal_margin))
                .fillMaxWidth()
                .height(160.dp),
            enabled = !sending,
            error = if (isMissing) "Please give us some feedback" else null,
            onEdit = { isMissing = false },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        TaptButton(
            "Send",
            onClick = {
                isMissing = text.text.isBlank()
                if (!isMissing) onSend(text.text.toString())
            },
            Modifier.fillMaxWidth(),
            enabled = !sending,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedbackPreview() {
    TaptTheme { FeedbackScreen(sending = false, onBack = {}, onSend = {}) }
}
