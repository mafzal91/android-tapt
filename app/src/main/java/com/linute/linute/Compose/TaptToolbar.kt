package com.linute.linute.Compose

import androidx.appcompat.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * The blue bar with a back arrow and a title, the same as the Toolbar of the older screens. Its
 * sizes are the Toolbar's own, so they fit a phone on its side and a tablet too. The title doesn't
 * grow with the phone's font size, as there. With an elevation it has a shadow, which falls on what
 * comes after it in a Column.
 */
@Composable
fun TaptToolbar(title: String, onBack: () -> Unit, elevation: Dp = 0.dp) {
    val colors = MaterialTheme.colorScheme
    val start = dimensionResource(R.dimen.abc_action_bar_default_padding_start_material)
    val titleStart = dimensionResource(R.dimen.abc_action_bar_content_inset_with_nav)
    val titleSize = dimensionResource(R.dimen.abc_text_size_title_material_toolbar)
    val arrowWidth = 56.dp

    Row(
        Modifier
            .zIndex(1f) // or a background below would cover the shadow
            .shadow(elevation, clip = false) // the ripple of the arrow is rounder than the bar
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.abc_action_bar_default_height_material))
            .background(colors.primary)
            .padding(start = start),
        verticalAlignment = CenterOfARow,
    ) {
        Box(
            Modifier
                .width(arrowWidth)
                .fillMaxHeight()
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = false, color = colors.onPrimary),
                    role = Role.Button,
                    onClick = onBack,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(com.linute.linute.R.drawable.ic_action_navigation_arrow_back_inverted),
                stringResource(R.string.abc_action_bar_up_description),
                tint = colors.onPrimary,
            )
        }
        Text(
            title,
            Modifier.padding(start = titleStart - start - arrowWidth),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = plainText(with(LocalDensity.current) { titleSize.toSp() })
                .copy(color = colors.onPrimary, fontWeight = FontWeight.Medium),
        )
    }
}

/** The middle, rounded as Android does it. Alignment.CenterVertically can be one pixel lower. */
internal val CenterOfARow = Alignment.Vertical { height, space -> (space - height) / 2 }

// The same for a whole page

internal val CenterOfAPage = Alignment.Horizontal { size, space, _ -> (space - size) / 2 }

internal val TopOfAPage = Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, 0) }

internal val CenterOfAPlace =
    Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, (space.height - size.height) / 2) }
