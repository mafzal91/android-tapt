package com.linute.linute.Compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.linute.linute.R

/** Instead of a list of people that didn't load. */
@Composable
internal fun PeopleDidNotLoad(onReload: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = CenterOfAPage) {
        Text(stringResource(R.string.people_did_not_load), style = plainText().copy(textAlign = TextAlign.Center))
        ReloadButton(onReload)
    }
}

/** At the end of a list: more is on its way, or didn't come. */
@Composable
internal fun MoreOrReload(waitsForTap: Boolean, onReload: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = CenterOfAPage) {
        if (waitsForTap) ReloadButton(onReload)
        else SmallWheel(Modifier.padding(dimensionResource(R.dimen.activity_horizontal_margin)))
    }
}

@Composable
private fun ReloadButton(onReload: () -> Unit) =
    TaptButton("Reload", onReload, Modifier.padding(dimensionResource(R.dimen.half_margin)))

@Preview(showBackground = true, widthDp = 300)
@Composable
private fun ReloadPreview() {
    TaptTheme {
        Column {
            PeopleDidNotLoad({})
            MoreOrReload(waitsForTap = true) {}
        }
    }
}
