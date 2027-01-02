package com.linute.linute.Compose

import android.widget.ProgressBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

// Android's own wheels, which turn for as long as something loads

@Composable
fun SmallWheel(modifier: Modifier = Modifier) =
    AndroidView({ ProgressBar(it, null, android.R.attr.progressBarStyleSmall) }, modifier)

@Composable
fun Wheel(modifier: Modifier = Modifier) = AndroidView(::ProgressBar, modifier)

@Composable
fun LargeWheel(modifier: Modifier = Modifier) =
    AndroidView({ ProgressBar(it, null, android.R.attr.progressBarStyleLarge) }, modifier)
