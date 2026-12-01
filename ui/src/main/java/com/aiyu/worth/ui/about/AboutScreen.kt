package com.aiyu.worth.ui.about

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import com.aiyu.worth.core.profile.GitHubProfile
import com.aiyu.worth.core.profile.GitHubUser
import com.aiyu.worth.core.update.Releases
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.LinkRow
import com.aiyu.worth.ui.components.SectionHeader
import com.aiyu.worth.ui.components.groupedShape
import com.aiyu.worth.ui.theme.Dimens

private const val DEVELOPER = "aiyu-ayaan"
private const val GITHUB_URL = "https://github.com/aiyu-ayaan"
private const val PORTFOLIO_URL = "https://aiyu.co.in"
private const val SOURCE_URL = "https://github.com/${Releases.REPOSITORY}"

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    onOpenAcknowledgements: () -> Unit,
) {
    val context = LocalContext.current
    val open = { url: String -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val info = remember(context) { runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull() }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val c = MaterialTheme.colorScheme
    val rowColors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow)

    // Live from GitHub; the placeholder below shows while offline or rate limited.
    val user by produceState<GitHubUser?>(null) { value = GitHubProfile.fetch(DEVELOPER) }
    val avatar by produceState<ImageBitmap?>(null, user?.avatarUrl) {
        value = user?.avatarUrl
            ?.let { GitHubProfile.avatar(it) }
            ?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                subtitle = { Text(stringResource(R.string.about_tagline)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = c.surface,
                    scrolledContainerColor = c.surface,
                ),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutter)
                .padding(bottom = Dimens.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            SectionHeader(stringResource(R.string.about_app))
            ListItem(
                headlineContent = { Text(stringResource(R.string.app_name)) },
                supportingContent = {
                    Text(
                        stringResource(
                            R.string.about_version,
                            info?.versionName ?: stringResource(R.string.about_version_unknown),
                            info?.let(PackageInfoCompat::getLongVersionCode) ?: 0L,
                        ),
                    )
                },
                leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
                colors = rowColors,
                modifier = Modifier.clip(groupedShape(0, 2)),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.about_privacy)) },
                supportingContent = { Text(stringResource(R.string.about_privacy_desc)) },
                leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                colors = rowColors,
                modifier = Modifier.clip(groupedShape(1, 2)),
            )

            SectionHeader(stringResource(R.string.about_developer))
            Surface(
                shape = groupedShape(0, 3),
                color = c.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(Dimens.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(c.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        val picture = avatar
                        if (picture != null) {
                            Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Text(
                                stringResource(R.string.about_avatar_initial),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = c.onPrimary,
                            )
                        }
                    }
                    Text(user?.name ?: DEVELOPER, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = Dimens.sm))
                    if (user?.name != null) {
                        Text("@$DEVELOPER", style = MaterialTheme.typography.labelLarge, color = c.primary)
                    }
                    Text(
                        user?.bio ?: stringResource(R.string.about_built),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    user?.let { u ->
                        Text(
                            listOfNotNull(
                                u.location,
                                pluralStringResource(R.plurals.about_followers, u.followers, u.followers),
                                pluralStringResource(R.plurals.about_repos, u.publicRepos, u.publicRepos),
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            LinkRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.about_github),
                subtitle = GITHUB_URL.removePrefix("https://"),
                external = true,
                modifier = Modifier.clip(groupedShape(1, 3)).background(c.surfaceContainerLow),
            ) { open(GITHUB_URL) }
            LinkRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.about_portfolio),
                subtitle = PORTFOLIO_URL.removePrefix("https://"),
                external = true,
                modifier = Modifier.clip(groupedShape(2, 3)).background(c.surfaceContainerLow),
            ) { open(PORTFOLIO_URL) }

            SectionHeader(stringResource(R.string.about_open_source))
            LinkRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.about_source),
                subtitle = SOURCE_URL.removePrefix("https://"),
                external = true,
                modifier = Modifier.clip(groupedShape(0, 2)).background(c.surfaceContainerLow),
            ) { open(SOURCE_URL) }
            LinkRow(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.about_acknowledgements),
                subtitle = stringResource(R.string.about_acknowledgements_desc),
                modifier = Modifier.clip(groupedShape(1, 2)).background(c.surfaceContainerLow),
                onClick = onOpenAcknowledgements,
            )
        }
    }
}

/** Name, project URL, license. Keep in sync with gradle/libs.versions.toml. */
private data class Library(val name: String, val url: String, val license: String)

private const val APACHE = "Apache License 2.0"

private val libraries = listOf(
    Library("Kotlin", "https://github.com/JetBrains/kotlin", APACHE),
    Library("kotlinx.coroutines", "https://github.com/Kotlin/kotlinx.coroutines", APACHE),
    Library("kotlinx.serialization", "https://github.com/Kotlin/kotlinx.serialization", APACHE),
    Library("Jetpack Compose", "https://developer.android.com/jetpack/compose", APACHE),
    Library("Material 3 for Compose", "https://developer.android.com/jetpack/androidx/releases/compose-material3", APACHE),
    Library("Material Icons Extended", "https://developer.android.com/jetpack/androidx/releases/compose-material", APACHE),
    Library("AndroidX Navigation Compose", "https://developer.android.com/jetpack/androidx/releases/navigation", APACHE),
    Library("AndroidX Core KTX", "https://developer.android.com/jetpack/androidx/releases/core", APACHE),
    Library("AndroidX Core SplashScreen", "https://developer.android.com/jetpack/androidx/releases/core", APACHE),
    Library("AndroidX Lifecycle", "https://developer.android.com/jetpack/androidx/releases/lifecycle", APACHE),
    Library("AndroidX Activity Compose", "https://developer.android.com/jetpack/androidx/releases/activity", APACHE),
    Library("AndroidX DataStore", "https://developer.android.com/jetpack/androidx/releases/datastore", APACHE),
    Library("AndroidX Room", "https://developer.android.com/jetpack/androidx/releases/room", APACHE),
    Library("Hilt (Dagger)", "https://github.com/google/dagger", APACHE),
    Library("KSP", "https://github.com/google/ksp", APACHE),
)

@Composable
fun AcknowledgementsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val open = { url: String -> context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val c = MaterialTheme.colorScheme

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.about_acknowledgements)) },
                subtitle = { Text(stringResource(R.string.about_acknowledgements_subtitle)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = c.surface,
                    scrolledContainerColor = c.surface,
                ),
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.gutter)
                .padding(top = Dimens.sm, bottom = Dimens.xl),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            libraries.forEachIndexed { index, lib ->
                LinkRow(
                    icon = null,
                    title = lib.name,
                    subtitle = "${lib.license}\n${lib.url.removePrefix("https://")}",
                    external = true,
                    modifier = Modifier
                        .clip(groupedShape(index, libraries.size))
                        .background(c.surfaceContainerLow),
                ) { open(lib.url) }
            }
        }
    }
}
