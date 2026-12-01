package com.aiyu.worth.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.aiyu.worth.ui.navigation.Tab
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Today's date, refreshed when the app resumes on a new day (WorthApp). Screens read this instead of remembering
 * LocalDate.now(), so the daily limit, streak and forecast never show yesterday after the app sat in recents overnight.
 */
val LocalToday = staticCompositionLocalOf<java.time.LocalDate> { java.time.LocalDate.now() }

/** Emits a tab when it is tapped while already selected (standard bottom-nav behavior: scroll to top). */
val LocalTabReselect = staticCompositionLocalOf<SharedFlow<Tab>> { MutableSharedFlow() }

/**
 * Scroll-to-top for a tab screen: on re-tap of [tab], and when [key] (the month) changes. Position is otherwise kept
 * across tab switches and detail screens (saveState / restoreState). Programmatic scrolls skip nested scroll, so the
 * top bar's scrolled tint is reset by hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabScrollEffects(tab: Tab, bar: TopAppBarScrollBehavior, key: Int = 0, scrollToTop: suspend (animate: Boolean) -> Unit) {
    val toTop by rememberUpdatedState(scrollToTop)
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect, tab) {
        reselect.collect { if (it == tab) { toTop(true); bar.state.contentOffset = 0f } }
    }
    // Saved, so coming back from a detail screen (same key) keeps the position instead of jumping to the top.
    var shown by rememberSaveable { mutableIntStateOf(key) }
    LaunchedEffect(key) {
        if (key != shown) { shown = key; toTop(false); bar.state.contentOffset = 0f }
    }
}
