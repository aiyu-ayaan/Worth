package com.aiyu.worth.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.aiyu.worth.ui.theme.rememberReducedMotion

/** Keys for elements that travel between screens (02-ARCHITECTURE.md §4). */
object SharedKeys {
    /** The brand mark: landing hero -> onboarding -> home top bar. One continuous object. */
    const val MARK = "worth-mark"
    const val MONTH_HERO = "month-hero"
    const val ADD_LOAN = "add-loan"
    fun section(name: String) = "section-$name"
    fun income(id: Long) = "income-$id"
    fun loan(id: Long) = "loan-$id"
    fun category(id: Long) = "category-$id"
    fun amount(id: String) = "amount-$id"
}

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Gives a nav destination's content access to its AnimatedVisibilityScope for shared transitions. */
@Composable
fun ProvideNavAnimatedScope(scope: AnimatedVisibilityScope, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalNavAnimatedScope provides scope, content = content)

/** Shared bounds (container transform) inside the nav shared scope; no-op in previews or with reduced motion (Clavis). */
@Composable
fun Modifier.sharedBoundsOrSelf(key: String, clipShape: Shape = RectangleShape): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    if (rememberReducedMotion()) return this
    return with(shared) {
        this@sharedBoundsOrSelf.sharedBounds(
            rememberSharedContentState(key),
            animatedVisibilityScope = anim,
            // A slightly soft spring so the eye can follow the element between screens.
            boundsTransform = { _, _ -> spring(dampingRatio = 0.86f, stiffness = 280f) },
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
            clipInOverlayDuringTransition = OverlayClip(clipShape),
        )
    }
}

/** Shared element (same content, moving bounds): the brand mark, headline amounts. */
@Composable
fun Modifier.sharedElementOrSelf(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val anim = LocalNavAnimatedScope.current ?: return this
    if (rememberReducedMotion()) return this
    return with(shared) {
        this@sharedElementOrSelf.sharedElement(
            rememberSharedContentState(key),
            animatedVisibilityScope = anim,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.8f, stiffness = 220f) },
        )
    }
}

/** True while a shared transition runs; FABs and overlays hide so the moving element does not slide over them. */
@Composable
fun isSharedTransitionRunning(): Boolean = LocalSharedTransitionScope.current?.isTransitionActive == true
