package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.activityType

/**
 * The combine picker (feed/combined-activities): its explanation as one line with More, then a card of the activities this one can be
 * combined with, each showing how it overlaps this one as two lanes and in words, with Combine outlined.
 */
@CircuitInject(CombinePickerScreen::class, SessionScope::class)
@Composable
fun CombinePickerUi(state: CombinePickerState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val retry = { state.eventSink(CombinePickerEvent.Retry) }
    ListScreen(
        title = CombinePickerTexts.title.string(),
        onBack = { state.eventSink(CombinePickerEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadCombineCandidates,
        onRetry = retry,
        modifier = modifier,
        listState = listState,
    ) { candidates ->
        item { Explanation(CombinePickerTexts.explanation, Modifier.padding(16.dp)) }
        item { RefreshStatus(state.content, UiError.Kind.LoadCombineCandidates, retry, Modifier.padding(horizontal = 16.dp)) }
        state.error?.let { error -> item { ErrorText(error, Modifier.padding(16.dp)) } }
        if (candidates.isEmpty()) {
            item { Centered { Text(CombinePickerTexts.none.string()) } }
        } else {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column {
                        candidates.forEachIndexed { index, activity ->
                            if (index > 0) AppStripDivider()
                            Candidate(
                                activity,
                                lanes = CombinePickerTexts.lanes(state, activity),
                                overlap = CombinePickerTexts.overlap(state, activity)?.string(),
                                combining = CombinePickerTexts.isCombining(state, activity),
                                enabled = CombinePickerTexts.picks(state),
                                onPick = { state.eventSink(CombinePickerTexts.pick(activity)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One activity to combine with: its type, title over its start, length and device, its lanes and overlap, and Combine. */
@Composable
private fun Candidate(
    activity: ActivityView,
    lanes: CombineLane?,
    overlap: String?,
    combining: Boolean,
    enabled: Boolean,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val record = activity.record
    Row(
        modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActivityTypeIcon(record.activityType, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(CombinePickerTexts.heading(activity).string(), style = MaterialTheme.typography.titleSmall)
            Text(
                listOfNotNull(
                        CombinePickerTexts.detail(activity, LocalClock.current.now(), LocalTimeZone.current).string(),
                        CombinePickerTexts.device(activity)?.string(),
                    )
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            lanes?.let { Lanes(it) }
            overlap?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Box(Modifier.width(IntrinsicSize.Max), contentAlignment = Alignment.Center) {
            AppSecondaryButton(onClick = onPick, Modifier.alpha(if (combining) 0f else 1f), enabled = enabled) {
                Text(CombinePickerTexts.combine.string())
            }
            if (combining) AppProgressIndicator(Modifier.size(20.dp))
        }
    }
}

/**
 * This activity and the candidate on one axis, as two thin tonal tracks: this one in muted ink, the candidate in violet, the athlete's
 * choice. Hidden from accessibility: the words beside it say the same.
 */
@Composable
private fun Lanes(lanes: CombineLane) {
    val own = MaterialTheme.colorScheme.onSurfaceVariant
    val other = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().height(LANES_HEIGHT).testTag(CombinePickerTags.LANES).clearAndSetSemantics {}) {
        val lane = (size.height - LANE_GAP.toPx()) / 2
        fun bar(top: Float, from: Double, to: Double, color: Color) {
            drawRoundRect(track, Offset(0f, top), Size(size.width, lane), CornerRadius(lane / 2))
            val x = (from * size.width).toFloat()
            val w = ((to - from) * size.width).toFloat().coerceAtLeast(lane)
            drawRoundRect(color, Offset(x, top), Size(w, lane), CornerRadius(lane / 2))
        }
        bar(0f, lanes.ownStart, lanes.ownEnd, own)
        bar(lane + LANE_GAP.toPx(), lanes.otherStart, lanes.otherEnd, other)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}

private val LANES_HEIGHT = 14.dp
private val LANE_GAP = 4.dp
