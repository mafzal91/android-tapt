package com.linute.linute.Compose

import androidx.appcompat.R
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Color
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
 * The blue bar with a back arrow and a title, the same as the Toolbar of the older screens. The title
 * doesn't grow with the phone's font size, as there. With an elevation it has a shadow, which falls
 * on what comes after it in a Column.
 *
 * @param onBar for a tap beside the arrow
 * @param icon instead of the arrow. A tap on it is [onBack] too
 * @param end an icon at the other side
 */
@Composable
fun TaptToolbar(
    title: String,
    onBack: () -> Unit,
    elevation: Dp = 0.dp,
    onBar: (() -> Unit)? = null,
    icon: @Composable () -> Unit = { BackArrow() },
    end: @Composable () -> Unit = {},
) {
    val titleSize = dimensionResource(R.dimen.abc_text_size_title_material_toolbar)
    TaptBar(
        MaterialTheme.colorScheme.primary,
        onBack,
        Modifier
            .zIndex(1f) // or a background below would cover the shadow
            .shadow(elevation, clip = false) // the ripple of the arrow is rounder than the bar
            .then(if (onBar != null) Modifier.clickable(interactionSource = null, indication = null, onClick = onBar) else Modifier),
        icon,
    ) {
        Box(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = plainText(with(LocalDensity.current) { titleSize.toSp() })
                    .copy(color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Medium),
            )
        }
        end()
    }
}

/**
 * A bar with an icon at its start, and room for something else. Its sizes are the Toolbar's own, so
 * they fit a phone on its side and a tablet too.
 */
@Composable
internal fun TaptBar(
    color: Color,
    onIcon: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit = { BackArrow() },
    content: @Composable RowScope.() -> Unit,
) {
    val start = dimensionResource(R.dimen.abc_action_bar_default_padding_start_material)
    val contentStart = dimensionResource(R.dimen.abc_action_bar_content_inset_with_nav)
    val iconWidth = 56.dp

    Row(
        modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.abc_action_bar_default_height_material))
            .background(color)
            .padding(horizontal = start),
        verticalAlignment = CenterOfARow,
    ) {
        Box(
            Modifier
                .width(iconWidth)
                .fillMaxHeight()
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = false, color = Color.White),
                    role = Role.Button,
                    onClick = onIcon,
                ),
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.width(contentStart - start - iconWidth))
        content()
    }
}

@Composable
internal fun BackArrow() = Icon(
    painterResource(com.linute.linute.R.drawable.ic_action_navigation_arrow_back_inverted),
    stringResource(R.string.abc_action_bar_up_description),
    tint = Color.White,
)

/** The middle, rounded as Android does it. Alignment.CenterVertically can be one pixel lower. */
internal val CenterOfARow = Alignment.Vertical { height, space -> (space - height) / 2 }

// The same for a whole page

internal val CenterOfAPage = Alignment.Horizontal { size, space, _ -> (space - size) / 2 }

internal val TopOfAPage = Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, 0) }

internal val BottomOfAPage =
    Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, space.height - size.height) }

internal val CenterOfAPlace =
    Alignment { size, space, _ -> IntOffset((space.width - size.width) / 2, (space.height - size.height) / 2) }
