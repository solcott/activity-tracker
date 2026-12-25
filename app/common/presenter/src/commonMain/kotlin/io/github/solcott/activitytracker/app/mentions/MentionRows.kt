package io.github.solcott.activitytracker.app.mentions

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SegmentTexts
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlinx.collections.immutable.toImmutableList

/**
 * What a text with mentions is about: its [author], null for the viewer, an activity's [sport], null for anything else, and the name of the
 * [club] whose thread or description it is, null outside a club.
 */
@Immutable data class MentionSubject(val author: ProfileViewBasic?, val sport: String?, val club: String? = null)

/** Someone picked, as the text's mention needs them once the list is gone: their names, and who of the author's readers they're among. */
internal data class PickedPerson(val displayName: String?, val handle: String, val within: String?) {
    val mentioned: MentionedPerson
        get() = MentionedPerson(LabelText.shownName(displayName, handle), within)
}

/** This field's mentions for its screen's state: its list's rows for [subject], and who of those mentioned a text for [audience] misses. */
fun MentionComposer.state(subject: MentionSubject, audience: String, units: UnitSystem): MentionPickerState {
    val offered = suggestions
    val people = offered?.people.orEmpty().map { it.row(subject) }
    val places = offered?.places.orEmpty().mapNotNull { it.row(subject, units) }
    return MentionPickerState(
        draft = draft,
        rows = (people + places).toImmutableList(),
        unseen = MentionTexts.unseen(this.people, subject.author, audience),
        eventSink = { event ->
            when (event) {
                is MentionEvent.Pick -> pick(event.key)
                MentionEvent.Dismiss -> dismiss()
            }
        },
    )
}

/**
 * This field's mentions for a text in the club named [club] (clubs/club-discussions): only its members can be picked, and they all read it,
 * so nobody is said not to. A club's text is nowhere, so no place is said to be near it.
 */
fun MentionComposer.stateInClub(club: String, author: ProfileViewBasic? = null): MentionPickerState =
    state(MentionSubject(author, sport = null, club = club), Visibility.PUBLIC, UnitSystem.Metric)

/** The page a mention of [target] opens: a person's profile by DID, or a trail's, segment's or site's by URI; null for anything else. */
fun mentionScreen(target: String): Screen? =
    if (!target.startsWith("at://")) ProfileScreen(target)
    else
        when (AtUri(target).collection) {
            Nsid.FEED_PATH -> PathScreen(target)
            Nsid.FEED_SEGMENT -> SegmentScreen(target)
            Nsid.FEED_SITE -> SiteScreen(target)
            else -> null
        }

private fun GetMentionSuggestions.Person.row(subject: MentionSubject): MentionRow.Person {
    val refusal = refusedBy?.let { MentionTexts.refusal(account, it) }
    val why =
        when (role) {
            ROLE_AUTHOR -> if (subject.club != null) MentionTexts.startedThread else MentionTexts.author(subject.sport)
            ROLE_PARTNER -> subject.sport?.let(MentionTexts::partner)
            ROLE_COMMENTER -> if (subject.club != null) MentionTexts.replied else MentionTexts.commented
            else -> role?.let(MentionTexts::clubRole)
        }
    val outside = subject.club?.takeIf { notMember == true }?.let(MentionTexts::notInClub)
    return MentionRow.Person(
        account = account,
        name = LabelText.name(account),
        line = refusal ?: outside ?: AppText.dotted(listOfNotNull(LabelText.handleLine(account.handle.value), why)),
        available = canBeMentioned,
    )
}

private fun GetMentionSuggestions.Place.row(subject: MentionSubject, units: UnitSystem): MentionRow.Place? {
    val key = uri
    val shown = markAndLine()
    if (key == null || shown == null) return null
    // A post covers no ground, so nothing is on it or near it.
    val why =
        subject.sport?.let { sport ->
            if (onSubject == true) MentionTexts.onActivity(sport) else distanceMeters?.let { MentionTexts.away(it, sport, units) }
        }
    return MentionRow.Place(key, shown.mark, AppText.written(name.orEmpty()), AppText.dotted(shown.line + listOfNotNull(why)))
}

/** The place's mark as its rows elsewhere have it, and what it is: "Trail · Ride, Run, Hike", "Segment · Ride", "Summit". */
private fun GetMentionSuggestions.Place.markAndLine(): MarkAndLine? =
    path?.let { path ->
        val row = BrowseRow.Path(path)
        MarkAndLine(
            SegmentBrowseTexts.mark(row),
            listOfNotNull(SegmentBrowseTexts.kind(row), SegmentBrowseTexts.pathSports(path, path.sports)),
        )
    }
        ?: segment?.let { segment ->
            val type = SegmentTexts.type(segment.record.sport, segment.record.kind, segment.track)
            MarkAndLine(BrowseMark.Line(TrailRating.of(segment)), listOf(MentionTexts.segment, type))
        }
        ?: site?.let { MarkAndLine(SiteBrowseTexts.mark(it), listOf(SiteBrowseTexts.line(it))) }

private data class MarkAndLine(val mark: BrowseMark, val line: List<AppText>)

/** Whether a mention of them would link: their policy admits the viewer, and they're in the club whose thread this is. */
internal val GetMentionSuggestions.Person.canBeMentioned: Boolean
    get() = refusedBy == null && notMember != true

/** The place's URI, which a mention of it names. */
internal val GetMentionSuggestions.Place.uri: String?
    get() = (path?.uri ?: segment?.uri ?: site?.uri)?.value

/** The place's name, as its row reads and as it goes into the text. */
internal val GetMentionSuggestions.Place.name: String?
    get() = path?.name ?: segment?.currentName ?: site?.currentName

private const val ROLE_AUTHOR = "author"
private const val ROLE_PARTNER = "partner"
private const val ROLE_COMMENTER = "commenter"
