package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The mentions of a text field that takes them (feed/mentions): the ones written so far ([draft]), the list an @ opened ([rows], empty
 * while it's closed), and the line above the field about someone mentioned who can't read the text ([unseen]).
 *
 * @property draft the field's text as last seen, and its mentions. A field that colours them while they're written asks where they are now
 *   with [MentionText.editedTo], since it draws a change before its presenter has heard of it.
 */
@Immutable
data class MentionPickerState(
    val draft: MentionText = MentionText(""),
    val rows: ImmutableList<MentionRow> = persistentListOf(),
    val unseen: AppText? = null,
    val eventSink: (MentionEvent) -> Unit = {},
) {
    /** Whether the list shows. */
    val open: Boolean
        get() = rows.isNotEmpty()

    /** How many suggestions there are ("6 suggestions"), announced when the list opens; null while it's closed. */
    val announced: AppText?
        get() = if (open) MentionTexts.count(rows.size) else null
}

/** A suggestion in the list. */
@Immutable
sealed interface MentionRow {
    /** Whom or what it mentions, a DID or a place's URI: what [MentionEvent.Pick] names. */
    val key: String

    val name: AppText

    /** Under the name: the handle or what the place is, and why it's offered, or why it can't be picked. */
    val line: AppText?

    /** Whether it can be picked: not someone who doesn't take the viewer's mentions, who is listed dimmed with why. */
    val available: Boolean

    /** A person, with their picture. */
    @Immutable
    data class Person(
        val account: ProfileViewBasic,
        override val name: AppText,
        override val line: AppText?,
        override val available: Boolean = true,
    ) : MentionRow {
        override val key: String
            get() = account.did.value
    }

    /** A trail, segment or site, with the mark its rows have elsewhere. */
    @Immutable
    data class Place(override val key: String, val mark: BrowseMark, override val name: AppText, override val line: AppText?) : MentionRow {
        override val available: Boolean
            get() = true
    }

    /** The whole row as a screen reader says it: "Wiggly Woods, Trail · On this ride". */
    val spoken: AppText
        get() = line?.let { AppText.named("mention_row_spoken", name, it) } ?: name
}

/** What the athlete does with a field's mentions. */
sealed interface MentionEvent {
    /** Puts the suggestion [key] in the text, in place of the @ and what follows it. */
    data class Pick(val key: String) : MentionEvent

    /** Closes the list and leaves the text; it stays closed until more is typed. */
    data object Dismiss : MentionEvent
}
