package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.solcott.activitytracker.app.ui.reducesMotion

/**
 * How every folding strip and card moves: its body grows and folds quickly to start and settles without overshoot, fading as it goes, and
 * its [AppStripChevron] turns on the same no-bounce spring. Use [enter] and [exit] with `AnimatedVisibility` for a body that opens under a
 * row that stays put.
 *
 * When the viewer asks for less motion ([reducesMotion]) nothing grows, folds or turns: the body cross-fades in place and the chevron
 * snaps, so what opened is still marked without anything sliding.
 */
object StripMotion {
    private val spring: FiniteAnimationSpec<IntSize> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    private val slideSpring: FiniteAnimationSpec<IntOffset> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
    private val turnSpring: AnimationSpec<Float> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** The body's size as it grows and folds. */
    val size: FiniteAnimationSpec<IntSize>
        @Composable @ReadOnlyComposable get() = if (reducesMotion()) snap() else spring

    /** A card sliding in or out over a map (places/explore). */
    val slide: FiniteAnimationSpec<IntOffset>
        @Composable @ReadOnlyComposable get() = if (reducesMotion()) snap() else slideSpring

    /** The chevron's turn. */
    val turn: AnimationSpec<Float>
        @Composable @ReadOnlyComposable get() = if (reducesMotion()) snap() else turnSpring

    /** A body growing out from under its row. */
    val enter: EnterTransition
        @Composable
        @ReadOnlyComposable
        get() = if (reducesMotion()) fadeIn(tween(REDUCED_FADE_MS)) else expandVertically(spring, expandFrom = Alignment.Top) + fadeIn()

    /** A body folding back up under its row. */
    val exit: ExitTransition
        @Composable
        @ReadOnlyComposable
        get() =
            if (reducesMotion()) fadeOut(tween(REDUCED_FADE_MS)) else shrinkVertically(spring, shrinkTowards = Alignment.Top) + fadeOut()
}

/** How long a strip's body takes to fade in or out in place of growing, under reduced motion. */
private const val REDUCED_FADE_MS = 150
