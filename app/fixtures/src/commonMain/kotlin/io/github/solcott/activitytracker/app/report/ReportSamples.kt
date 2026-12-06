package io.github.solcott.activitytracker.app.report

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.data.moderation.ReportReason
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.toImmutableList

object ReportSamples {
    private fun state(reason: ReportReason?, sent: Boolean = false, note: String = "") =
        ReportState(
            authorName = "Bob",
            reason = reason,
            note = textFieldStateOf(note),
            sending = false,
            sent = sent,
            offerBlock = true,
            error = null,
            eventSink = {},
        )

    private fun inClub(reason: String? = null) =
        state(null)
            .copy(
                destination = ReportDestination.Club,
                clubName = "Lone Peak Riders",
                clubReasons = ModReasonType.ALL.toImmutableList(),
                clubReason = reason,
            )

    val default: ReportState
        get() = state(null)

    val all: Map<String, ReportState>
        get() = mapOf(SampleKind.LOADED to default, "chosen" to state(ReportReason.SPAM), "sent" to state(ReportReason.SPAM, sent = true))

    /**
     * Beyond [all]: every step both sheets draw. Other with no note yet, sending, a failure that kept the reason and note, and sent on a
     * profile the viewer blocks already, with no Block offer.
     */
    val variants: Map<String, ReportState>
        get() =
            all +
                mapOf(
                    "other" to state(ReportReason.OTHER),
                    "sending" to state(ReportReason.HARASSMENT, note = "Rude comments on every ride").copy(sending = true),
                    "failed" to
                        state(ReportReason.HARASSMENT, note = "Rude comments on every ride")
                            .copy(error = UiError(UiError.Kind.SendReport, DataError.Network)),
                    "sentNoBlock" to state(ReportReason.SPAM, sent = true).copy(offerBlock = false),
                    "sentPrivate" to state(ReportReason.HARASSMENT, sent = true).copy(subjectPublic = false),
                    // Inside a club (clubs/club-moderation): sent to its moderators by default, with the reasons it accepts.
                    "club" to inClub(),
                    "clubChosen" to inClub(ModReasonType.VIOLATION),
                    "clubToApp" to state(null).copy(destination = ReportDestination.App, clubName = "Lone Peak Riders"),
                    "clubSent" to inClub(ModReasonType.SPAM).copy(sent = true, subjectPublic = false),
                )
}
