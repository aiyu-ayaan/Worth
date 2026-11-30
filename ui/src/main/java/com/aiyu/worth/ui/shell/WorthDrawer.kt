package com.aiyu.worth.ui.shell

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.WorthMark
import com.aiyu.worth.ui.navigation.HomeRoute
import com.aiyu.worth.ui.navigation.Section
import com.aiyu.worth.ui.theme.Dimens

/** Drawer content under the [com.aiyu.worth.ui.components.PushDrawer] card. */
@Composable
fun WorthDrawerSheet(isCurrent: (Any) -> Boolean, onNavigate: (Any) -> Unit) {
    Column(
        Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Dimens.md, vertical = Dimens.lg)
    ) {
        Row(Modifier.padding(horizontal = Dimens.md, vertical = Dimens.lg), verticalAlignment = Alignment.CenterVertically) {
            WorthMark()
            Spacer(Modifier.width(Dimens.md))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmallEmphasized)
        }
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.section_home)) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
            selected = isCurrent(HomeRoute),
            onClick = { onNavigate(HomeRoute) },
        )
        Section.entries.forEach { section ->
            NavigationDrawerItem(
                label = { Text(stringResource(section.title)) },
                icon = { Icon(section.icon, contentDescription = null) },
                selected = isCurrent(section.route),
                onClick = { onNavigate(section.route) },
            )
        }
    }
}
