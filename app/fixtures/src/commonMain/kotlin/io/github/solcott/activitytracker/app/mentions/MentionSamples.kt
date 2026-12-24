package io.github.solcott.activitytracker.app.mentions

import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Mentions (feed/mentions): whom and what the samples mention, the rows of an open list, and what a field shows of them. */
object MentionSamples {
    val dana: ProfileViewBasic = fakeProfileBasic(Did("did:plc:dana"), handle = "dana.test", displayName = "Dana")
    val winnie: ProfileViewBasic = fakeProfileBasic(Did("did:plc:winnie"), handle = "winnie.test", displayName = "Winnie")

    /** The name of the trail [woods] is. */
    const val WOODS = "Wiggly Woods"

    /** Wiggly Woods, which the activity commented on covered. */
    val woods: MentionRow.Place = trail(MentionTexts.onActivity(Sport.RIDE))

    /** The list for "@wi" in a text about nothing saved: two people and two trails, with nothing said of how far they are. */
    val found: ImmutableList<MentionRow> =
        persistentListOf(
            person(winnie),
            person(fakeProfileBasic(Did("did:plc:will"), handle = "will.test", displayName = "Will")),
            trail(null),
            place(Nsid.FEED_PATH, "loop", BrowseMark.Line(TrailRating.EASY), "Wildcat Loop", "Trail · Ride, Run, Hike, Ski"),
        )

    private fun trail(where: AppText?) =
        place(Nsid.FEED_PATH, "woods", BrowseMark.Line(TrailRating.INTERMEDIATE), WOODS, "Trail · Ride, Run, Hike", where)

    /** The row of [name], a place that is [what], and [where] it is from the activity. */
    @Suppress("LongParameterList") // What a place's row says, as each sample varies it.
    fun place(collection: String, rkey: String, mark: BrowseMark, name: String, what: String, where: AppText? = null): MentionRow.Place =
        MentionRow.Place(
            key = AtUri.of(Did("did:plc:importer"), collection, rkey).value,
            mark = mark,
            name = AppText.written(name),
            line = AppText.dotted(listOfNotNull(AppText.written(what), where)),
        )

    /** How far a place [meters] from a ride says it is. */
    fun away(meters: Long): AppText? = MentionTexts.away(meters, Sport.RIDE, UnitSystem.Imperial)

    /** The row of [account], with [why] it's offered. */
    fun person(account: ProfileViewBasic, why: AppText? = null): MentionRow.Person =
        MentionRow.Person(
            account,
            name = LabelText.name(account),
            line = AppText.dotted(listOfNotNull(LabelText.handleLine(account.handle.value), why)),
        )

    /** [text] where the handle of each of [people] it holds, and Wiggly Woods, are mentions. */
    fun text(text: String, vararg people: ProfileViewBasic): MentionText = text(text, people.asList())

    /** [text] with [people]'s mentions, as above. */
    fun text(text: String, people: List<ProfileViewBasic>): MentionText {
        val words = people.map { "@${it.handle.value}" to it.did.value } + (WOODS to woods.key)
        return words
            .filter { (word) -> word in text }
            .fold(MentionText(text)) { written, (word, target) ->
                val at = text.indexOf(word)
                written.withMention(at, at + word.length, word, target)
            }
    }

    /**
     * What a field holding [draft] shows: the list [rows], and that [unseen], whom it mentions, can't read what's for [audience]. The text
     * is the viewer's own, or about something of [author]'s.
     */
    fun picker(
        draft: MentionText,
        rows: List<MentionRow> = emptyList(),
        unseen: List<ProfileViewBasic> = emptyList(),
        audience: String = Visibility.PUBLIC,
        author: ProfileViewBasic? = null,
    ): MentionPickerState = MentionPickerState(draft, rows.toImmutableList(), MentionTexts.unseen(outside(unseen), author, audience))

    /** The line about [unseen] under the choices of who sees an activity for [audience]. */
    fun belowChoices(unseen: List<ProfileViewBasic>, audience: String): AppText? =
        MentionTexts.unseenBelowChoices(outside(unseen), audience)

    private fun outside(people: List<ProfileViewBasic>) = people.map {
        MentionedPerson(LabelText.shownName(it), within = Visibility.PUBLIC)
    }

    /** The viewer, Alice, mentioned in someone else's text. */
    val alice: ProfileViewBasic = fakeProfileBasic(Fixed.ALICE)
}
