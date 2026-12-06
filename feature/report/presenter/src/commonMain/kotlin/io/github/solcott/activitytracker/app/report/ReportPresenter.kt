package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.subcircuit.SubCircuitInject
import com.slack.circuit.subcircuit.SubPresenter
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ReportReason
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.toImmutableList

/** The report sheet: picks a reason and an optional note, sends them, then thanks the athlete and offers to block the author. */
@SubCircuitInject(ReportScreen::class, SessionScope::class)
@Inject
class ReportPresenter(
    private val screen: ReportScreen,
    private val reports: ReportRepository,
    private val clubModeration: ClubModerationRepository,
) : SubPresenter<ReportOuterEvent, ReportState> {
    @Suppress("CyclomaticComplexMethod") // One sheet: its steps are a few branches on the same retained state.
    @Composable
    override fun present(outerEventSink: (ReportOuterEvent) -> Unit): ReportState {
        var reason by rememberRetained { mutableStateOf<ReportReason?>(null) }
        val note = rememberRetained { textFieldStateOf() }
        var sent by rememberRetained { mutableStateOf(false) }
        var error by rememberRetained { mutableStateOf<UiError?>(null) }
        val flights = rememberSingleFlight()
        val club = screen.club
        // Inside a club the report goes to its moderators unless the athlete picks the app's (clubs/club-moderation).
        var destination by rememberRetained { mutableStateOf(club?.let { ReportDestination.Club }) }
        var clubReason by rememberRetained { mutableStateOf<String?>(null) }
        val clubReasons by
            produceRetainedState(ModReasonType.ALL, club?.club) {
                value = club?.let { clubModeration.reasons(it.club) } ?: ModReasonType.ALL
            }
        val toClub = destination == ReportDestination.Club && club != null
        // A pick made from the default list counts only while the club's own reasons, read later, still offer it.
        val offeredClubReason = clubReason?.takeIf { it in clubReasons }
        return ReportState(
            authorName = screen.authorName,
            reason = reason,
            note = note,
            sending = flights.isRunning(ReportEvent.Send),
            sent = sent,
            offerBlock = screen.offerBlock,
            error = error,
            subjectPublic = screen.target.isPublic,
            // Read here, in composition, so a note typed in a native field publishes a new state (Send follows it there).
            noteWritten = note.text.isNotBlank(),
            destination = destination,
            clubName = club?.clubName,
            clubReasons = clubReasons.toImmutableList(),
            clubReason = offeredClubReason,
        ) { event ->
            when (event) {
                is ReportEvent.PickReason -> if (!sent) reason = event.reason
                is ReportEvent.PickDestination -> if (!sent && club != null) destination = event.destination
                is ReportEvent.PickClubReason -> if (!sent && event.reasonType in clubReasons) clubReason = event.reasonType
                ReportEvent.Send -> {
                    val picked = reason
                    val pickedClub = offeredClubReason
                    // The repository refuses "other" without a note too; checked here so nothing is sent or reported.
                    val complete =
                        if (toClub) pickedClub != null && (pickedClub != ModReasonType.OTHER || note.text.isNotBlank())
                        else picked != null && (!picked.requiresNote || note.text.isNotBlank())
                    if (complete && !sent) {
                        error = null
                        flights.launchAction(ReportEvent.Send, UiError.Kind.SendReport, onError = { error = it }) {
                            if (toClub) {
                                val place = checkNotNull(club)
                                clubModeration.report(place.club, place.subject, checkNotNull(pickedClub), note.text.toString(), place.cid)
                            } else {
                                reports.report(screen.target, checkNotNull(picked), note.text.toString())
                            }
                            sent = true
                        }
                    }
                }
                ReportEvent.Block -> if (sent && screen.offerBlock) outerEventSink(ReportOuterEvent.Block(screen.target.author))
                ReportEvent.Close -> outerEventSink(ReportOuterEvent.Closed)
            }
        }
    }
}
