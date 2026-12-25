package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.mentions.MentionRow
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.MentionTexts
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Mentions in Lone Peak Riders (feed/mentions, clubs/club-discussions, clubs/club-page). */
object ClubMentionSamples {
    private const val CLUB_NAME = "Lone Peak Riders"

    /** The list for "@da" in a thread: Dana, a member, Dave, who moderates, and Dan, who isn't in the club and can't be picked. */
    val people: ImmutableList<MentionRow> =
        persistentListOf(
            MentionSamples.person(MentionSamples.dana, MentionTexts.clubRole(ClubRole.MEMBER)),
            MentionSamples.person(
                fakeProfileBasic(Did("did:plc:dave"), handle = "dave.test", displayName = "Dave"),
                MentionTexts.clubRole(ClubRole.MODERATOR),
            ),
            MentionSamples.person(fakeProfileBasic(Did("did:plc:dan"), handle = "dan.test", displayName = "Dan"))
                .copy(line = MentionTexts.notInClub(CLUB_NAME), available = false),
        )

    private const val TYPED = "Upper lot at 6:30, then two laps. Ask @da"

    /** New thread with the list open over its foot. */
    val composing: ClubThreadDraft
        get() = ClubDiscussionSamples.draft(text = TYPED).copy(mentions = MentionSamples.picker(MentionText(TYPED), people))

    private val written =
        MentionSamples.text("Upper lot at 6:30, then two laps of Wiggly Woods. @dana.test has the gate code.", MentionSamples.dana)

    /** Alice's thread, which names Dana and Wiggly Woods. */
    val thread
        get() = fakeClubThread("3kdawn", text = written.text).copy(facets = written.facets())

    private val asking = MentionSamples.text("@dana.test, is it the same one?", MentionSamples.dana)

    /** The list of threads: one whose line is cut before what it names, and one that shows Dana in colour, since a row opens its thread. */
    val threads: ClubState
        get() =
            ClubDiscussionSamples.discussions
                .getValue(SampleKind.LOADED)
                .copy(
                    threads =
                        PagedStates.end(
                            persistentListOf(
                                thread,
                                fakeClubThread("3kgate", text = asking.text).copy(title = "Gate code", facets = asking.facets()),
                            ) + ClubDiscussionSamples.threads.takeLast(1),
                            Unit,
                        ),
                )

    /** That thread's page, where they are links. */
    val page: ClubThreadState
        get() =
            ClubThreadState(
                "did:plc:lonepeak",
                ContentStates.loaded(ClubThreadSamples.page(thread = thread)),
            )

    /** The page with a reply being written: Alice, who started it, and Carol, who replied. */
    val replying: ClubThreadState
        get() {
            val typed = "Good call @"
            val rows =
                persistentListOf(
                    MentionSamples.person(MentionSamples.alice, MentionTexts.startedThread),
                    MentionSamples.person(fakeProfileBasic(Fixed.CAROL), MentionTexts.replied),
                )
            val page = ClubThreadSamples.page(thread = thread)
            return ClubThreadState(
                "did:plc:lonepeak",
                ContentStates.loaded(
                    page.copy(
                        comments =
                            page.comments.copy(
                                draft = textFieldStateOf(typed),
                                mentions = MentionSamples.picker(MentionText(typed), rows),
                            ),
                    ),
                ),
            )
        }

    private val description =
        MentionSamples.text("Dawn rides from Wiggly Woods, Tuesdays and Saturdays. New here? Say hi to @dana.test.", MentionSamples.dana)

    /** The club on About, whose description names Dana and Wiggly Woods. */
    val about: ClubState
        get() =
            ClubState(
                "did:plc:lonepeak",
                ContentStates.loaded(
                    fakeClubView().copy(description = description.text, descriptionFacets = description.facets()),
                ),
                ClubSamples.members,
                chosenTab = ClubTab.About,
            )

    /** Create club with Dana named in a description anyone can read, and the line that says so. */
    val describing: CreateClubState
        get() =
            CreateClubSamples.filled.copy(
                about = textFieldStateOf(description.text),
                mentions = MentionSamples.picker(description),
                visibility = ClubVisibility.PUBLIC,
            )

    /** Edit profile with the list open: Dana, a member, and Dave, a moderator. */
    val editing: CreateClubState
        get() {
            val typed = "Dawn rides on the Corner Canyon trails. Say hi to @da"
            return CreateClubSamples.filled.copy(
                editing = true,
                keptAvatar = true,
                keptCover = true,
                about = textFieldStateOf(typed),
                mentions = MentionSamples.picker(MentionText(typed), people.take(2)),
            )
        }
}
