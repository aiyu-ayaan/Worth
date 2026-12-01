package com.aiyu.worth.ui

import com.aiyu.worth.ui.lock.gateFor
import com.aiyu.worth.ui.lock.LockScreen
import com.aiyu.worth.ui.lock.Gate
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.compose.LocalActivity
import com.aiyu.worth.ui.welcome.WelcomeScreen
import com.aiyu.worth.core.settings.Settings
import com.aiyu.worth.core.data.Ledger
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Surface
import androidx.compose.animation.core.Animatable
import com.aiyu.worth.ui.about.AboutScreen
import com.aiyu.worth.ui.about.AcknowledgementsScreen
import com.aiyu.worth.ui.navigation.AboutRoute
import com.aiyu.worth.ui.navigation.AcknowledgementsRoute
import com.aiyu.worth.ui.navigation.UpdateRoute
import com.aiyu.worth.ui.reminder.DailyReminder
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aiyu.worth.core.money.MonthKey
import com.aiyu.worth.core.settings.ThemeMode
import com.aiyu.worth.ui.components.BottomBarInsets
import com.aiyu.worth.ui.components.FloatingNavBar
import com.aiyu.worth.ui.components.FloatingNavBarSpec
import com.aiyu.worth.ui.components.LocalBottomBarInsets
import com.aiyu.worth.ui.components.LocalSnackbar
import com.aiyu.worth.ui.components.LocalTabReselect
import com.aiyu.worth.ui.components.LocalToday
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aiyu.worth.ui.update.UpdateHost
import com.aiyu.worth.ui.update.UpdateScreen
import com.aiyu.worth.ui.update.UpdateViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import com.aiyu.worth.ui.components.LocalSharedTransitionScope
import com.aiyu.worth.ui.components.ProvideNavAnimatedScope
import com.aiyu.worth.ui.expenses.ExpensesScreen
import com.aiyu.worth.ui.income.IncomeDetailScreen
import com.aiyu.worth.ui.income.IncomeScreen
import com.aiyu.worth.ui.insights.InsightsScreen
import com.aiyu.worth.ui.loans.AddLoanScreen
import com.aiyu.worth.ui.loans.LoanDetailScreen
import com.aiyu.worth.ui.loans.LoansScreen
import com.aiyu.worth.ui.navigation.AddLoanRoute
import com.aiyu.worth.ui.navigation.ExpensesRoute
import com.aiyu.worth.ui.navigation.IncomeDetailRoute
import com.aiyu.worth.ui.navigation.IncomeRoute
import com.aiyu.worth.ui.navigation.InsightsRoute
import com.aiyu.worth.ui.navigation.LoanDetailRoute
import com.aiyu.worth.ui.navigation.LoansRoute
import com.aiyu.worth.ui.navigation.SettingsRoute
import com.aiyu.worth.ui.navigation.Tab
import com.aiyu.worth.ui.navigation.VaultRoute
import com.aiyu.worth.ui.navigation.VaultItemRoute
import com.aiyu.worth.ui.vault.VaultItemScreen
import com.aiyu.worth.ui.vault.VaultScreen
import com.aiyu.worth.ui.settings.SettingsScreen
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.WorthTheme
import com.aiyu.worth.ui.theme.rememberReducedMotion
import com.aiyu.worth.ui.util.LocalMoney
import com.aiyu.worth.ui.util.MoneyFormat
import java.time.LocalDate

/** App shell: theme from settings, floating pill bottom navigation (D19), one SharedTransitionLayout around the NavHost (D16). */
@Composable
fun WorthApp() {
    val vm: AppViewModel = hiltViewModel()
    val updates: UpdateViewModel = hiltViewModel()
    val ledger by vm.ledger.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val l = ledger
    val s = settings
    // Lock as soon as the app leaves the screen (a rotation is not leaving).
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true) vm.lock() }
    // Wait for the first Room and DataStore values before rendering tabs, so there is no empty-state flash.
    if (l == null || s == null) return
    LaunchedEffect(Unit) { updates.checkQuietly() }
    // Re-arm the reminder on every start and whenever its settings change (alarms do not survive force-stop or updates).
    val appContext = LocalContext.current.applicationContext
    LaunchedEffect(s.reminderOn, s.reminderMinute) { DailyReminder.schedule(appContext, s.reminderOn, s.reminderMinute) }

    val dark = when (s.themeMode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    val money = remember(s.currencyCode) { MoneyFormat(s.currencyCode) }

    WorthTheme(darkTheme = dark, dynamicColor = s.dynamicColor) {
        CompositionLocalProvider(LocalMoney provides money) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                // Keeps the back stack and form state while the shell is out of the composition behind the lock.
                val shellState = rememberSaveableStateHolder()
                // Welcome sits outside the NavHost, so the tabs keep Expenses as their start destination (D29).
                // The shell is removed, not covered, while locked: a cover would sit under its sheets and dialogs (D28).
                when (gateFor(s.onboarded, vm.unlocked)) {
                    Gate.WELCOME -> WelcomeScreen(s.loansInVault, onLoansInVault = { vm.settings { setLoansInVault(it) } }, onUnlocked = { vm.unlock(); vm.settings { setOnboarded() } })
                    Gate.LOCKED -> LockScreen(onUnlocked = vm::unlock)
                    Gate.OPEN -> Reveal { shellState.SaveableStateProvider("shell") { WorthShell(vm, l, s) } }
                }
            }
        }
    }
}

/** Fades and settles content in when it takes over the screen from the welcome or lock screen. */
@Composable
private fun Reveal(content: @Composable () -> Unit) {
    val reduced = rememberReducedMotion()
    val shown = remember { Animatable(if (reduced) 1f else 0f) }
    val spec = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    LaunchedEffect(Unit) { shown.animateTo(1f, spec) }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value; scaleX = 0.94f + 0.06f * shown.value; scaleY = scaleX }) { content() }
}

/** Tabs, detail screens and overlays: everything past the welcome and lock screens. */
@Composable
private fun WorthShell(vm: AppViewModel, l: Ledger, s: Settings) {
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val current = entry?.destination
    // The back stack is empty on the very first frame; treat it as the start tab so the pill and FAB do not
    // start hidden and slide in on launch.
    val tab = if (entry == null) Tab.Expenses else current.tab()
    val onTab = tab != null
    // Expenses and Insights look at the same month.
    var monthValue by rememberSaveable { mutableIntStateOf(MonthKey.of(LocalDate.now()).value) }
    val month = MonthKey(monthValue)

    // The pill floats over content (no reserved strip). Scrolling down compacts it to an icon-only bar shifted
    // closer to the bottom edge, scrolling up expands it back with the active label; lists keep expanded padding.
    var scrolledAway by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    LaunchedEffect(current, monthValue) { scrolledAway = false }
    val scrollThresholdPx = with(density) { Dimens.sm.toPx() }
    val hideOnScroll = remember(scrollThresholdPx) {
        object : NestedScrollConnection {
            var accum = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val dy = consumed.y
                if (dy == 0f) return Offset.Zero
                if (dy < 0f) {
                    if (scrolledAway) { accum = 0f; return Offset.Zero }
                    if (accum > 0f) accum = 0f
                    accum += dy
                    if (accum < -scrollThresholdPx) { scrolledAway = true; accum = 0f }
                } else {
                    if (!scrolledAway) { accum = 0f; return Offset.Zero }
                    if (accum < 0f) accum = 0f
                    accum += dy
                    if (accum > scrollThresholdPx) { scrolledAway = false; accum = 0f }
                }
                return Offset.Zero
            }
        }
    }
    val snackbar = remember { SnackbarHostState() }
    val reselect = remember { MutableSharedFlow<Tab>(extraBufferCapacity = 1) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        LocalDate.now().let { if (it != today) today = it }
        onPauseOrDispose { }
    }
    // Seeded with the pill's real expanded/compact heights (nav-bar inset + bottom margin + container padding + row)
    // so the FAB and list padding are right on the first frame; onSizeChanged refines expanded height for huge fonts.
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var expandedPill by remember(navBar, density.fontScale) { mutableStateOf(navBar + FloatingNavBarSpec.ExpandedTotalHeight) }
    val compactPill = navBar + FloatingNavBarSpec.CompactTotalHeight
    // Starts visible: the pill is part of the first frame, not an entrance.
    val pillVisible = remember { MutableTransitionState(true) }
    val reduced = rememberReducedMotion()
    val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()

    // FABs and snackbar ride with the pill: same spatial spring as its compacting & slide, so the gap stays steady.
    val fabTarget = when {
        !onTab -> 0.dp
        scrolledAway -> compactPill
        else -> expandedPill
    }
    val fabLift by animateDpAsState(
        fabTarget,
        if (reduced) snap() else MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "fabLift",
    )
    Box(Modifier.fillMaxSize().nestedScroll(hideOnScroll)) {
        CompositionLocalProvider(LocalBottomBarInsets provides BottomBarInsets(if (onTab) expandedPill else 0.dp, fabLift), LocalSnackbar provides snackbar, LocalTabReselect provides reselect, LocalToday provides today) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = navController,
                        startDestination = ExpensesRoute,
                        enterTransition = { if (isTabSwitch()) fadeThroughIn(effects) else sharedAxisEnter(spatial, effects, forward = true) },
                        exitTransition = { if (isTabSwitch()) fadeOut(effects) else sharedAxisExit(spatial, effects, forward = true) },
                        popEnterTransition = { if (isTabSwitch()) fadeThroughIn(effects) else sharedAxisEnter(spatial, effects, forward = false) },
                        // Predictive back: the outgoing screen shrinks while the gesture is dragged (Findex).
                        popExitTransition = { scaleOut(targetScale = 0.9f, animationSpec = effects) + fadeOut(effects) },
                    ) {
                        val openLoan = { id: Long -> navController.navigate(LoanDetailRoute(id)) }
                        val openIncome = { id: Long -> navController.navigate(IncomeDetailRoute(id)) }
                        composable<ExpensesRoute> {
                            ProvideNavAnimatedScope(this) {
                                ExpensesScreen(vm, l, s.lastPaidFromIncomeId, month, { monthValue = it.value }, openLoan, { navController.navigate(AddLoanRoute()) })
                            }
                        }
                        composable<IncomeRoute> {
                            ProvideNavAnimatedScope(this) { IncomeScreen(vm, l, openIncome, onLinkUnlinked = openIncome, onOpenTab = { navController.openTab(it) }) }
                        }
                        composable<LoansRoute> {
                            ProvideNavAnimatedScope(this) {
                                LoansScreen(vm, l, openLoan, onAdd = { navController.navigate(AddLoanRoute()) }, onLinkUnlinked = {
                                    l.sources.firstOrNull()?.let { openIncome(it.id) } ?: navController.openTab(Tab.Income)
                                })
                            }
                        }
                        composable<VaultRoute> {
                            ProvideNavAnimatedScope(this) { VaultScreen(vm, l, s.loansInVault, onOpen = { navController.navigate(VaultItemRoute(it)) }, onOpenLoans = { navController.openTab(Tab.Loans) }) }
                        }
                        composable<InsightsRoute> {
                            ProvideNavAnimatedScope(this) { InsightsScreen(l, month, { monthValue = it.value }) { navController.navigate(SettingsRoute) } }
                        }
                        composable<SettingsRoute> {
                            ProvideNavAnimatedScope(this) {
                                SettingsScreen(
                                    vm = vm,
                                    settings = s,
                                    onOpenUpdates = { navController.navigate(UpdateRoute) },
                                    onOpenAbout = { navController.navigate(AboutRoute) },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }
                        composable<UpdateRoute> {
                            ProvideNavAnimatedScope(this) { UpdateScreen(onBack = { navController.popBackStack() }) }
                        }
                        composable<AboutRoute> {
                            ProvideNavAnimatedScope(this) {
                                AboutScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenAcknowledgements = { navController.navigate(AcknowledgementsRoute) },
                                )
                            }
                        }
                        composable<AcknowledgementsRoute> {
                            ProvideNavAnimatedScope(this) { AcknowledgementsScreen(onBack = { navController.popBackStack() }) }
                        }
                        composable<IncomeDetailRoute> { e ->
                            val id = e.toRoute<IncomeDetailRoute>().id
                            ProvideNavAnimatedScope(this) {
                                IncomeDetailScreen(vm, l, id, { navController.popBackStack() }, openLoan, onAddLoan = { navController.navigate(AddLoanRoute(incomeId = it)) })
                            }
                        }
                        composable<LoanDetailRoute> { e ->
                            val id = e.toRoute<LoanDetailRoute>().id
                            ProvideNavAnimatedScope(this) {
                                LoanDetailScreen(vm, l, id, s.loansInVault, { navController.popBackStack() }, onEdit = { navController.navigate(AddLoanRoute(loanId = id)) }, onOpenIncome = openIncome)
                            }
                        }
                        composable<VaultItemRoute> { e ->
                            val id = e.toRoute<VaultItemRoute>().id
                            ProvideNavAnimatedScope(this) { VaultItemScreen(vm, l, id, openLoan) { navController.popBackStack() } }
                        }
                        composable<AddLoanRoute> { e ->
                            val r = e.toRoute<AddLoanRoute>()
                            ProvideNavAnimatedScope(this) { AddLoanScreen(vm, l, r.loanId, r.incomeId) { navController.popBackStack() } }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visibleState = pillVisible.apply { targetState = onTab },
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spatial) { it } + fadeIn(effects),
            exit = slideOutVertically(spatial) { it } + fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            FloatingNavBar(
                tab = tab,
                collapsed = scrolledAway,
                // Tapping any tab restores the full pill; active tab scrolls to top, another tab switches directly.
                onSelect = {
                    scrolledAway = false
                    if (it == tab) reselect.tryEmit(it) else navController.openTab(it)
                },
                modifier = Modifier.onSizeChanged {
                    if (!scrolledAway) {
                        val measured = with(density) { it.height.toDp() }
                        if (measured > expandedPill) expandedPill = measured
                    }
                },
            )
        }
        // Above the pill and the FAB, and last in z-order so it gets touches first.
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = fabLift + 80.dp))
    }
    UpdateHost()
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

/** M3 fade-through for peer destinations (tab switches): fade + slight scale up, no direction. */
private fun fadeThroughIn(effects: FiniteAnimationSpec<Float>): EnterTransition =
    fadeIn(effects) + scaleIn(effects, initialScale = 0.92f)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisEnter(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): EnterTransition = slideInHorizontally(spatial) { w -> if (forward) w / 10 else -w / 10 } + fadeIn(effects)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.sharedAxisExit(
    spatial: FiniteAnimationSpec<IntOffset>, effects: FiniteAnimationSpec<Float>, forward: Boolean
): ExitTransition = slideOutHorizontally(spatial) { w -> if (forward) -w / 10 else w / 10 } + fadeOut(effects)
