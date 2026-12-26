package com.linute.linute.Compose

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment

/** Compose inside a fragment, the way the app's own screens will use it. */
class ThemePreviewFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { TaptTheme { ThemePreviewScreen() } }
        }
}

@Composable
fun ThemePreviewScreen() {
    var taps by rememberSaveable { mutableIntStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Swatch("Primary", colors.primary, colors.onPrimary)
            Swatch("Secondary", colors.secondary, colors.onSecondary)
            Swatch("Error", colors.error, colors.onError)

            Text("Header", style = MaterialTheme.typography.bodyLarge)
            Text("Body", style = MaterialTheme.typography.bodyMedium)
            Text("Small", style = MaterialTheme.typography.bodySmall)
            Text("Veneer", style = TextStyle(fontFamily = TaptFonts.veneer(), fontSize = 32.sp))
            Text("Abadi", style = TextStyle(fontFamily = TaptFonts.abadi(), fontSize = 32.sp))

            Button(onClick = { taps++ }) { Text("Tapped $taps") }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Type here") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun Swatch(name: String, color: Color, onColor: Color) {
    Text(name, Modifier.fillMaxWidth().background(color).padding(16.dp), color = onColor)
}

@Preview
@Composable
private fun ThemePreview() {
    TaptTheme { ThemePreviewScreen() }
}
