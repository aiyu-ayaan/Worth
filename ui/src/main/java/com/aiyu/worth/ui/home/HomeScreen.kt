package com.aiyu.worth.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.MenuIcon
import com.aiyu.worth.ui.components.ShapeIcon
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.WorthMark
import com.aiyu.worth.ui.components.sharedBoundsOrSelf
import com.aiyu.worth.ui.components.sharedElementOrSelf
import com.aiyu.worth.ui.navigation.Section
import com.aiyu.worth.ui.theme.Dimens

/** M1 shell Home: brand header and section cards that container-transform into their screens. Dashboard lands in M4. */
@Composable
fun HomeScreen(onOpenDrawer: () -> Unit, drawerProgress: () -> Float, onOpen: (Section) -> Unit) {
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val menuLabel = stringResource(R.string.cd_open_menu)
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scroll,
                navigationIcon = {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.semantics { contentDescription = menuLabel }) {
                        MenuIcon(progress = drawerProgress)
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WorthMark(Modifier.sharedElementOrSelf(SharedKeys.MARK), size = Dimens.xxl)
                        Spacer(Modifier.width(Dimens.md))
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                },
            )
        },
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = Dimens.sectionCardMin),
            contentPadding = PaddingValues(
                start = Dimens.gutter, end = Dimens.gutter,
                top = padding.calculateTopPadding() + Dimens.sm, bottom = padding.calculateBottomPadding() + Dimens.xl
            ),
            horizontalArrangement = Arrangement.spacedBy(Dimens.md),
            verticalArrangement = Arrangement.spacedBy(Dimens.md),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.sm)) {
                    Text(stringResource(R.string.home_welcome_title), style = MaterialTheme.typography.headlineMediumEmphasized)
                    Text(
                        stringResource(R.string.home_welcome_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(Section.entries, key = { it.name }) { section -> SectionCard(section) { onOpen(section) } }
        }
    }
}

@Composable
private fun SectionCard(section: Section, onClick: () -> Unit) {
    val shape = MaterialTheme.shapes.largeIncreased
    val tone = section.tone.tone
    Card(
        onClick = onClick,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Dimens.sectionCardMin)
            .sharedBoundsOrSelf(SharedKeys.section(section.name), shape),
    ) {
        Column(Modifier.padding(Dimens.lg), verticalArrangement = Arrangement.spacedBy(Dimens.md)) {
            ShapeIcon(section.icon, MaterialShapes.Cookie9Sided, tone.container, tone.onContainer)
            Text(stringResource(section.title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(section.body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
            )
        }
    }
}
