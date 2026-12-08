package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Immutable
import com.slack.circuit.subcircuit.SubCircuitOuterEvent
import com.slack.circuit.subcircuit.SubCircuitUiState
import com.slack.circuit.subcircuit.SubScreen
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.data.moderation.ReportLimits
import io.github.solcott.activitytracker.data.moderation.ReportReason
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The report sheet (`moderation/reports`) for [target], by [authorName]. Once sent it thanks the athlete and, when [offerBlock], offers to
 * block the author ([ReportOuterEvent.Block]), which the host confirms as its own Block does.
 */
@Immutable
data class ReportScreen(
    val target: ReportTarget,
    val authorName: String,
    val offerBlock: Boolean,
    /** The club the target is in, when it is (clubs/club-moderation): the sheet offers Send to, Club moderators first. */
    val club: ClubReportPlace? = null,
) : SubScreen<ReportOuterEvent>

/** A report target inside a club: the club, its name, and the subject as the club's host knows it. */
@Immutable
data class ClubReportPlace(
    val club: Did,
    val clubName: String,
    /** A space record URI, or an account's DID. */
    val subject: String,
    val cid: String? = null,
)

/** Who a report inside a club goes to. */
enum class ReportDestination {
    /** The club's own moderators, at its host. */
    Club,

    /** The app's moderators. */
    App,
}

@Immutable
sealed interface ReportOuterEvent : SubCircuitOuterEvent {
    /** The sheet is done, sent or not. */
    data object Closed : ReportOuterEvent

    /** The athlete took the offer to block [author]; the sheet is done. */
    data class Block(val author: Did) : ReportOuterEvent
}

@Immutable
data class ReportState(
    val authorName: String,
    /** Null until the athlete picks one. */
    val reason: ReportReason?,
    /** Optional unless [reason] is [ReportReason.OTHER], at most [ReportLimits.MAX_NOTE_LENGTH]. */
    val note: TextFieldState,
    val sending: Boolean,
    /** The report went: the sheet thanks the athlete. */
    val sent: Boolean,
    /** Once [sent], Block is offered: the author isn't blocked already. */
    val offerBlock: Boolean,
    /** Why the last send failed; the reason and note stay for a retry. */
    val error: UiError?,
    /** The subject is public; else the sent sheet says moderators open it only under review, each look recorded. */
    val subjectPublic: Boolean = true,
    /**
     * The note has text, as the presenter read it when it made this state. Reading it there makes typing that fills or empties the note
     * publish a new state, which is how a native sheet's Send follows [canSend]; [canSend] itself reads the note live.
     */
    val noteWritten: Boolean = note.text.isNotBlank(),
    /** Inside a club, where the report goes; null outside one, where it goes to the app's moderators. */
    val destination: ReportDestination? = null,
    /** Inside a club, its name, for Send to and the sent sheet. */
    val clubName: String? = null,
    /** The reasons the club accepts (`org.atgrp.mod.defs#reasonType` values), offered while [destination] is the club. */
    val clubReasons: ImmutableList<String> = persistentListOf(),
    /** The club reason picked, while [destination] is the club. */
    val clubReason: String? = null,
    val eventSink: (ReportEvent) -> Unit,
) : SubCircuitUiState {
    /** Whether the report goes to the club's moderators. */
    val toClub: Boolean
        get() = destination == ReportDestination.Club

    val canSend: Boolean
        get() =
            !sending &&
                if (toClub) clubReason != null && (clubReason != ModReasonType.OTHER || note.text.isNotBlank())
                else reason != null && (!reason.requiresNote || note.text.isNotBlank())

    /** The chosen reason needs a note: the note's label says so, and Send waits for one. */
    val noteRequired: Boolean
        get() = if (toClub) clubReason == ModReasonType.OTHER else reason?.requiresNote == true

    /** The chosen reason's key among [reasonOptions], or null before one is chosen. */
    val chosenReasonKey: String?
        get() = if (toClub) clubReason else reason?.name

    /** The reasons the sheet lists for where the report goes: the club's, or the app's. */
    val reasonOptions: List<ChoiceOption>
        get() =
            if (toClub) clubReasons.map { ChoiceOption(it, ReportTexts.clubReason(it), ReportTexts.clubReasonDescription(it)) }
            else ReportTexts.reasonOptions

    /** What choosing the reason option [key] sends; null for a key that names no reason. */
    fun pick(key: String): ReportEvent? =
        if (toClub) ReportEvent.PickClubReason(key).takeIf { key in clubReasons } else ReportTexts.pick(key)

    /** Whether [destination] is the one chosen, asked per choice from Swift. */
    fun isDestination(destination: ReportDestination): Boolean = this.destination == destination
}

sealed interface ReportEvent {
    data class PickReason(val reason: ReportReason) : ReportEvent

    /** Inside a club: who the report goes to. */
    data class PickDestination(val destination: ReportDestination) : ReportEvent

    /** A club reason (`org.atgrp.mod.defs#reasonType`), while the report goes to the club. */
    data class PickClubReason(val reasonType: String) : ReportEvent

    data object Send : ReportEvent

    /** Takes the offer to block the author. */
    data object Block : ReportEvent

    data object Close : ReportEvent
}

/**
 * Report as a host carries it, a sub-state with its own sink: the open sheet, and the block it offered once the athlete took it, waiting
 * for the host's usual Block confirmation.
 */
@Immutable
data class Reporting(
    /** Report is offered at all: a labeler is configured. Each host still leaves it off the viewer's own content. */
    val available: Boolean = false,
    val sheet: ReportScreen? = null,
    /** The author to block, named, while the confirmation shows. */
    val confirmBlock: BlockOffer? = null,
    val eventSink: (ReportingEvent) -> Unit = {},
) {
    /**
     * What a comment's Report sends to [eventSink]: the sheet for [comment] by its URI and CID, naming its author [authorName] as each UI
     * shows them (their display name, else their `@handle`), so neither UI builds a report target (dev/shared-display-text).
     */
    fun reportComment(comment: CommentView, authorName: String): ReportingEvent.Open =
        ReportingEvent.Open(
            ReportTarget.Comment(
                comment.uri,
                comment.cid,
                comment.author.did,
                isPublic = (comment.audience ?: Visibility.PUBLIC) == Visibility.PUBLIC,
            ),
            authorName,
        )
}

@Immutable data class BlockOffer(val author: Did, val name: String)

sealed interface ReportingEvent {
    /** Opens the sheet for [target]; [offerBlock] when the viewer doesn't block its author already. */
    data class Open(val target: ReportTarget, val authorName: String, val offerBlock: Boolean = true, val club: ClubReportPlace? = null) :
        ReportingEvent

    data class Sheet(val event: ReportOuterEvent) : ReportingEvent

    /** The block confirmation's answer. */
    data class ConfirmBlock(val confirmed: Boolean) : ReportingEvent
}
