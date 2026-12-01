package com.aiyu.worth.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Shared motion constants. Component springs come from MaterialTheme.motionScheme (expressive). */
object WorthMotion {
    const val STAGGER_MILLIS = 30
    const val STAGGER_MAX_ITEMS = 10

    /** Welcome story animations (D29): longer than component springs, so each scene can be read. */
    const val LANDING_MILLIS = 1400
    const val STORY_MILLIS = 1800
    const val LOOP_MILLIS = 2600
}

/** True when the user turned animations off (Accessibility "Remove animations" / developer scale 0). */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}
