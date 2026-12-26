package io.github.solcott.activitytracker.app.inbox

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.fakeClub
import io.github.solcott.activitytracker.app.club.fakeClubEvent
import io.github.solcott.activitytracker.app.club.fakeClubInvite
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.invites.fakeInvite
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.inbox.InboxHead
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.MentioningText
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationPeople
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

// The Inbox (graph/people-inbox): Alice, who approves followers, with two requests, one invite and one club invite waiting.

private fun ProfileViewBasic.asRequester() = copy(viewer = ProfileViewerState(following = viewer?.following))

/** How Carol names Alice. */
private const val MENTION = "@Alice"

object InboxSamples {
    /** Carol and Fay want to follow Alice; Dave's request she declined. */
    val requests =
        InboxRequests(
            // Asking, so not yet following: no relationship, as the AppView serves a pending requester.
            pending = persistentListOf(People.follower.asRequester(), People.stranger.asRequester()),
            declined = persistentListOf(People.followed.asRequester()),
        )

    /** Bob added Alice to his ride; she declined Carol's run. */
    val invites =
        InboxInvites(
            pending = persistentListOf(fakeInvite(inviter = People.mutual.did).copy(inviter = People.mutual)),
            declined = persistentListOf(fakeInvite(Fixed.CAROL, "3kcride000001", title = null)),
        )

    /** Lone Peak invited Alice with a message; she declined Draper Dirt's invite, which said nothing and doesn't expire. */
    val clubInvites =
        InboxClubInvites(
            pending = persistentListOf(fakeClubInvite(ClubsHomeSamples.nearby[1])),
            declined =
                persistentListOf(
                    fakeClubInvite(
                        fakeClub("did:plc:dirt", "Draper Dirt", roles = null, joinPolicy = JoinPolicy.INVITE),
                        message = null,
                        expires = false,
                    ),
                ),
        )

    /** Lone Peak Riders, which Alice moderates, has three reports waiting (clubs/club-moderation). */
    val clubReports: ImmutableList<ClubReportsWaiting> =
        persistentListOf(ClubReportsWaiting(Did("did:plc:lonepeak"), 3, fakeClub(roles = listOf(ClubRole.MODERATOR, ClubRole.MEMBER))))

    /** Alice's own ride, where Bob and Carol comment. */
    private val ridgeLoop = Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3kridge")

    private fun said(reason: String, comment: CommentView, on: NotificationSubject, isNew: Boolean = false) =
        NotificationItem(reason, comment = comment, subject = on, at = comment.createdAt, isNew = true.takeIf { isNew })

    /**
     * What was said to Alice: Carol mentioned her on Dave's ride and Bob answered her on it, both new; Carol commented on her own ride
     * yesterday, and Bob answered her in Lone Peak's discussion.
     */
    val comments: ImmutableList<NotificationItem> = run {
        val daves =
            NotificationSubject.Activity(
                Fixed.uri(People.DAVE, Nsid.FEED_ACTIVITY, "3kdusk"),
                author = fakeProfileBasic(People.DAVE),
                sport = Sport.RIDE,
                title = "Dusk loop",
            )
        val mine = NotificationSubject.Activity(ridgeLoop, author = fakeProfileBasic(Fixed.ALICE), sport = Sport.RIDE, title = "Ridge loop")
        val discussion =
            NotificationSubject.Discussion(
                Fixed.uri(Fixed.CAROL, Nsid.CLUB_THREAD, "3ksaturday"),
                club = Did("did:plc:lonepeak"),
                clubName = "Lone Peak Riders",
                title = "Saturday's route",
            )
        val text = "You should see the new berms up top, $MENTION. Bring the big tires, the last mile is still soft from the rain."
        val start = text.indexOf(MENTION)
        val facets = MentionText(text).withMention(start, start + MENTION.length, MENTION, target = Fixed.ALICE.value).facets()
        persistentListOf(
            said(
                NotificationReason.MENTION,
                fakeComment("3ki1", fakeProfileBasic(Fixed.CAROL), text, Fixed.NOW - 20.minutes).copy(facets = facets),
                daves,
                isNew = true,
            ),
            said(
                NotificationReason.REPLY,
                fakeComment("3ki2", fakeProfileBasic(Fixed.BOB), "Count me in.", Fixed.NOW - 2.hours),
                daves,
                isNew = true,
            ),
            said(NotificationReason.COMMENT, fakeComment("3ki3", fakeProfileBasic(Fixed.CAROL), "Brutal climb up the ridge."), mine),
            said(NotificationReason.REPLY, fakeComment("3ki4", fakeProfileBasic(Fixed.BOB), "Eight works for me."), discussion),
        )
    }

    /** [text], which names Alice, by [author], placed [ago]. */
    private fun mentioned(author: Did, text: String, on: NotificationSubject, ago: Duration, isNew: Boolean = false): NotificationItem {
        val start = text.indexOf(MENTION)
        val written = MentionText(text).withMention(start, start + MENTION.length, MENTION, target = Fixed.ALICE.value)
        return NotificationItem(
            NotificationReason.MENTION,
            subject = on,
            at = Fixed.NOW - ago,
            isNew = true.takeIf { isNew },
            text = MentioningText(fakeProfileBasic(author), text = text, facets = written.facets()),
        )
    }

    /**
     * The texts besides comments that name Alice: the description of Carol's lap, new; Dave's post; Bob's report on Wiggly Woods, whose
     * words start before her name; and Carol's bio.
     */
    val texts: ImmutableList<NotificationItem> = run {
        val lap =
            NotificationSubject.Activity(
                Fixed.uri(Fixed.CAROL, Nsid.FEED_ACTIVITY, "3klap"),
                author = fakeProfileBasic(Fixed.CAROL),
                sport = Sport.RIDE,
                title = "Tuesday lap",
            )
        val post = NotificationSubject.Post(Fixed.uri(People.DAVE, Nsid.FEED_POST, "3kpost"), author = fakeProfileBasic(People.DAVE))
        val report =
            NotificationSubject.Report(
                Fixed.uri(Fixed.BOB, Nsid.FEED_TRAIL_REPORT, "3kreport"),
                place = Fixed.uri(Fixed.CAROL, Nsid.FEED_SEGMENT, "3kwiggly"),
                placeName = "Wiggly Woods",
            )
        persistentListOf(
            mentioned(Fixed.CAROL, "Three laps with $MENTION before the storm rolled in.", lap, 40.minutes, isNew = true),
            mentioned(People.DAVE, "$MENTION is why I own a gravel bike now.", post, 5.hours),
            mentioned(
                Fixed.BOB,
                "Big tree down just past the second bridge, easy to walk round. Thanks $MENTION for clearing the other one last week.",
                report,
                26.hours,
            ),
            mentioned(
                Fixed.CAROL,
                "Rides with $MENTION, mostly uphill.",
                NotificationSubject.Profile(fakeProfileBasic(Fixed.CAROL)),
                9.days,
            ),
        )
    }

    /**
     * What a club's words say of Alice: Bob's thread with a long title, new, Carol's answer to her there, and Lone Peak's own description,
     * which it wrote itself.
     */
    val clubs: ImmutableList<NotificationItem> = run {
        val thread =
            NotificationSubject.Discussion(
                Fixed.uri(Fixed.BOB, Nsid.CLUB_THREAD, "3kgates"),
                club = Did("did:plc:lonepeak"),
                clubName = "Lone Peak Riders",
                title = "Who has the code for the upper gate this Saturday morning?",
            )
        val lonePeak =
            ProfileViewBasic(Did("did:plc:lonepeak"), handle = Handle("lonepeak.clubs.example.com"), displayName = "Lone Peak Riders")
        persistentListOf(
            mentioned(Fixed.BOB, "I think $MENTION had it last.", thread, 50.minutes, isNew = true),
            said(NotificationReason.REPLY, fakeComment("3ki5", fakeProfileBasic(Fixed.CAROL), "It's on the back of the map."), thread),
            mentioned(
                    lonePeak.did,
                    "Dawn rides, Tuesdays and Saturdays. Ask $MENTION about the loaner bikes.",
                    NotificationSubject.Club(lonePeak.did, clubName = "Lone Peak Riders"),
                    3.days,
                )
                .let { it.copy(text = it.text?.copy(author = lonePeak)) },
        )
    }

    /** [count] people did what [reason] says to [on], [latest] last, [ago]. */
    @Suppress("LongParameterList") // One per part of the item.
    private fun done(
        reason: String,
        latest: ProfileViewBasic,
        on: NotificationSubject,
        ago: Duration,
        count: Int = 1,
        comment: CommentView? = null,
    ) =
        NotificationItem(
            reason,
            subject = on,
            at = Fixed.NOW - ago,
            comment = comment,
            isNew = true.takeIf { ago < 3.hours },
            people = NotificationPeople(accounts = listOf(latest), count = count),
        )

    /**
     * What others did (graph/inbox-reactions): Bob and six others liked Alice's ride and Fay followed her, both new; Fay liked her comment
     * on Dave's ride and Carol her thread, Erin and one other reposted her post, Dave quoted it, Gus approved her and Carol joined her
     * ride.
     */
    val people: ImmutableList<NotificationItem> = run {
        val mine = NotificationSubject.Activity(ridgeLoop, author = fakeProfileBasic(Fixed.ALICE), sport = Sport.RIDE, title = "Ridge loop")
        val post = NotificationSubject.Post(Fixed.uri(Fixed.ALICE, Nsid.FEED_POST, "3kmine"), author = fakeProfileBasic(Fixed.ALICE))
        val daves =
            NotificationSubject.Activity(
                Fixed.uri(People.DAVE, Nsid.FEED_ACTIVITY, "3kdusk"),
                author = fakeProfileBasic(People.DAVE),
                sport = Sport.RIDE,
                title = "Dusk loop",
            )
        val thread =
            NotificationSubject.Discussion(
                Fixed.uri(Fixed.ALICE, Nsid.CLUB_THREAD, "3kpumps"),
                club = Did("did:plc:lonepeak"),
                clubName = "Lone Peak Riders",
                title = "Spare pumps",
            )
        val fay = fakeProfileBasic(People.FAY)
        val gus = fakeProfileBasic(People.GUS)
        persistentListOf(
            done(NotificationReason.LIKE, fakeProfileBasic(Fixed.BOB), mine, 5.minutes, count = 7),
            done(NotificationReason.FOLLOW, fay, NotificationSubject.Profile(fay), 40.minutes),
            done(
                NotificationReason.LIKE,
                fay,
                daves,
                4.hours,
                comment = fakeComment("3ki6", fakeProfileBasic(Fixed.ALICE), "That last climb is a proper wall.", Fixed.NOW - 2.days),
            ),
            done(NotificationReason.REPOST, fakeProfileBasic(People.ERIN), post, 6.hours, count = 2),
            NotificationItem(
                NotificationReason.QUOTE,
                subject =
                    NotificationSubject.Post(Fixed.uri(People.DAVE, Nsid.FEED_POST, "3kquote"), author = fakeProfileBasic(People.DAVE)),
                at = Fixed.NOW - 9.hours,
                text = MentioningText(fakeProfileBasic(People.DAVE), text = "This is the line to ride."),
            ),
            done(NotificationReason.LIKE, fakeProfileBasic(Fixed.CAROL), thread, 26.hours),
            done(NotificationReason.APPROVAL, gus, NotificationSubject.Profile(gus), 2.days),
            done(NotificationReason.JOIN, fakeProfileBasic(Fixed.CAROL), mine, 3.days),
        )
    }

    /** [change] to a Lone Peak event, learned of [ago]: "Saturday dawn patrol", or whatever [event] names. */
    private fun told(change: String, event: ClubEventView, ago: Duration, moreDates: Int? = null) =
        ClubEventUpdate(
            change,
            uri = event.uri,
            club = event.club,
            clubName = "Lone Peak Riders",
            name = event.name,
            startsAt = event.startsAt,
            endsAt = event.endsAt,
            timeZone = event.timeZone,
            at = Fixed.NOW - ago,
            moreDates = moreDates,
            isNew = true.takeIf { ago < 3.hours },
        )

    /**
     * What Alice's clubs tell her (clubs/club-updates): Alta Skinners approved her request; Lone Peak cancelled the Tuesday ride and four
     * more of its dates, new, and moved Saturday's dawn patrol, which she has seen.
     */
    val yourClubs =
        InboxClubs(
            approved = persistentListOf(fakeClub("did:plc:alta", "Alta Skinners", roles = null, joinPolicy = JoinPolicy.APPROVAL)),
            updates =
                persistentListOf(
                    told(ClubEventChange.CANCELLED, ClubEventSamples.tuesday, 25.minutes, moreDates = 4),
                    told(ClubEventChange.TIME, ClubEventSamples.dawnPatrol, 20.hours),
                ),
        )

    /** More than the section shows at once, a place at a ride two weeks off and kept in another zone first of its rows. */
    private val manyClubUpdates =
        yourClubs.copy(
            updates =
                (listOf(
                        told(
                            ClubEventChange.OFF_WAITLIST,
                            fakeClubEvent(
                                rkey = "3kevent9",
                                name = "Moab weekend, the long way round by Dead Horse Point",
                                startsAt = Fixed.NOW + 14.days,
                                timeZone = "America/New_York",
                            ),
                            5.minutes,
                        ),
                    ) + yourClubs.updates)
                    .toImmutableList(),
        )

    /** How far Alice had read as the page opened. */
    private val head = InboxHead(seenAt = Fixed.NOW - 3.hours)

    private val noComments = PagedStates.end<NotificationItem, InboxHead>(emptyList(), head)

    /** Eight people asking to follow Alice. */
    private val manyRequests =
        InboxRequests(pending = List(8) { fakeProfileBasic(Did("did:plc:asks$it"), "asks$it.test", "Rider ${it + 1}") }.toImmutableList())

    private val loaded =
        InboxState(
            ContentStates.loaded(requests),
            ContentStates.loaded(invites),
            ContentStates.loaded(clubInvites),
            ContentStates.loaded(clubReports),
            comments = PagedStates.end(comments, head),
            new = 2,
            approvesFollowers = true,
            viewer = Fixed.ALICE,
        )

    @Suppress("LongParameterList") // One per section, and whether the athlete approves followers.
    private fun sections(
        requests: ContentState<InboxRequests>,
        invites: ContentState<InboxInvites>,
        clubs: ContentState<InboxClubInvites>,
        approvesFollowers: Boolean = false,
        reports: ContentState<ImmutableList<ClubReportsWaiting>> = ContentStates.loaded(persistentListOf()),
        comments: PagedState<NotificationItem, InboxHead> = noComments,
    ) = InboxState(requests, invites, clubs, reports, comments = comments, approvesFollowers = approvesFollowers)

    /** The content-loading states, both sections loading, failing and loading again together. */
    val all: Map<String, InboxState>
        get() =
            mapOf(
                SampleKind.LOADING to
                    sections(
                        ContentStates.loading(InboxRequests()),
                        ContentStates.loading(InboxInvites()),
                        ContentStates.loading(InboxClubInvites()),
                        reports = ContentStates.loading(persistentListOf()),
                        comments = PagedStates.loading(),
                    ),
                SampleKind.FAILED to
                    sections(
                        ContentStates.failed(InboxRequests()),
                        ContentStates.failed(InboxInvites()),
                        ContentStates.failed(InboxClubInvites()),
                        reports = ContentStates.failed(persistentListOf()),
                        comments = PagedStates.failed(),
                    ),
                SampleKind.EMPTY to
                    sections(
                        ContentStates.loaded(InboxRequests()),
                        ContentStates.loaded(InboxInvites()),
                        ContentStates.loaded(InboxClubInvites()),
                        approvesFollowers = true,
                    ),
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to
                    loaded.copy(
                        requests = ContentStates.refreshing(requests),
                        invites = ContentStates.refreshing(invites),
                        clubInvites = ContentStates.refreshing(clubInvites),
                        clubReports = ContentStates.refreshing(clubReports),
                        comments = PagedStates.refreshing(comments, head),
                    ),
                SampleKind.REFRESH_FAILED to
                    loaded.copy(
                        requests = ContentStates.refreshFailed(requests),
                        invites = ContentStates.refreshFailed(invites),
                        clubInvites = ContentStates.refreshFailed(clubInvites),
                        clubReports = ContentStates.refreshFailed(clubReports),
                        comments = PagedStates.refreshFailed(comments, head),
                    ),
            )

    /**
     * What [all] doesn't show: invites only, for an athlete who doesn't approve followers; nothing waiting with an open policy; the invites
     * failing while the requests load; a session that must sign in again to decline; Carol's approval being written with the last answer
     * failed; only comments, more than are counted; a long section folded; the comments failing; and a session that may not list them.
     */
    val variants: Map<String, InboxState>
        get() =
            mapOf(
                "invitesOnly" to
                    InboxState(
                        ContentStates.loaded(InboxRequests()),
                        ContentStates.loaded(invites.copy(declined = persistentListOf())),
                        ContentStates.loaded(InboxClubInvites()),
                        ContentStates.loaded(persistentListOf()),
                        comments = noComments,
                        viewer = Fixed.ALICE,
                    ),
                "nothingWaiting" to
                    sections(
                        ContentStates.loaded(InboxRequests()),
                        ContentStates.loaded(InboxInvites()),
                        ContentStates.loaded(InboxClubInvites()),
                    ),
                "invitesFailed" to loaded.copy(invites = ContentStates.failed(InboxInvites())),
                "needsSignIn" to loaded.copy(needsSignIn = true),
                "clubNeedsSignIn" to loaded.copy(clubNeedsSignIn = true),
                "answering" to
                    loaded.copy(
                        answeringRequests = persistentSetOf(People.follower.did),
                        error = UiError(UiError.Kind.AnswerFollowRequest, DataError.Network),
                    ),
                // Only what was said, on an account that approves no one: the lead says only what's new.
                "onlyNew" to
                    sections(
                            ContentStates.loaded(InboxRequests()),
                            ContentStates.loaded(InboxInvites()),
                            ContentStates.loaded(InboxClubInvites()),
                            comments = PagedStates.loadingMore(comments, head),
                        )
                        .copy(new = 100, moreNew = true, viewer = Fixed.ALICE),
                // Named in a description, a post, a report and a bio, as well as in a comment.
                "texts" to
                    sections(
                            ContentStates.loaded(InboxRequests()),
                            ContentStates.loaded(InboxInvites()),
                            ContentStates.loaded(InboxClubInvites()),
                            comments = PagedStates.end(texts + comments.take(1), head),
                        )
                        .copy(new = 2, viewer = Fixed.ALICE),
                "folded" to loaded.copy(requests = ContentStates.loaded(manyRequests)),
                "commentsFailed" to loaded.copy(comments = PagedStates.failed(), new = 0),
                // Signed in before the Inbox listed comments: the rest as ever, and why there's no more once at the top.
                "olderSession" to loaded.copy(comments = PagedStates.loading(), new = 0, listsComments = false, commentsNeedSignIn = true),
                "clubReportsFailed" to loaded.copy(clubReports = ContentStates.failed(persistentListOf())),
                "clubAnswerFailed" to loaded.copy(error = UiError(UiError.Kind.AnswerClubInvite, DataError.Network)),
                // Named in a club's thread and in its description, and answered in the thread.
                "clubs" to
                    sections(
                            ContentStates.loaded(InboxRequests()),
                            ContentStates.loaded(InboxInvites()),
                            ContentStates.loaded(InboxClubInvites()),
                            comments = PagedStates.end(clubs, head),
                        )
                        .copy(new = 1, viewer = Fixed.ALICE),
                // What others did: a new follower counts as new, and the new likes only carry the dot.
                "people" to
                    sections(
                            ContentStates.loaded(InboxRequests()),
                            ContentStates.loaded(InboxInvites()),
                            ContentStates.loaded(InboxClubInvites()),
                            comments = PagedStates.end(people, head),
                        )
                        .copy(new = 1, viewer = Fixed.ALICE),
                "yourClubs" to
                    loaded.copy(
                        requests = ContentStates.loaded(InboxRequests()),
                        invites = ContentStates.loaded(InboxInvites()),
                        clubInvites = ContentStates.loaded(InboxClubInvites()),
                        clubReports = ContentStates.loaded(persistentListOf()),
                        yourClubs = yourClubs,
                        new = 3,
                        approvesFollowers = false,
                    ),
                // Four things from her clubs, folded, and nothing in Latest.
                "yourClubsFolded" to
                    sections(
                            ContentStates.loaded(InboxRequests()),
                            ContentStates.loaded(InboxInvites()),
                            ContentStates.loaded(InboxClubInvites()),
                        )
                        .copy(yourClubs = manyClubUpdates, new = 2, viewer = Fixed.ALICE),
            )
}
