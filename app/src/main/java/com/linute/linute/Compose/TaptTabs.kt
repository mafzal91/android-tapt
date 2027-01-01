package com.linute.linute.Compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * The names of the pages, with a line under the open one that moves with the finger. Looks like the
 * TabLayout of the older screens: as wide as a phone, and in the middle of a tablet.
 *
 * @param accent the color of the line and of the open tab's name
 * @param keepsRoom for a second line, also when no name needs it. With a large font there is an empty
 *   space below the tabs then, as the older screens have it in an AppBarLayout
 */
@Composable
fun TaptTabs(
    names: List<String>,
    pager: PagerState,
    accent: Color = MaterialTheme.colorScheme.onPrimary,
    keepsRoom: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val isTablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    Layout(
        content = {
            names.forEachIndexed { page, name ->
                val isOpen = pager.currentPage == page
                Tab(name, isOpen, if (isOpen) accent else MaterialTheme.colorScheme.onPrimary) {
                    scope.launch { pager.animateScrollToPage(page) }
                }
            }
            Box(Modifier.height(2.dp).background(accent))
            Text("\n", Modifier.clearAndSetSemantics {}, style = plainText(12.sp))
        },
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).selectableGroup(),
    ) { parts, space ->
        val tabs = parts.take(names.size)
        val widest = tabs.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val isInTheMiddle = isTablet && widest * tabs.size <= space.maxWidth - 32.dp.roundToPx()
        val width = if (isInTheMiddle) widest else space.maxWidth / tabs.size
        val start = if (isInTheMiddle) (space.maxWidth - width * tabs.size) / 2 else 0

        val height = tabs.maxOf { it.minIntrinsicHeight(width) }.coerceAtLeast(48.dp.roundToPx())
        val placeables = tabs.map { it.measure(Constraints.fixed(width, height)) }
        val line = parts[names.size].measure(Constraints(width, width))
        val room = if (keepsRoom && !isTablet) parts.last().minIntrinsicHeight(width) else 0
        layout(space.maxWidth, maxOf(height, room)) {
            placeables.forEachIndexed { page, tab -> tab.placeRelative(start + page * width, 0) }
            val open = pager.currentPage + pager.currentPageOffsetFraction
            line.placeRelative(start + (open * width).toInt(), height - line.height)
        }
    }
}

@Composable
private fun Tab(name: String, isOpen: Boolean, color: Color, onOpen: () -> Unit) {
    // A name that needs a second line gets smaller letters
    var isLong by remember { mutableStateOf(false) }
    Box(
        Modifier
            .selectable(isOpen, interactionSource = null, indication = ripple(color = Color.Black), role = Role.Tab, onClick = onOpen)
            .padding(horizontal = 12.dp),
        contentAlignment = CenterOfAPlace,
    ) {
        Text(
            name.toUpperCase(Locale.current),
            // TalkBack would spell some words in capital letters
            Modifier.clearAndSetSemantics { text = AnnotatedString(name) },
            maxLines = 2,
            onTextLayout = { if (it.lineCount > 1) isLong = true },
            style = plainText(if (isLong) 12.sp else 14.sp).copy(color = color, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center),
        )
    }
}

/**
 * The pages below the tabs, which a finger pushes to the side. All of them are there from the start,
 * and in the same order on a phone in Arabic, as in a ViewPager.
 */
@Composable
fun TaptPages(pager: PagerState, page: @Composable (Int) -> Unit) {
    // The screen may have gone away while the pages moved
    LaunchedEffect(pager) { if (pager.currentPageOffsetFraction != 0f) pager.scrollToPage(pager.currentPage) }

    val direction = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        HorizontalPager(pager, beyondViewportPageCount = pager.pageCount - 1) {
            CompositionLocalProvider(LocalLayoutDirection provides direction) { page(it) }
        }
    }
}
