package com.aiyu.worth.ui.welcome

import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItem
import com.aiyu.worth.ui.lock.rememberUnlocker
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.activity.compose.BackHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.min
import androidx.graphics.shapes.Morph
import com.aiyu.worth.ui.R
import com.aiyu.worth.ui.components.LocalSharedTransitionScope
import com.aiyu.worth.ui.components.MorphShape
import com.aiyu.worth.ui.components.ProvideNavAnimatedScope
import com.aiyu.worth.ui.components.SharedKeys
import com.aiyu.worth.ui.components.WorthMark
import com.aiyu.worth.ui.components.sharedElementOrSelf
import com.aiyu.worth.ui.theme.Dimens
import com.aiyu.worth.ui.theme.WorthMotion
import com.aiyu.worth.ui.theme.rememberReducedMotion
import kotlin.math.abs
import kotlinx.coroutines.launch

private data class Story(val title: Int, val body: Int)

private val STORIES = listOf(
    Story(R.string.onboarding_vanish_title, R.string.onboarding_vanish_body),
    Story(R.string.onboarding_emi_title, R.string.onboarding_emi_body),
    Story(R.string.onboarding_limit_title, R.string.onboarding_limit_body),
    Story(R.string.onboarding_private_title, R.string.onboarding_private_body),
)

/**
 * First run (D29): the animated landing, then one page per reason to use Worth. The brand mark is one shared element
 * from the landing into the pager header. The last page ends with the owner authenticating (D28).
 */
@Composable
fun WelcomeScreen(loansInVault: Boolean, onLoansInVault: (Boolean) -> Unit, onUnlocked: () -> Unit) {
    var started by rememberSaveable { mutableStateOf(false) }
    val effects = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            AnimatedContent(
                targetState = started,
                transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
                label = "welcome",
            ) { inPager ->
                ProvideNavAnimatedScope(this) {
                    if (inPager) Walkthrough(loansInVault, onLoansInVault, onBackToLanding = { started = false }, onUnlocked = onUnlocked)
                    else Landing(onStart = { started = true })
                }
            }
        }
    }
}

@Composable
private fun Landing(onStart: () -> Unit) {
    val reduced = rememberReducedMotion()
    val enter = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(WorthMotion.LANDING_MILLIS, easing = LinearEasing)) }
    val loop by loopProgress(reduced)
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie12Sided) }
    val c = MaterialTheme.colorScheme

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(Dimens.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val hero = min(220.dp, maxHeight * 0.5f)
            Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(hero), contentAlignment = Alignment.Center) {
                    val grow = enter.value.segment(0f, 0.5f, EaseOutBack)
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = 0.6f + 0.4f * grow
                                scaleY = scaleX
                                rotationZ = loop * 30f // one scallop per loop, so the repeat is seamless
                            }
                            .clip(MorphShape(morph, enter.value.segment(0.15f, 0.7f)))
                            .background(c.primaryContainer),
                    )
                    WorthMark(
                        Modifier.sharedElementOrSelf(SharedKeys.MARK),
                        size = hero * 0.64f,
                        drop = enter.value.segment(0.35f, 0.8f, EaseOutBack),
                    )
                }
                Spacer(Modifier.height(Dimens.xxl))
                Column(Modifier.riseIn(enter.value.segment(0.6f, 0.95f)), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        stringResource(R.string.app_name),
                        Modifier.semantics { heading() },
                        style = MaterialTheme.typography.displayMedium,
                        color = c.onBackground,
                    )
                    Spacer(Modifier.height(Dimens.sm))
                    Text(
                        stringResource(R.string.landing_tagline),
                        style = MaterialTheme.typography.titleMedium,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Button(
            onClick = onStart,
            modifier = Modifier.riseIn(enter.value.segment(0.75f, 1f)).widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 56.dp),
        ) { Text(stringResource(R.string.landing_start), style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun Walkthrough(loansInVault: Boolean, onLoansInVault: (Boolean) -> Unit, onBackToLanding: () -> Unit, onUnlocked: () -> Unit) {
    val unlocker = rememberUnlocker(onUnlocked)
    val reduced = rememberReducedMotion()
    val pager = rememberPagerState { STORIES.size }
    val scope = rememberCoroutineScope()
    val last = STORIES.lastIndex
    fun go(page: Int) {
        scope.launch { if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    }
    BackHandler { if (pager.currentPage == 0) onBackToLanding() else go(pager.currentPage - 1) }
    val onLast by remember { derivedStateOf { pager.currentPage == last } }

    Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Dimens.gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WorthMark(Modifier.sharedElementOrSelf(SharedKeys.MARK), size = 40.dp)
            Spacer(Modifier.weight(1f))
            if (!onLast) TextButton(onClick = { go(last) }) { Text(stringResource(R.string.onboarding_skip)) }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            StoryPage(page, pager, reduced, choice = if (page == last) ({ VaultChoice(loansInVault, onLoansInVault) }) else null)
        }
        PageDots(pager)
        if (onLast) {
            val note = unlocker.error ?: if (unlocker.deviceSecure) null else stringResource(R.string.lock_setup_body)
            if (note != null) Text(
                note,
                Modifier.padding(start = Dimens.xl, end = Dimens.xl, top = Dimens.md).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = { if (onLast) unlocker.run() else go(pager.currentPage + 1) },
            modifier = Modifier.padding(Dimens.xl).widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 56.dp),
        ) {
            val label = when {
                !onLast -> R.string.onboarding_next
                unlocker.deviceSecure -> R.string.onboarding_finish
                else -> R.string.lock_open_settings
            }
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StoryPage(page: Int, pager: PagerState, reduced: Boolean, choice: (@Composable () -> Unit)?) {
    // The scene plays from the start each time its page becomes the current one.
    val current = pager.currentPage == page
    val play = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(current) {
        if (current && !reduced) {
            play.snapTo(0f)
            play.animateTo(1f, tween(WorthMotion.STORY_MILLIS, easing = LinearEasing))
        }
    }
    val loop by loopProgress(reduced || !current)
    val story = STORIES[page]
    fun offset() = pager.currentPage - page + pager.currentPageOffsetFraction

    val scene: @Composable (Dp) -> Unit = { side ->
        Box(
            Modifier
                .size(side)
                .graphicsLayer { translationX = offset() * size.width * 0.35f }
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            // Drawn at one design size and scaled to fit, so its parts never run into each other on small screens.
            Box(
                Modifier.requiredSize(SCENE_SIZE).graphicsLayer { scaleX = side / SCENE_SIZE; scaleY = scaleX },
                contentAlignment = Alignment.Center,
            ) {
                Backdrop(page, ::offset)
                StoryArt(page, play.value, loop, SCENE_SIZE)
            }
        }
    }
    val words: @Composable () -> Unit = {
        Text(
            stringResource(story.title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Dimens.md))
        Text(
            stringResource(story.body),
            Modifier.widthIn(max = 480.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (choice != null) {
            Spacer(Modifier.height(Dimens.lg))
            choice()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (maxWidth > maxHeight) {
            // Landscape: scene beside the words.
            val side = min(min(maxHeight, maxWidth * 0.45f), SCENE_SIZE)
            Row(Modifier.padding(horizontal = Dimens.xl), horizontalArrangement = Arrangement.spacedBy(Dimens.xl), verticalAlignment = Alignment.CenterVertically) {
                scene(side)
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) { words() }
            }
        } else {
            // The page with a choice gives it room: a smaller scene, and none on short screens so it is never hidden.
            val side = min(min(maxWidth - Dimens.xxl, maxHeight * if (choice == null) 0.6f else 0.4f), SCENE_SIZE)
            val showScene = choice == null || maxHeight >= MIN_SCENE_WITH_CHOICE
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Dimens.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showScene) {
                    scene(side)
                    Spacer(Modifier.height(Dimens.xl))
                }
                words()
            }
        }
    }
}

private val SCENE_SIZE = 320.dp
private val MIN_SCENE_WITH_CHOICE = 520.dp

/** The one choice asked up front (D31): someone with loans and no savings would open to a negative Vault. */
@Composable
private fun VaultChoice(on: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(R.string.onboarding_loans_title)) },
        supportingContent = { Text(stringResource(R.string.onboarding_loans_body)) },
        trailingContent = { Switch(on, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.widthIn(max = 480.dp).clip(MaterialTheme.shapes.large).toggleable(on, role = Role.Switch, onValueChange = onChange),
    )
}

/** The shape behind a scene: it morphs toward its neighbour's shape and turns as the page is dragged away. */
@Composable
private fun Backdrop(page: Int, offset: () -> Float) {
    val shapes = remember {
        listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.Cookie12Sided)
    }
    val away by remember { derivedStateOf { offset() } }
    val neighbour = (page + if (away < 0f) -1 else 1).let { if (it in shapes.indices) it else (page + 1) % shapes.size }
    val morph = remember(page, neighbour) { Morph(shapes[page], shapes[neighbour]) }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = away * -90f }
            .clip(MorphShape(morph, abs(away).coerceIn(0f, 1f)))
            .background(MaterialTheme.colorScheme.surfaceContainer),
    )
}

/** Dots; the current page's dot stretches into a pill, following the finger. */
@Composable
private fun PageDots(pager: PagerState) {
    val c = MaterialTheme.colorScheme
    val description = stringResource(R.string.cd_onboarding_page, pager.currentPage + 1, pager.pageCount)
    Row(
        Modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        repeat(pager.pageCount) { i ->
            val near = (1f - abs(pager.currentPage - i + pager.currentPageOffsetFraction)).coerceIn(0f, 1f)
            Box(
                Modifier
                    .height(Dimens.sm)
                    .width(lerp(Dimens.sm, Dimens.xl, near))
                    .clip(CircleShape)
                    .background(lerpColor(c.outlineVariant, c.primary, near)),
            )
        }
    }
}

/** 0..1 sawtooth for ambient motion; stays at 0 when [still] (reduced motion or off screen). */
@Composable
private fun loopProgress(still: Boolean): State<Float> {
    if (still) return remember { mutableStateOf(0f) }
    return rememberInfiniteTransition(label = "loop").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WorthMotion.LOOP_MILLIS, easing = LinearEasing), RepeatMode.Restart),
        label = "loop",
    )
}

/** The part of an overall 0..1 timeline between [from] and [to], re-scaled to 0..1 and eased. */
internal fun Float.segment(from: Float, to: Float, easing: Easing = FastOutSlowInEasing): Float =
    easing.transform(((this - from) / (to - from)).coerceIn(0f, 1f))

/** Fade in while rising a little. */
internal fun Modifier.riseIn(progress: Float): Modifier = graphicsLayer {
    alpha = progress.coerceIn(0f, 1f)
    translationY = (1f - progress) * 24.dp.toPx()
}
