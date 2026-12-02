package io.github.solcott.activitytracker.app.report

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.moderation.BlockTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.data.moderation.ReportReason
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** One of the report sheet's reasons, as an object Swift reads one at a time (a collection of enums can't reach it). */
@Immutable
data class ReportReasonChoice(val reason: ReportReason) {
    val label: AppText
        get() = ReportTexts.reason(reason)

    /** What the reason covers, in one line under its name. */
    val description: AppText
        get() = ReportTexts.reasonDescription(reason)
}

/**
 * What the report sheet (`moderation/reports`) and its host's Block confirmation say, chosen once for the shared and the native sheets
 * (dev/shared-display-text).
 */
object ReportTexts {
    /** "Report Bob". */
    fun title(authorName: String): AppText = AppText.named("report_title", AppText.written(authorName))

    /** The menu entry that opens the sheet. */
    val menuEntry: AppText
        get() = AppText.named("action_report")

    val reasonPrompt: AppText
        get() = AppText.named("report_reason_prompt")

    /** Every reason, in the order the sheet lists them. */
    val reasons: ImmutableList<ReportReasonChoice>
        get() = ReportReason.entries.map(::ReportReasonChoice).toImmutableList()

    /**
     * Every reason as the sheet's choice list draws it (DESIGN.md "Choices in a strip"): its name and what it covers. Keys are
     * `ReportReason` names; [ReportState.chosenReasonKey] is the chosen one's, and [pick] turns a key back into the event.
     */
    val reasonOptions: List<ChoiceOption>
        get() = reasons.map { ChoiceOption(it.reason.name, it.label, it.description) }

    /** What choosing the reason option [key] sends; null for a key that names no reason. */
    fun pick(key: String): ReportEvent? = ReportReason.entries.find { it.name == key }?.let(ReportEvent::PickReason)

    fun reason(reason: ReportReason): AppText =
        AppText.named(
            when (reason) {
                ReportReason.SPAM -> "report_reason_spam"
                ReportReason.SEXUAL -> "report_reason_sexual"
                ReportReason.VIOLENCE -> "report_reason_violence"
                ReportReason.HARASSMENT -> "report_reason_harassment"
                ReportReason.MISLEADING -> "report_reason_misleading"
                ReportReason.OTHER -> "report_reason_other"
            },
        )

    /** What [reason] covers, in one line under its name (moderation/reports). */
    fun reasonDescription(reason: ReportReason): AppText =
        AppText.named(
            when (reason) {
                ReportReason.SPAM -> "report_reason_spam_description"
                ReportReason.SEXUAL -> "report_reason_sexual_description"
                ReportReason.VIOLENCE -> "report_reason_violence_description"
                ReportReason.HARASSMENT -> "report_reason_harassment_description"
                ReportReason.MISLEADING -> "report_reason_misleading_description"
                ReportReason.OTHER -> "report_reason_other_description"
            },
        )

    /** The note's label: optional, or for a reason that needs one, asking what's wrong. */
    fun note(state: ReportState): AppText = AppText.named(if (state.noteRequired) "report_note_required" else "report_note")

    /** The most characters the note holds: a longer edit is refused. */
    val noteLimit: Int
        get() = ReportRepository.MAX_NOTE_LENGTH

    /** What the app's moderators may see of a report, under the note. */
    val privateNote: AppText
        get() = AppText.named("report_private_note")

    val send: AppText
        get() = AppText.named("report_send")

    val thanksTitle: AppText
        get() = AppText.named("report_thanks_title")

    val thanksMessage: AppText
        get() = AppText.named("report_thanks_message")

    val nextTitle: AppText
        get() = AppText.named("report_next_title")

    /**
     * What happens next, numbered, and nothing else (moderation/reports): it went to the moderators; and, for a subject that isn't public,
     * that they open it only while it's under review, each look recorded (moderation/private-subjects).
     */
    fun nextSteps(state: ReportState): ImmutableList<AppText> =
        listOfNotNull(AppText.named("report_step_sent"), AppText.named("report_step_private").takeUnless { state.subjectPublic })
            .toImmutableList()

    /** The Block offer card's title: "Stop seeing Bob?". */
    fun blockTitle(authorName: String): AppText = AppText.named("report_block_title", AppText.written(authorName))

    /** What blocking does, on the offer's card (graph/blocks). */
    val blockEffect: AppText
        get() = AppText.named("report_block_effect")

    /** Closes the sent sheet without blocking. */
    val done: AppText
        get() = AppText.named("action_done")

    /** "Block Bob", offered once the report is sent. */
    fun blockOffer(authorName: String): AppText = AppText.named("report_block_offer", AppText.written(authorName))

    /** The host's Block confirmation for [offer], as the profile's Block asks it. */
    fun blockConfirmTitle(offer: BlockOffer): AppText = BlockTexts.confirmTitle(AppText.written(offer.name))

    val blockConfirmMessage: AppText
        get() = BlockTexts.confirmMessage

    val block: AppText
        get() = BlockTexts.confirmAction
}
