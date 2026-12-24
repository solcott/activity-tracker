package io.github.solcott.activitytracker.app.interactions

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalAutoFocus
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.AtUri
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/** The comment a page opened at, as its rows draw it (feed/comments "A comment has a link of its own"). Get one from [landOnComment]. */
@Stable
class CommentLanding internal constructor() {
    /** The comment landed on, which keeps the screen reader's place after its light has gone. */
    internal var on: AtUri? by mutableStateOf(null)

    /** How strongly its row is lit. */
    internal val light = Animatable(0f)
    internal val focus = FocusRequester()

    /** How far down its thread's card its row starts, once it's laid out. */
    internal var rowTop: Float? by mutableStateOf(null)
}

/**
 * Opens [listState] at the comment [state] names (`CommentsState.landOn`), its row a quarter of the way down so what comes before it shows
 * above, lights the row for a moment and moves the screen reader to it. The list starts at its thread, never scrolling there, and with
 * reduced motion the light goes without fading. [before] is how many items the list has above the comments' own ([comments]).
 */
@Composable
fun landOnComment(listState: LazyListState, state: CommentsState?, before: Int): CommentLanding {
    val landing = remember { CommentLanding() }
    val landOn = state?.landOn
    val thread = state?.let(CommentsTexts::landingThread)
    // The threads come after the comments' heading.
    val index = if (thread == null) null else before + 1 + thread
    SideEffect(landOn) {
        if (landOn != null && index != null) {
            landing.on = landOn
            listState.requestScrollToItem(index)
        }
    }
    val autoFocus = LocalAutoFocus.current
    val still = reducesMotion()
    // On the comment landed on, not on what the state still asks for, so that ending doesn't put the light out.
    LaunchedEffect(landing.on) {
        if (landing.on == null || index == null) return@LaunchedEffect
        landing.light.snapTo(1f)
        val top = snapshotFlow { landing.rowTop }.filterNotNull().first()
        listState.scrollToItem(index, (top - listState.layoutInfo.viewportSize.height * FROM_TOP).roundToInt())
        if (autoFocus) landing.focus.requestFocus()
        state?.eventSink?.invoke(CommentEvent.Landed)
        delay(LIT)
        if (still) landing.light.snapTo(0f) else landing.light.animateTo(0f, tween(FADE_MS))
    }
    return landing
}

/** The row of [uri]: lit across its card while [landing] is on it. Goes before the row's own padding. */
@Composable
internal fun Modifier.landing(uri: AtUri, landing: CommentLanding?): Modifier {
    if (landing == null || landing.on != uri) return this
    val color = MaterialTheme.colorScheme.secondaryContainer
    return onPlaced { landing.rowTop = it.positionInParent().y }.drawBehind { drawRect(color, alpha = landing.light.value) }
}

/** The author line of [uri]'s row, which a screen reader starts from when [landing] is on it. */
internal fun Modifier.landingFocus(uri: AtUri, landing: CommentLanding?): Modifier =
    if (landing == null || landing.on != uri) this else focusRequester(landing.focus).focusable().semantics(mergeDescendants = true) {}

/** Says that the comment the page was opened at isn't there, over everything else, when it isn't (`CommentsState.notThere`). */
fun LazyListScope.commentNotThere(state: CommentsState, horizontal: Dp = 0.dp) {
    if (!state.notThere) return
    item(key = "not-there") {
        Text(
            CommentsTexts.notThere.string(),
            Modifier.padding(horizontal = horizontal + 16.dp).padding(bottom = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** How far down the list the row lands. */
private const val FROM_TOP = 0.25f

/** How long the row stays lit, then how long the light takes to go. */
private val LIT = 1500.milliseconds
private const val FADE_MS = 600
