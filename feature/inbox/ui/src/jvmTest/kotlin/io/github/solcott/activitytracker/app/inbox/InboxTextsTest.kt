package io.github.solcott.activitytracker.app.inbox

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.interactions.CommentsTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.InboxCountTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationPeople
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject

/** What the Inbox says of its comments, replies and mentions (graph/inbox-updates), and that every string it names exists. */
class InboxTextsTest {
    private val mention = InboxSamples.comments[0]
    private val onMine = InboxSamples.comments[2]
    private val inDiscussion = InboxSamples.comments[3]
    private val inReport = InboxSamples.texts[2]
    private val inBio = InboxSamples.texts[3]

    private fun NotificationItem.on(subject: NotificationSubject) = copy(subject = subject)

    private val ride = onMine.subject as NotificationSubject.Activity

    @Test
    fun whyItsListedNamesItsWriter() {
        val carol = LabelText.shownName(InboxTexts.author(mention))
        assertEquals(AppText.named("inbox_mentioned", carol), InboxTexts.why(mention))
        assertEquals(AppText.named("inbox_replied", carol), InboxTexts.why(mention.copy(reason = NotificationReason.REPLY)))
        assertEquals(AppText.named("inbox_commented", carol), InboxTexts.why(mention.copy(reason = NotificationReason.COMMENT)))
        assertEquals(AppText.named("inbox_commented", carol), InboxTexts.why(mention.copy(reason = "reaction")), "a newer app's reason")
    }

    private fun liked(count: Int, by: ProfileViewBasic = InboxTexts.author(mention)) =
        NotificationItem(
            NotificationReason.LIKE,
            subject = ride,
            at = mention.at,
            people = NotificationPeople(accounts = listOf(by), count = count),
        )

    private fun plural(name: String, others: Int, text: String) =
        AppText.Plural(name, others, persistentListOf(LabelText.shownName(InboxTexts.author(mention)), AppText.written(text)))

    @Test
    fun aGroupNamesItsLatestAndCountsTheOthers() {
        val carol = LabelText.shownName(InboxTexts.author(mention))
        assertEquals(AppText.named("inbox_liked_activity", carol), InboxTexts.why(liked(1)))
        assertEquals(plural("inbox_liked_activity_others", 1, "1"), InboxTexts.why(liked(2)))
        assertEquals(plural("inbox_liked_activity_others", 99, "99"), InboxTexts.why(liked(100)))
        assertEquals(plural("inbox_reposted_post_others", 1, "1"), InboxTexts.why(liked(2).copy(reason = NotificationReason.REPOST)))
        val many = liked(500).copy(people = liked(500).people?.copy(more = true))
        val said = AppText.named("inbox_more_than", AppText.written("499"))
        assertEquals(AppText.Plural("inbox_liked_activity_others", 499, persistentListOf(carol, said)), InboxTexts.why(many))
        val unnamed = ProfileViewBasic(Did("did:plc:nameless"), handle = Handle.INVALID)
        assertEquals(AppText.named("inbox_liked_activity", LabelText.unknownAccount), InboxTexts.why(liked(1, unnamed)))
    }

    @Test
    fun whatPeopleDidIsListedOnceForEachReasonAndThing() {
        val like = liked(3)
        assertEquals(InboxTexts.id(like), InboxTexts.id(liked(2, ProfileViewBasic(Fixed.BOB, handle = Handle("bob.test")))))
        assertNotEquals(InboxTexts.id(like), InboxTexts.id(like.copy(reason = NotificationReason.REPOST)))
        val joined = like.copy(reason = NotificationReason.JOIN)
        val bobs = joined.copy(people = NotificationPeople(listOf(ProfileViewBasic(Fixed.BOB, handle = Handle("bob.test"))), count = 1))
        assertNotEquals(InboxTexts.id(joined), InboxTexts.id(bobs), "each who joined has a row")
        assertEquals(InboxSamples.people.size, InboxSamples.people.map(InboxTexts::id).distinct().size)
        val onComment = mention.copy(reason = NotificationReason.LIKE, people = like.people)
        assertNotEquals(InboxTexts.id(mention), InboxTexts.id(onComment))
    }

    @Test
    fun onlyLikesAndRepostsDontCallForAttention() {
        val quiet = NotificationReason.all.filterNot { InboxTexts.callsForAttention(mention.copy(reason = it)) }
        assertEquals(listOf(NotificationReason.LIKE, NotificationReason.REPOST), quiet)
    }

    @Test
    fun aLikedCommentIsJudgedByWhoLikedItNotByItsOwnLabels() {
        val spam = listOf(LabelView(Fixed.ALICE, value = "spam"))
        val mine = InboxSamples.people.first { it.comment != null }
        assertTrue(InboxTexts.notices(mine.copy(comment = mine.comment?.copy(labels = spam))).isEmpty())
    }

    @Test
    fun whereItWasWrittenSaysWhoseAndWhat() {
        val ridge = AppText.written("Ridge loop")
        assertEquals(AppText.named("inbox_on_yours", ridge), InboxTexts.place(onMine, Fixed.ALICE))
        assertEquals(AppText.named("inbox_on_theirs", LabelText.shownName(ride.author), ridge), InboxTexts.place(onMine, Fixed.BOB))
        assertEquals(
            AppText.named("inbox_on_yours", LabelText.activityType(ActivityType(Sport.RIDE, null))),
            InboxTexts.place(onMine.on(ride.copy(title = null)), Fixed.ALICE),
            "an activity with no title is named by its type",
        )
        val post = onMine.on(NotificationSubject.Post(ride.uri, author = ride.author))
        assertEquals(AppText.named("inbox_on_your_post"), InboxTexts.place(post, Fixed.ALICE))
        assertEquals(AppText.named("inbox_on_their_post", LabelText.shownName(ride.author)), InboxTexts.place(post, Fixed.BOB))
    }

    @Test
    fun aDiscussionNamesItsThreadAndThenItsClub() {
        fun line(item: NotificationItem) = InboxTexts.line(item, Fixed.ALICE, Fixed.NOW, TimeZone.UTC)
        val club = AppText.written("Lone Peak Riders")
        val title = AppText.written("Saturday's route")
        val posted = CommentsTexts.posted(inDiscussion.at, Fixed.NOW, TimeZone.UTC)
        assertEquals(AppText.dotted(listOf(AppText.named("inbox_on_thread", title), club, posted)), line(inDiscussion))
        val thread = inBio.on(inDiscussion.subject)
        assertEquals(AppText.named("inbox_in_thread", title), InboxTexts.place(thread, Fixed.ALICE), "named in the thread itself")
        val parts = InboxTexts.threadLine(inDiscussion, Fixed.ALICE, Fixed.NOW, TimeZone.UTC)
        assertEquals(InboxThreadLine(AppText.named("inbox_on_thread", title), AppText.dotted(club, posted)), parts)
        assertNull(InboxTexts.threadLine(onMine, Fixed.ALICE, Fixed.NOW, TimeZone.UTC))
        val untitled = (inDiscussion.subject as NotificationSubject.Discussion).copy(title = null)
        assertEquals(AppText.named("inbox_in_a_thread"), InboxTexts.place(inDiscussion.on(untitled), Fixed.ALICE))
        assertEquals(
            LabelText.unknownAccount,
            InboxTexts.club(inDiscussion.on(untitled.copy(clubName = "handle.invalid"))),
            "a club with no name whose handle doesn't check out",
        )
    }

    @Test
    fun aClubsDescriptionIsTheClubsOwn() {
        val item = inBio.on(NotificationSubject.Club(Did("did:plc:lonepeak"), clubName = "Lone Peak Riders"))
        assertTrue(InboxTexts.isClubs(item))
        assertFalse(InboxTexts.isClubs(inDiscussion))
        assertEquals(AppText.named("inbox_in_club_description"), InboxTexts.place(item, Fixed.ALICE))
        assertTrue(InboxTexts.opens(item))
    }

    @Test
    fun aTextSaysWhereItIsAndWhenItWasPlaced() {
        fun place(subject: NotificationSubject) = InboxTexts.place(inBio.on(subject), Fixed.ALICE)
        val writer = LabelText.shownName(InboxTexts.author(inBio))
        val lap = ride.copy(author = InboxTexts.author(inBio), title = "Tuesday lap")
        assertEquals(AppText.named("inbox_in_theirs", writer, AppText.written("Tuesday lap")), place(lap))
        assertEquals(AppText.named("inbox_in_their_post", writer), place(NotificationSubject.Post(ride.uri, author = lap.author)))
        assertEquals(AppText.named("inbox_in_their_bio", writer), place(inBio.subject))
        assertEquals(AppText.named("inbox_in_report", AppText.written("Wiggly Woods")), place(inReport.subject))
        assertEquals(
            AppText.named("inbox_in_unnamed_report"),
            place((inReport.subject as NotificationSubject.Report).copy(placeName = null)),
        )
        assertEquals(
            AppText.dotted(AppText.named("inbox_in_their_bio", writer), CommentsTexts.posted(inBio.at, Fixed.NOW, TimeZone.UTC)),
            InboxTexts.line(inBio, Fixed.ALICE, Fixed.NOW, TimeZone.UTC),
        )
    }

    @Test
    fun aTextIsShownFromShortlyBeforeTheAthletesOwnName() {
        val words = InboxTexts.words(inReport, Fixed.ALICE)
        assertTrue(words.text.startsWith("…"), words.text)
        val own = words.links.single { it.target == Fixed.ALICE.value }
        assertEquals("@Alice", words.text.substring(own.start, own.end))
        assertTrue(own.start <= 41, "at ${own.start}")
    }

    @Test
    fun aLabelOnTheTextsOwnRecordIsNoticedAsOnAComment() {
        val labels = listOf(LabelView(Fixed.ALICE, value = "spam"))
        val onComment = InboxTexts.notices(mention.copy(comment = mention.comment?.copy(labels = labels)))
        assertTrue(onComment.isNotEmpty())
        assertEquals(onComment, InboxTexts.notices(inBio.copy(text = inBio.text?.copy(labels = labels))))
    }

    @Test
    fun aPlaceOfANewerAppIsNotNamedAndOpensNothing() {
        val newer = mention.on(NotificationSubject.Unknown(JsonObject(emptyMap())))
        assertNull(InboxTexts.place(newer, Fixed.ALICE))
        assertFalse(InboxTexts.opens(newer))
        assertTrue(InboxTexts.opens(mention))
    }

    @Test
    fun theLeadCountsWhatWaitsAndWhatsNew() {
        fun labels(waiting: Int, new: Int, more: Boolean = false) =
            InboxTexts.lead(waiting, new, more).figures.map { it.number to it.label }
        val three = AppText.whole(3) to AppText.Plural("inbox_waiting_label", 3)
        val two = AppText.whole(2) to AppText.Plural("inbox_new_label", 2)
        assertEquals(listOf(three, two), labels(3, 2))
        assertEquals(listOf(three), labels(3, 0))
        assertEquals(listOf(two), labels(0, 2))
        assertEquals(listOf(null to AppText.named("inbox_nothing_waiting")), labels(0, 0))
        assertEquals(AppText.named("inbox_more_than", AppText.whole(100)), labels(0, 100, more = true).single().first)
    }

    @Test
    fun aSectionOfMoreThanThreeFolds() {
        assertEquals(listOf(2, 3, 3), listOf(2, 3, 8).map { InboxFold.shown(it, open = false) })
        assertEquals(listOf(false, false, true), listOf(2, 3, 8).map { InboxFold.offersAll(it, open = false) })
        assertEquals(8, InboxFold.shown(8, open = true))
        assertFalse(InboxFold.offersAll(8, open = true))
    }

    @Test
    fun everyNameTheInboxChoosesHasItsString() {
        val subjects =
            listOf(
                mention.subject,
                ride,
                NotificationSubject.Post(ride.uri, author = ride.author),
                inDiscussion.subject,
                (inDiscussion.subject as NotificationSubject.Discussion).copy(title = null),
            )
        val rows = subjects.flatMap { subject ->
            NotificationReason.all.flatMap { reason ->
                val item = mention.copy(reason = reason, subject = subject)
                listOf(Fixed.ALICE, Fixed.BOB).flatMap {
                    listOf(InboxTexts.spoken(item, it, Fixed.NOW, TimeZone.UTC), InboxTexts.line(item, it, Fixed.NOW, TimeZone.UTC))
                }
            }
        }
        val placed =
            (InboxSamples.texts +
                    InboxSamples.people +
                    InboxSamples.people.map { it.copy(people = it.people?.copy(count = 5)) } +
                    liked(1).copy(subject = NotificationSubject.Unknown(JsonObject(emptyMap()))) +
                    liked(5).copy(subject = NotificationSubject.Unknown(JsonObject(emptyMap()))) +
                    inReport.on((inReport.subject as NotificationSubject.Report).copy(placeName = null)) +
                    inBio.on(inDiscussion.subject) +
                    inBio.on(NotificationSubject.Club(Did("did:plc:lonepeak"), clubName = "Lone Peak Riders")))
                .flatMap {
                    listOf(
                        InboxTexts.spoken(it, Fixed.ALICE, Fixed.NOW, TimeZone.UTC),
                        InboxTexts.line(it, Fixed.ALICE, Fixed.NOW, TimeZone.UTC),
                    )
                }
        val leads = listOf(0 to 0, 3 to 2).map { (waiting, new) -> InboxTexts.lead(waiting, new, moreNew = false) }
        val texts =
            rows +
                placed +
                leads.flatMap { lead -> lead.figures.map { it.label } + lead.spoken } +
                listOf(
                    InboxTexts.title,
                    InboxTexts.comments,
                    InboxTexts.noComments,
                    InboxTexts.showAll(8),
                    InboxCountTexts.number(100, true),
                )
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
