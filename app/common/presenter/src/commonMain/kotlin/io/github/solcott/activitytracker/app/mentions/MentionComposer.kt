package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.cursor
import io.github.solcott.activitytracker.textfield.replaceText
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The mentions of [field] (feed/mentions), saved and restored with it: the ones picked so far, kept on their words as the text changes, and
 * what [suggest] offers for the @ the cursor follows. It asks once the typing pauses; the latest asked wins, and what was offered before
 * stays until it answers. A question that fails closes the list and says nothing, since the text can still be written.
 */
@Composable
fun rememberMentionComposer(field: TextFieldState, suggest: suspend (q: String) -> GetMentionSuggestions.Output): MentionComposer {
    val composer = rememberSaveable(field, saver = MentionComposer.saver(field)) { MentionComposer(field) }
    FollowMentions(composer, suggest)
    return composer
}

/** Follows [composer]'s field while it's shown, for a composer its form keeps itself ([rememberMentionComposer] otherwise). */
@Composable
@NonRestartableComposable
internal fun FollowMentions(composer: MentionComposer, suggest: suspend (q: String) -> GetMentionSuggestions.Output) {
    val currentSuggest by rememberUpdatedState(suggest)
    LaunchedEffect(composer) { composer.follow { currentSuggest(it) } }
}

/** What [rememberMentionComposer] keeps of a field: read [draft] and [suggestions] for its state, and [written] to send what it holds. */
@Stable
class MentionComposer internal constructor(private val field: TextFieldState, written: Written = Written()) {
    /** The field's text as last seen, and its mentions. */
    var draft: MentionText by mutableStateOf(written.draft)
        private set

    /** What the open list offers; null while it's closed. */
    var suggestions: GetMentionSuggestions.Output? by mutableStateOf(null)
        private set

    /** Everyone picked in this text, by DID, those whose mention has gone since included. */
    private var picked: Map<String, PickedPerson> by mutableStateOf(written.people)

    /** The text the list was closed over by [dismiss], which only typing opens again. */
    private var dismissedOver: String? by mutableStateOf(null)

    /** The people the text mentions, each once. */
    val people: List<MentionedPerson>
        get() = draft.links.map { it.target }.distinct().mapNotNull { did -> picked[did]?.mentioned }

    /** Follows the field for as long as it runs: its mentions, and what [suggest] offers for the @ being written. */
    internal suspend fun follow(suggest: suspend (String) -> GetMentionSuggestions.Output) {
        // What the suggestions answer, so moving about in the same @ asks nothing again.
        var answered: Asked? = null
        // Text with a space in it that matched nothing: writing on is a sentence, not a longer name.
        var sentence: Asked? = null
        snapshotFlow { Seen(field.text.toString(), field.cursor, dismissedOver) }
            .collectLatest { seen ->
                catchUp()
                val asked = if (seen.text == seen.dismissedOver) null else asked()
                val ended = sentence?.let { asked != null && asked.at == it.at && asked.q.startsWith(it.q) } == true
                if (asked == null || ended) {
                    answered = null
                    suggestions = null
                    return@collectLatest
                }
                if (asked == answered) return@collectLatest
                delay(TYPING_PAUSE)
                val found = runSuspendCatching { suggest(asked.q) }.getOrNull()
                val any = found != null && (found.people.isNotEmpty() || found.places.isNotEmpty())
                answered = asked
                suggestions = found.takeIf { any }
                sentence = asked.takeIf { found != null && !any && ' ' in it.q.trim() }
            }
    }

    /** Puts the suggestion [key] in the text in place of the @ and what follows it, with the cursor a space after it. */
    fun pick(key: String) {
        val offered = suggestions ?: return
        catchUp()
        val asked = asked()
        val end = field.cursor
        val person = offered.people.firstOrNull { it.account.did.value == key }
        val words =
            if (person != null) "@${person.account.handle.value}".takeIf { person.canBeMentioned }
            else offered.places.firstOrNull { it.uri == key }?.name
        if (asked == null || end == null || words == null) return
        // A space already there is the one after it.
        val then = if (draft.text.getOrNull(end) == ' ') "" else " "
        if (person != null) picked += key to person.picked()
        draft = draft.withMention(asked.at, end, words, key, then)
        field.replaceText(asked.at, end, words + then, cursorAt = asked.at + words.length + 1)
        suggestions = null
    }

    /** Closes the list and leaves the text; it stays closed until the text changes. */
    fun dismiss() {
        dismissedOver = field.text.toString()
        suggestions = null
    }

    /** What the field holds now, to send, and to [restore] if it can't be. */
    fun written(): Written {
        catchUp()
        return Written(draft, picked)
    }

    /** Puts [written] back in the field, its mentions with it. */
    fun restore(written: Written) {
        field.setTextAndPlaceCursorAtEnd(written.draft.text)
        draft = written.draft
        picked = written.people
    }

    /**
     * Fills the field with a [saved] text and every mention its record holds. Nothing opens over it until something is typed, and who is
     * mentioned has no name until [recognise] finds them.
     */
    fun fill(saved: FacetedText?) {
        restore(Written(MentionText.of(saved)))
        dismiss()
    }

    /** What the field holds now, to save over the text it was filled from ([MentionText.savedOver]). */
    fun savedOver(saved: FacetedText?): FacetedText = written().draft.savedOver(saved)

    /**
     * Finds out who the mentions of a saved text name, as [lookup] answers: whoever nothing was picked for here, each asked about once. A
     * question that fails says nothing, and neither does the field of those it was about.
     */
    internal suspend fun recognise(lookup: suspend (List<Did>) -> List<GetMentionSuggestions.Person>) {
        val asked = mutableSetOf<String>()
        snapshotFlow { draft.links.filterNot { it.isPlace }.map { it.target }.filterNot(picked::containsKey).distinct() }
            .collect { unnamed ->
                val ask = unnamed.filter(asked::add)
                if (ask.isEmpty()) return@collect
                val found = runSuspendCatching { lookup(ask.map(::Did)) }.getOrNull().orEmpty()
                picked = found.associate { it.account.did.value to it.picked() } + picked
            }
    }

    /** Moves the mentions with a text that has changed since [draft]. */
    private fun catchUp() {
        val text = field.text.toString()
        if (text != draft.text) draft = draft.editedTo(text, field.cursor)
    }

    /**
     * The @ the cursor follows on its line, and what's written between them: one that starts the text or comes after a blank or an opening
     * bracket, outside every mention, at most [LONGEST] characters back. Null for none, and once the text holds all the mentions it may.
     */
    private fun asked(): Asked? {
        val text = draft.text
        val cursor = field.cursor
        if (cursor == null || cursor > text.length || draft.links.size >= MentionText.MAX_LINKS) return null
        // Nothing before the last mention, nor before the line, is being written now.
        val from = maxOf(draft.links.filter { it.start < cursor }.maxOfOrNull { it.end } ?: 0, cursor - LONGEST - 1, 0)
        return (cursor - 1 downTo from)
            .firstOrNull { text[it] == '\n' || text.opensMention(it) }
            ?.takeIf { text[it] == '@' }
            ?.let { Asked(it, text.substring(it + 1, cursor)) }
    }

    /** What following the field looks at: any of it changing may open, narrow or close the list. */
    private data class Seen(val text: String, val cursor: Int?, val dismissedOver: String?)

    /** An @ at [at] and the text [q] between it and the cursor. */
    private data class Asked(val at: Int, val q: String)

    /** A text with its mentions, and who they are. */
    class Written
    internal constructor(val draft: MentionText = MentionText(""), internal val people: Map<String, PickedPerson> = emptyMap())

    internal companion object {
        /** How long typing pauses before the list asks. */
        val TYPING_PAUSE = 200.milliseconds

        /** The most characters between an @ and the cursor. */
        const val LONGEST = 64

        /** Each mention as three values after the text and their number, then each person as four. */
        fun saver(field: TextFieldState): Saver<MentionComposer, Any> =
            listSaver(
                save = { composer ->
                    val written = composer.written()
                    val mentioned = written.draft.links.map { it.target }.toSet()
                    listOf<Any?>(written.draft.text, written.draft.links.size) +
                        written.draft.links.flatMap { listOf(it.start, it.end, it.target) } +
                        written.people
                            .filterKeys { it in mentioned }
                            .flatMap { (did, it) -> listOf(did, it.displayName, it.handle, it.within) }
                },
                restore = { saved ->
                    val links =
                        saved.drop(2).take(saved[1] as Int * 3).chunked(3) { (start, end, target) ->
                            MentionLink(start as Int, end as Int, target as String)
                        }
                    val people =
                        saved.drop(2 + links.size * 3).chunked(4) { (did, name, handle, within) ->
                            did as String to PickedPerson(name as String?, handle as String, within as String?)
                        }
                    MentionComposer(field, Written(MentionText(saved[0] as String, links.toImmutableList()), people.toMap()))
                },
            )
    }
}

/** Whether the character [at] is an @ that starts this text or comes after a blank or an opening bracket. */
private fun String.opensMention(at: Int): Boolean = this[at] == '@' && (at == 0 || this[at - 1].let { it.isWhitespace() || it in OPENING })

private const val OPENING = "([{"

private fun GetMentionSuggestions.Person.picked() = PickedPerson(account.displayName, account.handle.value, within)
