package io.github.solcott.activitytracker.app.preview

import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import com.slack.circuit.subcircuit.SubUi
import io.github.solcott.activitytracker.app.club.ClubDiscoverState
import io.github.solcott.activitytracker.app.club.ClubDiscoverSubScreen
import io.github.solcott.activitytracker.app.club.ClubDiscoverUi
import io.github.solcott.activitytracker.app.detail.BlueskyComposeScreen
import io.github.solcott.activitytracker.app.detail.BlueskyComposeState
import io.github.solcott.activitytracker.app.detail.BlueskyComposeUi
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterScreen
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterState
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterUi
import io.github.solcott.activitytracker.app.names.ProposePlaceNameScreen
import io.github.solcott.activitytracker.app.names.ProposePlaceNameState
import io.github.solcott.activitytracker.app.names.ProposePlaceNameUi
import io.github.solcott.activitytracker.app.report.ReportScreen
import io.github.solcott.activitytracker.app.report.ReportState
import io.github.solcott.activitytracker.app.report.ReportUi
import io.github.solcott.activitytracker.app.sensors.SensorGroup
import io.github.solcott.activitytracker.app.sensors.SensorsSheet
import io.github.solcott.activitytracker.app.sensors.SensorsSheetUi
import io.github.solcott.activitytracker.app.sensors.SensorsState
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.PreviewSubUis
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.location.SensorKind
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.persistentListOf

/**
 * The session's sub-screens with their real UIs, for [AppPreview]: the feed filter, reporting, segment name proposals and club search. A
 * new sub-screen registers here too. Production code, like [AppPreview]: `:androidApp`'s screenshot tests use it.
 */
object SessionPreviewSubUis : PreviewSubUis {
    override fun ui(screen: SubScreen<*>): SubUi<*>? =
        when (screen) {
            is FeedFilterScreen -> SubUi<FeedFilterState> { state, modifier -> FeedFilterUi(state, modifier) }
            is ReportScreen -> SubUi<ReportState> { state, modifier -> ReportUi(state, modifier) }
            is BlueskyComposeScreen -> SubUi<BlueskyComposeState> { state, modifier -> BlueskyComposeUi(state, modifier) }
            is SensorsSheet -> SubUi<SensorsState> { state, modifier -> SensorsSheetUi(state, modifier) }
            is ProposePlaceNameScreen -> SubUi<ProposePlaceNameState> { state, modifier -> ProposePlaceNameUi(state, modifier) }
            is ClubDiscoverSubScreen -> SubUi<ClubDiscoverState> { state, modifier -> ClubDiscoverUi(state, modifier) }
            else -> null
        }

    override fun defaultState(screen: SubScreen<*>): SubCircuitUiState? =
        when (screen) {
            is FeedFilterScreen -> FeedFilterState(screen.initial, typePicker = null, customRange = null, eventSink = {})
            is ReportScreen ->
                ReportState(
                    authorName = screen.authorName,
                    reason = null,
                    note = textFieldStateOf(),
                    sending = false,
                    sent = false,
                    offerBlock = screen.offerBlock,
                    error = null,
                    eventSink = {},
                )
            is SensorsSheet ->
                SensorsState(groups = persistentListOf(SensorGroup(SensorKind.HeartRate, paired = null)), sheet = true, eventSink = {})
            // Nothing searched yet, as for a new athlete with no mapped activity (so no Near me), with Create club after it.
            is ClubDiscoverSubScreen ->
                ClubDiscoverState(
                    textFieldStateOf(),
                    pagedStateOf(Outcome.Data(Page(emptyList<ClubViewBasic>(), Unit, next = null), Origin.Network)) { it.did },
                )
            else -> null
        }
}
