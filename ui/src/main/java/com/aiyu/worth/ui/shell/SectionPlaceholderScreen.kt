package com.aiyu.worth.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.ShapeIcon
import com.aiyu.worth.ui.navigation.Section
import com.aiyu.worth.ui.theme.Dimens

/** Stand-in for a section until its milestone lands. */
@Composable
fun SectionPlaceholderScreen(section: Section, onBack: (() -> Unit)?, onOpenSettings: (() -> Unit)? = null) {
    val tone = section.tone.tone
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(section.title)) },
                navigationIcon = {
                    if (onBack != null) IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (onOpenSettings != null) IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.section_settings))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(Dimens.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.lg, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShapeIcon(section.icon, MaterialShapes.Cookie9Sided, tone.container, tone.onContainer, size = Dimens.xxxl * 2, iconSize = Dimens.xxl)
            Text(stringResource(section.title), style = MaterialTheme.typography.headlineSmall)
            Text(
                stringResource(section.body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.common_coming_soon),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
