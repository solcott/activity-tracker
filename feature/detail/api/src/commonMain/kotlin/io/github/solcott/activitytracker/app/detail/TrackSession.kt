package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.EffortMark
import io.github.solcott.activitytracker.app.segment.EffortTexts
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.TrackTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.EffortView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * One lap track an activity went round (segments/lap-tracks), a row of its Tracks card: the track's [segment] and [name], its swatch's
 * [look], its [line] ("Circuit · 15 laps · 14:31 on track"), and trailing its [value] over [valueLabel] ("56.2" over "best lap", or "38:20"
 * over "on track"), with its [marks] under the line as an effort row has them ([EffortTexts.marks]).
 */
@Immutable
data class TrackSession(
    val segment: AtUri,
    val name: String,
    val look: PlaceSignLook,
    val line: AppText,
    val value: String,
    val valueLabel: AppText,
    val marks: ImmutableList<EffortMark> = persistentListOf(),
) {
    /** What opening it sends: the track's page. */
    val open: ActivityDetailEvent
        get() = ActivityDetailEvent.SegmentOpened(segment)
}

/** Whether [effort] is on a lap track, listed in the Tracks card rather than among the activity's segments. */
fun isTrackEffort(effort: EffortView): Boolean = TrackTexts.isTrack(effort)

/** [efforts]' track efforts as Tracks card rows, each track once (the AppView gives one effort per track), in the order they began. */
fun trackSessionsOf(efforts: List<EffortView>): ImmutableList<TrackSession> =
    efforts
        .filter(::isTrackEffort)
        .sortedBy { it.startOffset }
        .distinctBy { it.segment.uri }
        .map { effort ->
            TrackSession(
                segment = effort.segment.uri,
                name = effort.segment.name,
                look = TrackTexts.swatch(effort.segment.track),
                line = TrackTexts.rowLine(effort),
                value = TrackTexts.value(effort),
                valueLabel = TrackTexts.valueLabel(effort),
                marks = EffortTexts.marks(effort),
            )
        }
        .toImmutableList()
