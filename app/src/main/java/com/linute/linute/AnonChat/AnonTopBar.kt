package com.linute.linute.AnonChat

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.linute.linute.R

/** The bar at the top of a screen that has no toolbar of its own. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AnonTopBar(title: @Composable () -> Unit, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val white = MaterialTheme.colorScheme.onPrimary
    TopAppBar(
        title = title,
        navigationIcon = {
            IconButton(onBack) {
                Icon(
                    painterResource(R.drawable.ic_action_navigation_arrow_back_inverted),
                    stringResource(androidx.appcompat.R.string.abc_action_bar_up_description),
                )
            }
        },
        actions = actions,
        // The activity already keeps clear of the bars
        windowInsets = WindowInsets(0, 0, 0, 0),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = white,
            navigationIconContentColor = white,
            actionIconContentColor = white,
        ),
    )
}
