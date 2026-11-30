package com.aiyu.worth.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aiyu.worth.ui.components.BottomBarInsets
import com.aiyu.worth.ui.components.FloatingNavBar
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.LocalSharedTransitionScope
import com.aiyu.worth.ui.components.ProvideNavAnimatedScope
import com.aiyu.worth.ui.navigation.ExpensesRoute
import com.aiyu.worth.ui.navigation.IncomeRoute
import com.aiyu.worth.ui.navigation.InsightsRoute
import com.aiyu.worth.ui.navigation.LoansRoute
import com.aiyu.worth.ui.navigation.Section
import com.aiyu.worth.ui.navigation.SettingsRoute
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.shell.SectionPlaceholderScreen
import com.aiyu.worth.ui.theme.WorthTheme

/** App shell: theme, floating pill bottom navigation (D19), one SharedTransitionLayout around the NavHost (D16). */
@Composable
fun WorthApp(onReady: () -> Unit) {
    WorthTheme {
        LaunchedEffect(Unit) { onReady() }
        val navController = rememberNavController()
        val entry by navController.currentBackStackEntryAsState()
        val current = entry?.destination
        val onTab = current.tab() != null

        // The pill floats over content (no reserved strip). Scrolling down tucks it away, scrolling up brings it back (Rewire).
        var scrolledAway by remember { mutableStateOf(false) }
        LaunchedEffect(current) { scrolledAway = false }
        val hideOnScroll = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (consumed.y < -1f) scrolledAway = true else if (consumed.y > 1f) scrolledAway = false
                    return Offset.Zero
                }
            }
        }
        val density = LocalDensity.current
        var pill by remember { mutableStateOf(0.dp) }
        val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

        Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
            CompositionLocalProvider(LocalBottomBarInsets provides BottomBarInsets(if (onTab) pill else 0.dp)) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = ExpensesRoute,
                        enterTransition = {
                            if (isTabSwitch()) fadeThroughIn(effects) else sharedAxisEnter(spatial, effects, forward = true)
                        },
                        exitTransition = {
                            if (isTabSwitch()) fadeOut(effects) else sharedAxisExit(spatial, effects, forward = true)
                        },
                        popEnterTransition = {
                            if (isTabSwitch()) fadeThroughIn(effects) else sharedAxisEnter(spatial, effects, forward = false)
                        },
                        // Predictive back: the outgoing screen shrinks while the gesture is dragged (Findex).
                        popExitTransition = { scaleOut(targetScale = 0.9f, animationSpec = effects) + fadeOut(effects) },
                    ) {
                        val openSettings = { navController.navigate(SettingsRoute) }
                        section<IncomeRoute>(Section.Income, onBack = null, onOpenSettings = openSettings)
                        section<LoansRoute>(Section.Loans, onBack = null, onOpenSettings = openSettings)
                        section<ExpensesRoute>(Section.Expenses, onBack = null, onOpenSettings = openSettings)
                        section<InsightsRoute>(Section.Insights, onBack = null, onOpenSettings = openSettings)
                        section<SettingsRoute>(Section.Settings, onBack = { navController.popBackStack() })
                    }
                }
            }
            }
            AnimatedVisibility(
                visible = onTab && !scrolledAway,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spatial) { it } + fadeIn(effects),
                exit = slideOutVertically(spatial) { it } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
            ) {
                FloatingNavBar(
                    tab = current.tab(),
                    onSelect = { navController.openTab(it) },
                    modifier = Modifier.onSizeChanged { pill = with(density) { it.height.toDp() } },
                )
            }
        }
    }
}

/** Standard bottom-nav behavior: one back stack per tab, reselect restores it, Back from a tab returns to Expenses (start). */
private fun NavHostController.openTab(tab: Tab) = navigate(tab.route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

private fun NavDestination?.tab(): Tab? = this?.let { d -> Tab.entries.firstOrNull { d.hasRoute(it.route::class) } }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch() =
    initialState.destination.tab() != null && targetState.destination.tab() != null

private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.section(
    section: Section, noinline onBack: (() -> Unit)?, noinline onOpenSettings: (() -> Unit)? = null,
) = composable<T> { ProvideNavAnimatedScope(this) { SectionPlaceholderScreen(section, onBack, onOpenSettings) } }

/** M3 fade-through for peer destinations (tab switches): fade + slight scale up, no direction. */
private fun fadeThroughIn(effects: FiniteAnimationSpec<Float>): EnterTransition =
    fadeIn(effects) + scaleIn(effects, initialScale = 0.92f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisEnter(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): EnterTransition = slideInHorizontally(spatial) { w -> if (forward) w / 10 else -w / 10 } + fadeIn(effects)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisExit(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): ExitTransition = slideOutHorizontally(spatial) { w -> if (forward) -w / 10 else w / 10 } + fadeOut(effects)
