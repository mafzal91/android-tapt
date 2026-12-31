package com.linute.linute.MainContent.Settings

import android.os.Bundle
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.tooling.preview.Preview
import com.linute.linute.Compose.TaptTheme
import com.linute.linute.Compose.TaptToolbar
import com.linute.linute.Compose.plainText
import com.linute.linute.Compose.scrollBar
import com.linute.linute.R
import com.linute.linute.UtilsAndHelpers.BaseSocketActivity

/** The licenses of the libraries in the app. */
class AttributionsActivity : BaseSocketActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A file, because the build replaces a string over 32 KB with "STRING_TOO_LARGE"
        val text = resources.openRawResource(R.raw.attributions).bufferedReader().use { it.readText() }
        setContentView(ComposeView(this).apply {
            setContent {
                TaptTheme { AttributionsScreen(text, onBack = { onBackPressedDispatcher.onBackPressed() }) }
            }
        })
    }
}

@Composable
private fun AttributionsScreen(text: String, onBack: () -> Unit) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize()) {
        TaptToolbar("Attributions", onBack)
        Box(
            Modifier
                .fillMaxWidth()
                .scrollBar(scroll)
                .verticalScroll(scroll)
                .padding(horizontal = dimensionResource(R.dimen.activity_horizontal_margin)),
        ) {
            // With the focus on it, the page keys of a connected keyboard scroll the text
            Text(text, Modifier.fillMaxWidth().focusable(), style = plainText())
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AttributionsPreview() {
    TaptTheme { AttributionsScreen("Tapt uses the following software.\n\nApache License 2.0", onBack = {}) }
}
