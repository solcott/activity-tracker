package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize

/**
 * How every folding strip and card moves: its body grows and folds quickly to start and settles without overshoot, fading as it goes, and
 * its [AppStripChevron] turns on the same no-bounce spring. Use [enter] and [exit] with `AnimatedVisibility` for a body that opens under a
 * row that stays put.
 */
object StripMotion {
    /** The body's size as it grows and folds. */
    val size: FiniteAnimationSpec<IntSize> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** The chevron's turn. */
    val turn: AnimationSpec<Float> = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** A body growing out from under its row. */
    val enter: EnterTransition
        get() = expandVertically(size, expandFrom = Alignment.Top) + fadeIn()

    /** A body folding back up under its row. */
    val exit: ExitTransition
        get() = shrinkVertically(size, shrinkTowards = Alignment.Top) + fadeOut()
}
