package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakeDiveSite
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.interactions.CommentThread
import io.github.solcott.activitytracker.app.interactions.CommentsPaging
import io.github.solcott.activitytracker.app.interactions.CommentsState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atproto.LabelValue
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// Club discussions (clubs/club-discussions): Lone Peak Riders' threads, the New thread sheet and a thread's page.

/** A thread in Lone Peak Riders as `club.getThreads` lists it, last moved [ago] before [Fixed.NOW]. */
@Suppress("LongParameterList")
fun fakeClubThread(
    rkey: String = "3kthread1",
    author: Did = Fixed.ALICE,
    title: String = "Saturday dawn patrol?",
    text: String? = "Meeting at the Corner Canyon trailhead at 6:30. Lights for the first half hour.",
    ago: Duration = 25.minutes,
    replies: Long = 3,
    likes: Long = 2,
    pin: String? = null,
    images: List<ActivityMediaView.Image>? = null,
    embed: ClubThreadEmbedView? = null,
    club: String = "did:plc:lonepeak",
): ClubThreadView =
    ClubThreadView(
        uri = Fixed.uri(author, Nsid.CLUB_THREAD, rkey),
        cid = Fixed.cid(rkey),
        club = Did(club),
        author = fakeProfileBasic(author),
        title = title,
        createdAt = Fixed.NOW - ago - 1.hours,
        indexedAt = Fixed.NOW - ago - 1.hours,
        lastActivity = Fixed.NOW - ago,
        text = text,
        images = images,
        embed = embed,
        replyCount = replies,
        likeCount = likes,
        pin = pin,
    )

object ClubDiscussionSamples {
    private const val CLUB = "did:plc:lonepeak"

    /** An announcement, a pinned thread, then threads by last activity: what a member sees on opening Discussions. */
    val threads: ImmutableList<ClubThreadView>
        get() =
            persistentListOf(
                fakeClubThread(
                    "3kkit",
                    Fixed.ALICE,
                    "Club kit order closes Friday",
                    "Jerseys and bibs, sizes on the sheet pinned in the chat. Last orders by Friday at noon.",
                    ago = 3.days,
                    replies = 6,
                    pin = ClubPinKind.ANNOUNCEMENT,
                ),
                fakeClubThread(
                    "3kroutes",
                    Fixed.BOB,
                    "Trail etiquette on Ghost Falls",
                    "Uphill riders have the right of way. Say hi to the hikers.",
                    ago = 5.days,
                    replies = 1,
                    pin = ClubPinKind.PIN,
                ),
                fakeClubThread("3kdawn", Fixed.ALICE, ago = 25.minutes, replies = 3),
                fakeClubThread(
                    "3ktires",
                    Fixed.CAROL,
                    "Tire pressure for the loose stuff",
                    "What are people running on the Clark's descent this month? I keep washing out on the second switchback.",
                    ago = 1.days,
                    replies = 12,
                ),
                fakeClubThread("3kbikes", Fixed.BOB, "Lost a bottle on Rush", text = null, ago = 2.days, replies = 0),
            )

    private val club = fakeClubView()

    @Suppress("LongParameterList") // Each sample sets only what it shows.
    private fun onDiscussions(
        threads: PagedState<ClubThreadView, Unit> = PagedStates.loaded(this.threads, Unit),
        club: ClubView = this.club,
        discussionsOn: Boolean? = true,
        newThreads: ImmutableList<String> = persistentListOf(this.threads[2].uri.value),
        turnOnNeedsClubSignIn: Boolean = false,
        compose: ClubThreadDraft? = null,
        tab: ClubTab = ClubTab.Discussions,
        unread: Int = 0,
    ) =
        ClubState(
            CLUB,
            ContentStates.loaded(club),
            ClubSamples.members,
            chosenTab = tab,
            viewerDid = Fixed.ALICE.value,
            shownHere = true,
            threads = threads,
            discussionsOn = discussionsOn,
            unread = unread,
            newThreads = newThreads,
            turnOnNeedsClubSignIn = turnOnNeedsClubSignIn,
            compose = compose,
        )

    /** A member on Discussions, with the threads in each loading state. */
    val discussions: Map<String, ClubState>
        get() =
            pagedSamples(threads, Unit) { onDiscussions(threads = it) }
                .let { samples ->
                    // This week stays over every member view but About (D1).
                    samples + (SampleKind.LOADED to samples.getValue(SampleKind.LOADED).copy(week = ClubSamples.thisWeek))
                }

    private val ride =
        fakeActivity(
            rkey = "3kshare",
            record = fakeActivityRecord(title = "Ghost Falls dawn loop", sport = Sport.RIDE, startedAt = Fixed.NOW - 1.days),
        )

    private val shareRide = ClubThreadEmbedChoice.Activity(ride)

    /** Every kind the sheet can share: Alice's recent ride, two segments she starred and the site of her last dive. */
    private val shareChoices: ImmutableList<ClubThreadEmbedChoice> =
        persistentListOf(
            shareRide,
            ClubThreadEmbedChoice.Segment(fakeSegment("3kghost", record = fakeSegmentRecord(name = "Ghost Falls climb"))),
            ClubThreadEmbedChoice.Segment(
                fakeSegment("3kclark", record = fakeSegmentRecord(name = "Clark's Trail", sport = SegmentSportGroup.RUN)),
            ),
            ClubThreadEmbedChoice.DiveSite(fakeDiveSite("3kbluehole")),
        )

    /** The New thread sheet as Alice writes a thread, sharing [embed] (her ride) from her recent ride, starred segments and dive site. */
    fun draft(
        title: String = "Saturday dawn patrol?",
        text: String = "Meeting at the trailhead at 6:30.",
        error: UiError? = null,
        posting: Boolean = false,
        embed: ClubThreadEmbedChoice? = shareRide,
    ): ClubThreadDraft =
        ClubThreadDraft(
            title = textFieldStateOf(title),
            text = textFieldStateOf(text),
            titleLength = title.length,
            textLength = text.length,
            embedChoices = shareChoices,
            embed = embed,
            posting = posting,
            error = error,
        )

    /**
     * What [discussions] doesn't show: a member of a club without discussions, its owner offered Turn on (and asked to sign in as the club
     * again), the count on the control from Feed, and the New thread sheet: written sharing a ride (its picker grouping recent activities,
     * starred segments and dive sites) or a starred segment, with nothing to share, with a title over its limit, and refused for a session
     * from before discussions.
     */
    val variants: Map<String, ClubState>
        get() =
            mapOf(
                "off" to onDiscussions(club = fakeClubView(fakeClub(roles = listOf(ClubRole.MEMBER))), discussionsOn = false),
                "turnOn" to onDiscussions(discussionsOn = false),
                // Clubs/club-moderation: a taken-down thread's placeholder and a hidden one's collapse in the list.
                "moderated" to
                    onDiscussions(threads = PagedStates.loaded(ClubThreadSamples.moderatedThreads, Unit), newThreads = persistentListOf()),
                "turnOnSignIn" to onDiscussions(discussionsOn = false, turnOnNeedsClubSignIn = true),
                "unreadOnFeed" to onDiscussions(tab = ClubTab.Feed, unread = 2, newThreads = persistentListOf()),
                "compose" to onDiscussions(compose = draft()),
                "composeShareSegment" to onDiscussions(compose = draft(embed = shareChoices[1])),
                "composeNothingToShare" to onDiscussions(compose = draft(embed = null).copy(embedChoices = persistentListOf())),
                "composeTooLong" to onDiscussions(compose = draft(title = "Saturday dawn patrol ".repeat(6).trim(), text = "")),
                "composeRefused" to onDiscussions(compose = draft(error = UiError(UiError.Kind.SignInAgain))),
            )
}

object ClubThreadSamples {
    private const val CLUB = "did:plc:lonepeak"

    private val bobs =
        fakeComment("3kt1", fakeProfileBasic(Fixed.BOB), "I'm in. Bringing the spare light.", createdAt = Fixed.NOW - 20.minutes)
    private val carols = fakeComment("3kt2", fakeProfileBasic(Fixed.CAROL), "Same here.", createdAt = Fixed.NOW - 10.minutes)

    private val photo =
        ActivityMediaView.Image(
            "https://example.com/club/lonepeak/thread/photo1.webp",
            alt = "The trailhead at dawn",
            aspectRatio = AspectRatio(4, height = 3),
        )

    /** Alice's thread with a photo and her ride, as Bob (a member) sees it. */
    val thread: ClubThreadView
        get() =
            fakeClubThread(
                "3kdawn",
                images = listOf(photo),
                embed =
                    ClubThreadEmbedView.Activity(
                        fakeActivity(
                            rkey = "3kshare",
                            record =
                                fakeActivityRecord(title = "Ghost Falls dawn loop", sport = Sport.RIDE, startedAt = Fixed.NOW - 1.days),
                        ),
                    ),
            )

    private fun comments(thread: ClubThreadView, viewer: Did, readOnly: Boolean) =
        CommentsState(
            paging =
                CommentsPaging(
                    items = persistentListOf(CommentThread(bobs.uri, bobs, persistentListOf(carols))),
                    refresh = LoadStatus.Idle,
                    hasAnswer = true,
                    endReached = true,
                ),
            sent = persistentListOf(),
            draft = textFieldStateOf(),
            replyingTo = null,
            viewerDid = viewer,
            author = thread.author,
            isOwn = false,
            count = thread.replyCount,
            readOnly = readOnly,
        )

    @Suppress("LongParameterList") // Each sample sets only what it shows.
    fun page(
        thread: ClubThreadView = this.thread,
        viewer: Did = Fixed.BOB,
        canInteract: Boolean = true,
        canPin: Boolean = false,
        confirmDelete: Boolean = false,
        error: UiError? = null,
        pinNeedsClubSignIn: Boolean = false,
        // The thread's author runs the club, so the post card's person line carries Owner.
        authorRole: AppText? = AppText.named("club_role_owner"),
    ): ClubThreadPage =
        ClubThreadPage(
            thread = thread,
            comments = comments(thread, viewer, readOnly = !canInteract),
            viewerDid = viewer,
            clubName = "Lone Peak Riders",
            canInteract = canInteract,
            canPin = canPin,
            confirmDelete = confirmDelete,
            error = error,
            pinNeedsClubSignIn = pinNeedsClubSignIn,
            authorRole = authorRole,
        )

    private val sidePane = PagedStates.loaded(ClubDiscussionSamples.threads, Unit)

    /** Dave's thread the club took down under No selling, and one it hid (clubs/club-moderation). */
    private val takenDown: ClubThreadView
        get() =
            fakeClubThread("3ksell", Did("did:plc:dave"), "Selling my Stumpjumper, DM me", "Barely ridden, best offer.", replies = 2)
                .copy(labels = listOf(LabelView(Did(CLUB), value = LabelValue.TAKEDOWN)))

    private val hidden: ClubThreadView
        get() =
            fakeClubThread("3krant", Did("did:plc:dave"), "Who keeps leaving gates open", replies = 4)
                .copy(labels = listOf(LabelView(Did(CLUB), value = LabelValue.HIDE)))

    /** Dave's notice on [takenDown]: the reason most reporters gave and the rule the moderator named, as the club's label says them. */
    private val takenDownNotice = ModerationNotice(LabelValue.TAKEDOWN, rule = "No selling", reasonType = ModReasonType.VIOLATION)

    /** The moderated threads as the list shows them: a placeholder, then a collapse, among the rest. */
    val moderatedThreads: ImmutableList<ClubThreadView>
        get() = persistentListOf(ClubDiscussionSamples.threads[2], takenDown, hidden, ClubDiscussionSamples.threads[3])

    val all: Map<String, ClubThreadState>
        get() = contentSamples<ClubThreadPage?, ClubThreadState>(null, page()) { ClubThreadState(CLUB, it, threads = sidePane) }

    /**
     * What [all] doesn't show: the author's own thread (Delete), an owner's menu on an announcement with a segment, a reader who isn't a
     * member, an embed the viewer may not see, Delete waiting to be confirmed, a pin waiting on signing in as the club, and a thread that's
     * gone.
     */
    val variants: Map<String, ClubThreadState>
        get() {
            fun loaded(page: ClubThreadPage) = ClubThreadState(CLUB, ContentStates.loaded(page), threads = sidePane)
            return mapOf(
                "own" to loaded(page(viewer = Fixed.ALICE)),
                "announcement" to
                    loaded(
                        page(
                            thread =
                                fakeClubThread(
                                    "3kkit",
                                    title = "Club kit order closes Friday",
                                    pin = ClubPinKind.ANNOUNCEMENT,
                                    embed = ClubThreadEmbedView.Segment(fakeSegmentBasic()),
                                ),
                            viewer = Fixed.ALICE,
                            canPin = true,
                        ),
                    ),
                "reader" to loaded(page(canInteract = false)),
                "unavailable" to loaded(page(thread = fakeClubThread(embed = ClubThreadEmbedView.Unavailable()))),
                "confirmDelete" to loaded(page(viewer = Fixed.ALICE, confirmDelete = true)),
                "pinSignIn" to loaded(page(viewer = Fixed.ALICE, canPin = true, pinNeedsClubSignIn = true)),
                "notFound" to ClubThreadState(CLUB, ContentStates.failed(null), notFound = true, threads = sidePane),
                // Clubs/club-moderation: Dave's own taken-down thread with its notice, appealing, appealed, and back after the club
                // reversed it; a member's view of a hidden thread, collapsed and opened.
                "takenDownOwn" to loaded(page(thread = takenDown, viewer = Did("did:plc:dave")).copy(notice = takenDownNotice)),
                "appealSheet" to
                    loaded(
                        page(thread = takenDown, viewer = Did("did:plc:dave")).copy(notice = takenDownNotice, appealing = true),
                    ),
                "appealed" to
                    loaded(
                        page(thread = takenDown, viewer = Did("did:plc:dave"))
                            .copy(notice = takenDownNotice.copy(appeal = AppealState.Waiting)),
                    ),
                "reversedOwn" to
                    loaded(
                        page(thread = takenDown.copy(labels = null), viewer = Did("did:plc:dave"))
                            .copy(notice = ModerationNotice(LabelValue.TAKEDOWN, appeal = AppealState.Reversed)),
                    ),
                "hiddenOwn" to loaded(page(thread = hidden, viewer = Did("did:plc:dave")).copy(notice = ModerationNotice(LabelValue.HIDE))),
                "hidden" to loaded(page(thread = hidden)),
                "hiddenShown" to loaded(page(thread = hidden).copy(revealed = true)),
                "takenDown" to loaded(page(thread = takenDown.copy(title = "", text = null))),
            )
        }
}
