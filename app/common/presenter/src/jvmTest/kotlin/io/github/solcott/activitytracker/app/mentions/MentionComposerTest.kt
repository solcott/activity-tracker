package io.github.solcott.activitytracker.app.mentions

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.text.TextRange
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.MentionPolicy
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/** feed/mentions: when a field's list opens, narrows and closes, what picking puts in the text, and which mentions edits keep. */
@OptIn(ExperimentalCoroutinesApi::class)
class MentionComposerTest {
    private val bob = person("bob", "Bob")
    private val dan = person("dan", "Dan").copy(refusedBy = MentionPolicy.MUTUALS)
    private val wiggly = place("wiggly", "Wiggly Woods")
    private val everything = listOf(bob, dan) to listOf(wiggly)

    private val textField = TextFieldState()
    private val composer = MentionComposer(textField)

    /** What was asked, in order. */
    private val asked = mutableListOf<String>()

    /** What each question is answered: by default what [everything] holds that contains it. */
    private var answer: suspend (String) -> GetMentionSuggestions.Output = { q -> matching(q) }

    private fun person(name: String, displayName: String, within: String? = null) =
        GetMentionSuggestions.Person(
            ProfileViewBasic(Did("did:plc:$name"), handle = Handle("$name.test"), displayName = displayName),
            within = within,
        )

    private fun place(rkey: String, name: String) =
        GetMentionSuggestions.Place(
            path =
                PathView(
                    AtUri("at://did:plc:importer/${Nsid.FEED_PATH}/$rkey"),
                    cid = Cid("bafy$rkey"),
                    kind = "trail",
                    name = name,
                    lines = emptyList(),
                    lengthMeters = 1_000,
                    source = "osm",
                    license = "ODbL-1.0",
                    sports = listOf("ride"),
                    groupCount = 1,
                    oneWays = emptyList(),
                ),
        )

    private fun matching(q: String): GetMentionSuggestions.Output {
        val typed = q.trim().lowercase()
        val (people, places) = everything
        return GetMentionSuggestions.Output(
            people = people.filter { typed in it.account.handle.value && (typed.isNotEmpty() || it.refusedBy == null) },
            places = places.filter { typed in it.name.orEmpty().lowercase() },
        )
    }

    private fun mentions(block: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch {
            composer.follow { q ->
                asked += q
                answer(q)
            }
        }
        runCurrent()
        block()
    }

    /** Types [text] at the cursor, a character at a time. */
    private fun TestScope.type(text: String) = text.forEach { char ->
        textField.edit {
            val at = selection.end
            replace(at, at, char.toString())
            selection = TextRange(at + 1)
        }
        seen()
    }

    /** Lets the composer see the field as it is now. */
    private fun TestScope.seen() {
        Snapshot.sendApplyNotifications()
        runCurrent()
    }

    /** Waits past the typing pause. */
    private fun TestScope.pause() {
        advanceTimeBy(MentionComposer.TYPING_PAUSE)
        runCurrent()
    }

    private fun TestScope.write(text: String) {
        type(text)
        pause()
    }

    private val offered: List<String>
        get() =
            composer.suggestions?.let { it.people.map { p -> p.account.handle.value } + it.places.map { p -> p.name.orEmpty() } }.orEmpty()

    private val shown: String
        get() = textField.text.toString()

    private fun mentioned() =
        composer.written().draft.let { draft -> draft.links.map { draft.text.substring(it.start, it.end) to it.target } }

    private fun backspace() = textField.edit {
        val at = selection.end
        replace(at - 1, at, "")
    }

    @Test
    fun anAtOpensTheListOnceTypingPauses() = mentions {
        type("did you take @wiggly wo")
        assertEquals(emptyList(), offered)
        assertEquals(emptyList(), asked, "not at each letter")
        pause()
        assertEquals(listOf("wiggly wo"), asked, "spaces included")
        assertEquals(listOf("Wiggly Woods"), offered)
    }

    @Test
    fun rightAfterTheAtItAsksForTheConversation() = mentions {
        write("Loved @")
        assertEquals(listOf(""), asked)
        assertEquals(listOf("bob.test", "Wiggly Woods"), offered)
    }

    @Test
    fun whatOpensItAndWhatDoesNot() = mentions {
        for ((written, q) in
            listOf(
                "write to me@example.com" to null,
                "(@bo" to "bo",
                "[@bo" to "bo",
                "one\n@bo" to "bo",
                "@bo\n" to null,
                "@bo\nand" to null,
                "no at all" to null,
                "@" + "b".repeat(64) to "b".repeat(64),
                "@" + "b".repeat(65) to null,
            )) {
            asked.clear()
            textField.setTextAndPlaceCursorAtEnd("")
            seen()
            textField.setTextAndPlaceCursorAtEnd(written)
            seen()
            pause()
            assertEquals(listOfNotNull(q), asked, written)
        }
    }

    @Test
    fun inTheMiddleOfAText() = mentions {
        textField.setTextAndPlaceCursorAtEnd("did take it")
        textField.edit { selection = TextRange(4) }
        seen()
        write("@bo")
        assertEquals(listOf("bo"), asked)
        composer.pick("did:plc:bob")
        assertEquals("did @bob.test take it", shown)
        assertEquals(TextRange(14), textField.selection)
    }

    @Test
    fun ordinaryWordsAfterAnAtCloseItAndStopAsking() = mentions {
        write("@ the")
        assertEquals(emptyList(), offered)
        write(" top")
        assertEquals(listOf(" the", " the top"), asked)
        write(" it was windy")
        assertEquals(2, asked.size, "a sentence, not a longer name")
        assertEquals("@ the top it was windy", shown)
        // Another @ is another question.
        write(" @bo")
        assertEquals("bo", asked.last())
    }

    @Test
    fun earlierRowsStayWhileTheNextLoadAndTheLatestWins() = mentions {
        val gate = CompletableDeferred<Unit>()
        write("@bo")
        assertEquals(listOf("bob.test"), offered)
        answer = { q -> if (q == "bob") gate.await().let { matching("wig") } else matching(q) }
        write("b")
        assertEquals(listOf("bob.test"), offered, "still there")
        write(".")
        gate.complete(Unit)
        runCurrent()
        assertEquals(listOf("bo", "bob", "bob."), asked)
        assertEquals(listOf("bob.test"), offered, "the answer to bob came too late")
    }

    @Test
    fun aFailureClosesItQuietlyAndTheNextLetterAsksAgain() = mentions {
        write("@b")
        answer = { throw IOException("offline") }
        write("o")
        assertNull(composer.suggestions)
        answer = { q -> matching(q) }
        write("b")
        assertEquals(listOf("bob.test"), offered)
    }

    @Test
    fun pickingAPersonPutsTheirHandleInTheText() = mentions {
        write("Nice one @bo")
        composer.pick("did:plc:bob")
        assertEquals("Nice one @bob.test ", shown)
        assertEquals(TextRange(shown.length), textField.selection)
        assertNull(composer.suggestions)
        assertEquals(listOf("@bob.test" to "did:plc:bob"), mentioned())
        seen()
        pause()
        assertEquals(listOf("bo"), asked, "nothing asks again")
    }

    @Test
    fun pickingAPlacePutsItsNameWithoutTheAt() = mentions {
        write("Next time @wig")
        composer.pick(wiggly.uri!!)
        assertEquals("Next time Wiggly Woods ", shown)
        assertEquals(listOf("Wiggly Woods" to wiggly.uri), mentioned())
    }

    @Test
    fun someoneWhoCannotBeMentionedCannotBePicked() = mentions {
        write("@dan")
        assertEquals(listOf("dan.test"), offered)
        composer.pick("did:plc:dan")
        assertEquals("@dan", shown)
        assertEquals(emptyList(), mentioned())
    }

    @Test
    fun aHandleTypedByHandIsPlainText() = mentions {
        write("@bob.test ")
        assertEquals(emptyList(), mentioned())
        assertNull(composer.written().draft.trimmed().facets())
    }

    @Test
    fun backspacingIntoAMentionDropsItAndOpensTheListThere() = mentions {
        write("@bo")
        composer.pick("did:plc:bob")
        backspace()
        seen()
        assertEquals(listOf("@bob.test" to "did:plc:bob"), mentioned(), "the space after it")
        backspace()
        seen()
        assertEquals("@bob.tes", shown)
        assertEquals(emptyList(), mentioned())
        pause()
        assertEquals("bob.tes", asked.last())
        assertEquals(listOf("bob.test"), offered)
    }

    @Test
    fun dismissingKeepsItClosedUntilMoreIsTyped() = mentions {
        write("@wi")
        composer.dismiss()
        seen()
        pause()
        assertNull(composer.suggestions)
        assertEquals("@wi", shown)
        textField.edit { selection = TextRange(1) }
        seen()
        pause()
        assertNull(composer.suggestions, "moving the cursor isn't typing")
        textField.edit { selection = TextRange(3) }
        write("g")
        assertEquals(listOf("Wiggly Woods"), offered)
    }

    @Test
    fun twentyMentionsAreTheMost() = mentions {
        repeat(MentionText.MAX_LINKS) {
            write("@bo")
            assertNotNull(composer.suggestions, "mention ${it + 1}")
            composer.pick("did:plc:bob")
        }
        asked.clear()
        write("@bo")
        assertEquals(emptyList(), asked)
        assertEquals(MentionText.MAX_LINKS, mentioned().size)
    }

    @Test
    fun aRestoredFieldKeepsItsMentionsAndWhoTheyAre() = mentions {
        answer = { GetMentionSuggestions.Output(listOf(bob.copy(within = Visibility.FOLLOWERS)), places = listOf(wiggly)) }
        write("@bo")
        composer.pick("did:plc:bob")
        write("and @wig")
        composer.pick(wiggly.uri!!)
        val saver = MentionComposer.saver(textField)
        val saved = with(saver) { SaverScope { true }.save(composer) }!!
        val restored = saver.restore(saved)!!
        assertEquals(composer.written().draft, restored.draft)
        assertEquals(listOf(MentionedPerson(AppText.written("Bob"), Visibility.FOLLOWERS)), restored.people)
    }

    @Test
    fun aRefusedTextComesBackWithItsMentions() = mentions {
        write("@bo")
        composer.pick("did:plc:bob")
        val written = composer.written()
        textField.setTextAndPlaceCursorAtEnd("")
        seen()
        assertEquals(emptyList(), mentioned())
        composer.restore(written)
        seen()
        assertEquals("@bob.test ", shown)
        assertEquals(listOf("@bob.test" to "did:plc:bob"), mentioned())
    }

    @Test
    fun aRowSaysWhoOrWhatItIsAndWhy() = mentions {
        val here = wiggly.copy(onSubject = true)
        val away = place("ridge", "Ridge Trail").copy(distanceMeters = 1_931)
        answer = {
            GetMentionSuggestions.Output(
                people = listOf(bob.copy(role = "author"), person("cy", "Cy").copy(role = "commenter"), dan),
                places = listOf(here, away),
            )
        }
        write("@")
        val state = composer.state(MentionSubject(bob.account, Sport.RIDE), Visibility.PUBLIC, UnitSystem.Imperial)
        fun handle(of: String) = AppText.named("handle_format", AppText.written(of))
        val lines = state.rows.map { it.line }
        assertEquals(AppText.dotted(handle("bob.test"), AppText.named("mention_author_ride")), lines[0])
        assertEquals(AppText.dotted(handle("cy.test"), AppText.named("mention_commented")), lines[1])
        assertEquals(AppText.named("mention_refused_mutuals", AppText.written("Dan")), lines[2])
        assertEquals(listOf(true, true, false, true, true), state.rows.map { it.available })
        assertEquals("mention_on_ride", (lines[3] as AppText.Named).args.last().let { (it as AppText.Named).name })
        assertEquals("mention_from_ride", (lines[4] as AppText.Named).args.last().let { (it as AppText.Named).name })
        val onPost = composer.state(MentionSubject(bob.account, sport = null), Visibility.PUBLIC, UnitSystem.Imperial)
        assertEquals("mention_author_post", ((onPost.rows[0].line as AppText.Named).args.last() as AppText.Named).name)
    }

    @Test
    fun aClubsRowSaysWhoTheyAreThereAndWhoIsNot() = mentions {
        answer = {
            GetMentionSuggestions.Output(
                people =
                    listOf(
                        person("ada", "Ada").copy(within = null, role = "author"),
                        person("cy", "Cy").copy(within = null, role = "commenter"),
                        person("mo", "Mo").copy(within = null, role = "moderator"),
                        person("em", "Em").copy(within = null, role = "member"),
                        person("dan", "Dan").copy(within = null, notMember = true),
                    ),
                places = listOf(place("ridge", "Ridge Trail")),
            )
        }
        write("@")
        val state = composer.stateInClub("Lone Peak Riders", author = person("ada", "Ada").account)
        fun reason(row: MentionRow) = ((row.line as AppText.Named).args.last() as? AppText.Named)?.name
        assertEquals(
            listOf("mention_started_thread", "mention_replied", "club_role_moderator", "club_member"),
            state.rows.take(4).map(::reason),
        )
        assertEquals(AppText.named("mention_not_in_club", AppText.written("Lone Peak Riders")), state.rows[4].line)
        assertEquals(listOf(true, true, true, true, false, true), state.rows.map { it.available })
        composer.pick("did:plc:dan")
        assertEquals(emptyList(), mentioned(), "choosing someone outside the club does nothing")
        assertNull(state.unseen, "everyone who can be picked reads it")
    }

    @Test
    fun eachKindOfMentionOpensItsPage() {
        fun pageOf(target: String) = mentionScreen(target)?.let { it::class.simpleName }
        assertEquals("ProfileScreen", pageOf("did:plc:bob"))
        assertEquals("PathScreen", pageOf("at://did:plc:importer/${Nsid.FEED_PATH}/a"))
        assertEquals("SegmentScreen", pageOf("at://did:plc:importer/${Nsid.FEED_SEGMENT}/a"))
        assertEquals("SiteScreen", pageOf("at://did:plc:importer/${Nsid.FEED_SITE}/a"))
        assertNull(pageOf("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/a"))
    }

    private val saved = rides("@bob.test" to "bob", "@dan.test" to "dan").let { FacetedText(it.text, it.facets()) }

    private fun rides(vararg people: Pair<String, String>): MentionText {
        val text = "Up @bob.test and @dan.test"
        return people.fold(MentionText(text)) { at, (words, name) ->
            val start = text.indexOf(words)
            at.withMention(start, start + words.length, words, "did:plc:$name")
        }
    }

    @Test
    fun aFieldFilledFromASavedTextHoldsItsMentionsAndOpensNothing() = mentions {
        composer.fill(saved)
        seen()
        pause()
        assertEquals(emptyList(), asked)
        assertEquals(listOf("@bob.test" to "did:plc:bob", "@dan.test" to "did:plc:dan"), mentioned())
        assertSame(saved.facets, composer.savedOver(saved).facets, "saved as it was, it keeps exactly what its record held")
        textField.edit { replace(0, 0, "Finally! ") }
        seen()
        assertEquals(listOf("@bob.test" to "did:plc:bob", "@dan.test" to "did:plc:dan"), mentioned())
    }

    @Test
    fun whomASavedTextMentionsIsLookedUpOnceAndWhoWasPickedNever() = mentions {
        val lookedUp = mutableListOf<List<String>>()
        composer.fill(saved)
        backgroundScope.launch {
            composer.recognise { dids ->
                lookedUp += dids.map { it.value }
                listOf(bob.copy(within = Visibility.FOLLOWERS))
            }
        }
        seen()
        // Dan isn't among those answered, so nothing can be said of him.
        assertEquals(listOf(MentionedPerson(AppText.written("Bob"), Visibility.FOLLOWERS)), composer.people)
        answer = { GetMentionSuggestions.Output(listOf(person("cy", "Cy", Visibility.MUTUALS)), places = emptyList()) }
        write(" @cy")
        composer.pick("did:plc:cy")
        seen()
        assertEquals(listOf("Bob", "Cy").map(AppText::written), composer.people.map { it.name })
        assertEquals(listOf(listOf("did:plc:bob", "did:plc:dan")), lookedUp)
    }

    @Test
    fun aLookupThatFailsSaysNothing() = mentions {
        composer.fill(saved)
        backgroundScope.launch { composer.recognise { throw IOException("offline") } }
        seen()
        assertEquals(emptyList(), composer.people)
        assertEquals(2, mentioned().size)
    }
}
