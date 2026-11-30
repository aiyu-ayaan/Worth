package com.aiyu.worth.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Container/on-container/accent for a fixed hue. Light tones 90/30/40, dark 30/90/80 (material-color-utilities). */
data class Tone(val container: Color, val onContainer: Color, val accent: Color)

/**
 * Fixed hues stored as `toneKey` on categories, loans and income sources. The name is persisted: never rename an entry.
 * Color never carries meaning alone; every use also shows an icon and a label.
 */
enum class ToneKey(private val light: Tone, private val dark: Tone) {
    GREEN(Tone(Color(0xFFA3F69C), Color(0xFF005312), Color(0xFF1B6D24)), Tone(Color(0xFF005312), Color(0xFFA3F69C), Color(0xFF88D982))),
    ROSE(Tone(Color(0xFFFFDADA), Color(0xFF920028), Color(0xFFBE0037)), Tone(Color(0xFF920028), Color(0xFFFFDADA), Color(0xFFFFB3B6))),
    TEAL(Tone(Color(0xFF89F5E7), Color(0xFF005049), Color(0xFF006A61)), Tone(Color(0xFF005049), Color(0xFF89F5E7), Color(0xFF6BD8CB))),
    ORANGE(Tone(Color(0xFFFFDBCE), Color(0xFF7F2B00), Color(0xFFA73A00)), Tone(Color(0xFF7F2B00), Color(0xFFFFDBCE), Color(0xFFFFB599))),
    PURPLE(Tone(Color(0xFFF0DBFF), Color(0xFF6800B4), Color(0xFF832AD3)), Tone(Color(0xFF6800B4), Color(0xFFF0DBFF), Color(0xFFDDB8FF))),
    BLUE(Tone(Color(0xFFDBE1FF), Color(0xFF003EA8), Color(0xFF0053DB)), Tone(Color(0xFF003EA8), Color(0xFFDBE1FF), Color(0xFFB4C5FF))),
    AMBER(Tone(Color(0xFFFFDCC3), Color(0xFF6E3900), Color(0xFF904D00)), Tone(Color(0xFF6E3900), Color(0xFFFFDCC3), Color(0xFFFFB77D))),
    LIME(Tone(Color(0xFFB1F661), Color(0xFF2E4F00), Color(0xFF3F6A00)), Tone(Color(0xFF2E4F00), Color(0xFFB1F661), Color(0xFF96D947))),
    PINK(Tone(Color(0xFFFFD9E2), Color(0xFF8E0048), Color(0xFFBA0060)), Tone(Color(0xFF8E0048), Color(0xFFFFD9E2), Color(0xFFFFB1C7))),
    CYAN(Tone(Color(0xFFB7EAFF), Color(0xFF004E61), Color(0xFF006780)), Tone(Color(0xFF004E61), Color(0xFFB7EAFF), Color(0xFF6CD3F7))),
    BROWN(Tone(Color(0xFFFFDBCB), Color(0xFF7A3000), Color(0xFF9A4614)), Tone(Color(0xFF7A3000), Color(0xFFFFDBCB), Color(0xFFFFB693))),
    SLATE(Tone(Color(0xFFD5E3FC), Color(0xFF3A485B), Color(0xFF515F74)), Tone(Color(0xFF3A485B), Color(0xFFD5E3FC), Color(0xFFB9C7DF))),
    INDIGO(Tone(Color(0xFFE2DFFF), Color(0xFF3323CC), Color(0xFF4D44E3)), Tone(Color(0xFF3323CC), Color(0xFFE2DFFF), Color(0xFFC3C0FF)));

    /** Follows the app theme (not the system), so it stays correct when the user forces light/dark. */
    val tone: Tone
        @Composable @ReadOnlyComposable
        get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) dark else light
}

/** Fixed meaning for money flows across dynamic themes (04-DESIGN-SYSTEM.md §2). Always paired with a sign and an icon. */
object MoneyTones {
    val income: Tone @Composable @ReadOnlyComposable get() = ToneKey.GREEN.tone
    val spend: Tone @Composable @ReadOnlyComposable get() = ToneKey.ROSE.tone
    val emi: Tone @Composable @ReadOnlyComposable get() = ToneKey.INDIGO.tone
}
