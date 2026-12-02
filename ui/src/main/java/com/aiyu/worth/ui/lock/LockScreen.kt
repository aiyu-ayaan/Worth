package com.aiyu.worth.ui.lock

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.WorthMark
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.rememberReducedMotion
import kotlinx.coroutines.flow.first

/** Covers the whole app until the owner authenticates. The prompt opens by itself; the button retries. */
@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val unlocker = rememberUnlocker(onUnlocked)
    val latest by rememberUpdatedState(unlocker)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        // BiometricPrompt silently does nothing unless the activity is resumed.
        lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
        if (latest.deviceSecure) latest.run()
    }
    val reduced = rememberReducedMotion()
    val drop = remember { Animatable(if (reduced) 1f else 0f) }
    val spring = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { drop.animateTo(1f, spring) }

    val c = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(Dimens.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                WorthMark(size = 120.dp, drop = drop.value)
                Spacer(Modifier.height(Dimens.xl))
                Text(
                    stringResource(if (unlocker.deviceSecure) R.string.lock_title else R.string.lock_setup_title),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(Dimens.sm))
                Text(
                    stringResource(if (unlocker.deviceSecure) R.string.lock_body else R.string.lock_setup_body),
                    Modifier.widthIn(max = 480.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = c.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                unlocker.error?.let {
                    Spacer(Modifier.height(Dimens.md))
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium, color = c.error, textAlign = TextAlign.Center)
                }
            }
        }
        Button(onClick = unlocker.run, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 56.dp)) {
            Icon(if (unlocker.deviceSecure) Icons.Rounded.Fingerprint else Icons.Rounded.Settings, null, Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
            Text(stringResource(if (unlocker.deviceSecure) R.string.lock_unlock else R.string.lock_open_settings), style = MaterialTheme.typography.titleMedium)
        }
        // Dev aid: only a debuggable build shows it, so a release APK can never skip the lock.
        val debuggable = LocalContext.current.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) {
            TextButton(onClick = onUnlocked, modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 48.dp)) {
                Text(stringResource(R.string.lock_dev_skip))
            }
        }
    }
}
