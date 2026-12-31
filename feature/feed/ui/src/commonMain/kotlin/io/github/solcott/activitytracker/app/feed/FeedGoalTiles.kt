package io.github.solcott.activitytracker.app.feed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.layout.layoutBounds
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemBand
import io.github.solcott.activitytracker.app.ui.adaptive.AppTile
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.pageBleed
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_all
import io.github.solcott.activitytracker.composeApp.resources.goal_your_goals
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.metPeriod
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The athlete's goal tiles at the head of their Following feed, when they have goals in progress, and the band that splits them from what
 * comes next.
 */
internal fun LazyListScope.goalTiles(state: FeedState, underWeek: Boolean) {
    if (!state.goals.showsAny) return
    item(key = "goals") {
        FeedGoalTiles(
            state.goals,
            onAll = { state.eventSink(FeedEvent.OpenGoals) },
            onGoal = { state.eventSink(FeedEvent.OpenGoal(it)) },
            onMetPlay = { state.eventSink(FeedEvent.GoalMetPlayed(it)) },
            // Under Your week it is a group after another; opening the list, the filter is over it.
            Modifier.padding(top = if (underWeek) 12.dp else 0.dp, bottom = GOALS_BOTTOM),
        )
    }
    item(key = "goalsBand") { AppItemBand() }
}

/**
 * Your goals, at the head of the athlete's own Following feed (goals/goals-page): a heading with All goals, then a tile per goal in
 * progress in a row that scrolls sideways, this week's first. Each tile is its goal's name, its figure, and its bar, session marks or a
 * mark's line, all one height, with a check once met; it reads as its goal, value and target. [onMetPlay] hears a tile start its met
 * moment, which it plays once on screen.
 */
@Composable
internal fun FeedGoalTiles(
    goals: GoalGlance,
    onAll: () -> Unit,
    onGoal: (String) -> Unit,
    onMetPlay: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        AppGroupHeader(
            stringResource(Res.string.goal_your_goals),
            trailing = {
                AppGroupAction(stringResource(Res.string.goal_all), onClick = onAll)
            },
            top = 0.dp,
            inset = 0.dp,
        )
        // What a tile is seen in: the row clips its tiles short of the window's edge beside a side column.
        val row = remember { LayoutBoundsHolder() }
        // On a phone the tiles scroll to the page's edge rather than clipping short of it.
        LazyRow(
            Modifier.pageBleed().layoutBounds(row),
            contentPadding = PaddingValues(horizontal = LocalPageBleed.current ?: 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(goals.shown, key = { it.uri.value }, contentType = { "goal" }) { goal ->
                var visible by remember { mutableStateOf(false) }
                GoalTile(
                    goals,
                    goal,
                    visible,
                    onClick = { onGoal(goal.uri.value) },
                    onMetPlay = { onMetPlay(goal.uri.value) },
                    Modifier.onVisibilityChanged(minFractionVisible = SEEN, viewportBounds = row) { visible = it },
                )
            }
        }
    }
}

/** One goal's tile, whose met moment waits until it is [visible]. */
@Composable
private fun GoalTile(
    goals: GoalGlance,
    goal: GoalView,
    visible: Boolean,
    onClick: () -> Unit,
    onMetPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spoken = goals.spoken(goal).string()
    val moment = rememberMetMoment(goals, goal, visible, onMetPlay)
    AppTile(modifier.width(TILE_WIDTH), onClick) {
        Column(
            Modifier.padding(12.dp).clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                goals.kicker(goal).string(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    goals.progress(goal)?.string().orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (goals.isMet(goal)) {
                    PlatformIcon(AppIcon.Check, contentDescription = null, Modifier.size(CHECK).graphicsLayer { landing(moment) })
                }
            }
            TileFoot(goals, goal, moment)
        }
    }
}

/** The tile's last line, one line of text high whatever it holds, so every tile is the same height. */
@Composable
private fun TileFoot(goals: GoalGlance, goal: GoalView, moment: MetMoment) {
    val style = MaterialTheme.typography.labelMedium
    Box(contentAlignment = Alignment.CenterStart) {
        Text(" ", style = style)
        val marks = goals.marks(goal)
        when {
            marks > 0 -> SessionMarks(marks, moment.marksDone(goals.marksDone(goal), marks))
            // Met, the bar is full and where even pace stands no longer matters.
            goals.showsBar(goal) -> GoalBar(moment.share(goals.share(goal)), goals.paceShare(goal).takeUnless { goals.isMet(goal) })
            else ->
                goals.line(goal)?.let {
                    Text(
                        it.string(),
                        Modifier.graphicsLayer { if (goals.isMet(goal)) landing(moment) },
                        style = style,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
        }
    }
}

/** The check, or a mark's Met, landing: it rises the last few dp into place as it fades in. */
private fun GraphicsLayerScope.landing(moment: MetMoment) {
    val landed = moment.landed
    alpha = landed
    translationY = (1f - landed) * LAND_FROM.toPx()
}

/**
 * A met goal's moment, the first time the athlete sees it met in its period: the bar fills to its end from [before], what it drew until
 * then, or the last session's mark fills, then the check lands. While [waiting] the tile shows what it did before; with no moment to play,
 * or once it has, it is still.
 */
@Stable
private class MetMoment(waiting: Boolean, private val before: Double) {
    private val fill = Animatable(0f)
    private val land = Animatable(0f)
    private var still by mutableStateOf(!waiting)

    /** Whether the moment is still to start. */
    var waiting by mutableStateOf(waiting)
        private set

    /** How far in the check is, from 0 to 1. */
    val landed: Float
        get() = if (still) 1f else land.value

    fun share(share: Double): Double = if (still) share else before + (share - before) * fill.value

    fun marksDone(done: Int, marks: Int): Int = if (!still && fill.value < HALF) minOf(done, marks - 1) else done

    suspend fun play(onLand: () -> Unit) {
        waiting = false
        try {
            fill.animateTo(1f, tween(FILL_MILLIS, easing = LinearOutSlowInEasing))
            onLand()
            land.animateTo(1f, tween(LAND_MILLIS, easing = LinearOutSlowInEasing))
        } finally {
            still = true
        }
    }
}

@Composable
private fun rememberMetMoment(goals: GoalGlance, goal: GoalView, visible: Boolean, onPlay: () -> Unit): MetMoment {
    val met = goals.isMet(goal)
    val share = goals.share(goal)
    val celebrates = goals.celebrates(goal)
    val reduced = reducesMotion()
    // The share the bar last drew before the goal was met: nothing on a feed just opened.
    var before by remember(goal.uri) { mutableDoubleStateOf(0.0) }
    // One per period met, made with it, so the tile never draws a frame of the finished state before the moment starts.
    val moment = remember(goal.uri, goal.metPeriod) { MetMoment(waiting = celebrates && !reduced, before) }
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val played by rememberUpdatedState(onPlay)
    SideEffect(met, share) { if (!met) before = share }
    SideEffect(moment, celebrates, visible) {
        if (!celebrates || !visible) return@SideEffect
        // In the tile's scope, not keyed on [celebrates]: hearing it played ends that, which would cut the moment short.
        if (moment.waiting) scope.launch { moment.play { haptics.performHapticFeedback(HapticFeedbackType.Confirm) } }
        played()
    }
    return moment
}

/** A sessions goal's sessions as dots: filled for each done. */
@Composable
private fun SessionMarks(count: Int, done: Int) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val shape = CircleShape
            Box(
                Modifier.size(MARK)
                    .then(if (i < done) Modifier.background(colors.primary, shape) else Modifier.border(1.5.dp, colors.outline, shape)),
            )
        }
    }
}

/** Under the goal tiles, over their band. */
private val GOALS_BOTTOM = 16.dp
private val TILE_WIDTH = 168.dp
private val MARK = 8.dp
private val CHECK = 16.dp
private val LAND_FROM = 4.dp

/** How much of a tile must show for its met moment to start. */
private const val SEEN = 0.6f
private const val HALF = 0.5f
private const val FILL_MILLIS = 700
private const val LAND_MILLIS = 250
