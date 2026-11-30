package com.aiyu.worth.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aiyu.worth.ui.components.LocalSharedTransitionScope
import com.aiyu.worth.ui.components.ProvideNavAnimatedScope
import com.aiyu.worth.ui.components.PushDrawer
import com.aiyu.worth.ui.components.rememberPushDrawerState
import com.aiyu.worth.ui.home.HomeScreen
import com.aiyu.worth.ui.navigation.ExpensesRoute
import com.aiyu.worth.ui.navigation.HomeRoute
import com.aiyu.worth.ui.navigation.IncomeRoute
import com.aiyu.worth.ui.navigation.InsightsRoute
import com.aiyu.worth.ui.navigation.LoansRoute
import com.aiyu.worth.ui.navigation.Section
import com.aiyu.worth.ui.navigation.SettingsRoute
import com.aiyu.worth.ui.shell.SectionPlaceholderScreen
import com.aiyu.worth.ui.shell.WorthDrawerSheet
import com.aiyu.worth.ui.theme.WorthTheme
import kotlinx.coroutines.launch

/** App shell: theme, PushDrawer (D9), one SharedTransitionLayout around the NavHost (D16). */
@Composable
fun WorthApp(onReady: () -> Unit) {
    WorthTheme {
        LaunchedEffect(Unit) { onReady() }
        val navController = rememberNavController()
        val drawerState = rememberPushDrawerState()
        val scope = rememberCoroutineScope()
        val entry by navController.currentBackStackEntryAsState()
        val onHome = entry?.destination?.hasRoute(HomeRoute::class) == true

        val navigate: (Any) -> Unit = { route ->
            scope.launch { drawerState.close() }
            navController.navigate(route) {
                popUpTo(HomeRoute)
                launchSingleTop = true
            }
        }

        PushDrawer(
            state = drawerState,
            gesturesEnabled = onHome || drawerState.isOpen,
            drawerContent = {
                WorthDrawerSheet(
                    isCurrent = { route -> entry?.destination?.hasRoute(route::class) == true },
                    onNavigate = navigate,
                )
            },
        ) {
            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        enterTransition = { sharedAxisEnter(spatial, effects, forward = true) },
                        exitTransition = { sharedAxisExit(spatial, effects, forward = true) },
                        popEnterTransition = { sharedAxisEnter(spatial, effects, forward = false) },
                        // Predictive back: the outgoing screen shrinks while the gesture is dragged (Findex).
                        popExitTransition = { scaleOut(targetScale = 0.9f, animationSpec = effects) + fadeOut(effects) },
                    ) {
                        composable<HomeRoute> {
                            ProvideNavAnimatedScope(this) {
                                HomeScreen(
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    drawerProgress = { drawerState.fraction },
                                    onOpen = { navController.navigate(it.route) },
                                )
                            }
                        }
                        section<IncomeRoute>(Section.Income) { navController.popBackStack() }
                        section<LoansRoute>(Section.Loans) { navController.popBackStack() }
                        section<ExpensesRoute>(Section.Expenses) { navController.popBackStack() }
                        section<InsightsRoute>(Section.Insights) { navController.popBackStack() }
                        section<SettingsRoute>(Section.Settings) { navController.popBackStack() }
                    }
                }
            }
        }
    }
}

private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.section(section: Section, noinline onBack: () -> Unit) =
    composable<T> { ProvideNavAnimatedScope(this) { SectionPlaceholderScreen(section, onBack) } }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisEnter(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): EnterTransition = slideInHorizontally(spatial) { w -> if (forward) w / 10 else -w / 10 } + fadeIn(effects)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisExit(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): ExitTransition = slideOutHorizontally(spatial) { w -> if (forward) -w / 10 else w / 10 } + fadeOut(effects)
