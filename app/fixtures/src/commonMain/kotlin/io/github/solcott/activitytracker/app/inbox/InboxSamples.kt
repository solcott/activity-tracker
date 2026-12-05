package io.github.solcott.activitytracker.app.inbox

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.fakeClub
import io.github.solcott.activitytracker.app.club.fakeClubInvite
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.invites.fakeInvite
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

// The Inbox (graph/people-inbox): Alice, who approves followers, with two requests, one invite and one club invite waiting.

private fun ProfileViewBasic.asRequester() = copy(viewer = ProfileViewerState(following = viewer?.following))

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

    private val loaded =
        InboxState(
            ContentStates.loaded(requests),
            ContentStates.loaded(invites),
            ContentStates.loaded(clubInvites),
            ContentStates.loaded(clubReports),
            approvesFollowers = true,
            viewer = Fixed.ALICE,
        )

    private fun sections(
        requests: ContentState<InboxRequests>,
        invites: ContentState<InboxInvites>,
        clubs: ContentState<InboxClubInvites>,
        approvesFollowers: Boolean = false,
        reports: ContentState<ImmutableList<ClubReportsWaiting>> = ContentStates.loaded(persistentListOf()),
    ) = InboxState(requests, invites, clubs, reports, approvesFollowers = approvesFollowers)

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
                    ),
                SampleKind.FAILED to
                    sections(
                        ContentStates.failed(InboxRequests()),
                        ContentStates.failed(InboxInvites()),
                        ContentStates.failed(InboxClubInvites()),
                        reports = ContentStates.failed(persistentListOf()),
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
                    ),
                SampleKind.REFRESH_FAILED to
                    loaded.copy(
                        requests = ContentStates.refreshFailed(requests),
                        invites = ContentStates.refreshFailed(invites),
                        clubInvites = ContentStates.refreshFailed(clubInvites),
                        clubReports = ContentStates.refreshFailed(clubReports),
                    ),
            )

    /**
     * What [all] doesn't show: invites only, for an athlete who doesn't approve followers; nothing waiting with an open policy; the invites
     * failing while the requests load; a session that must sign in again to decline; and Carol's approval being written with the last
     * answer failed.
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
                "clubReportsFailed" to loaded.copy(clubReports = ContentStates.failed(persistentListOf())),
                "clubAnswerFailed" to loaded.copy(error = UiError(UiError.Kind.AnswerClubInvite, DataError.Network)),
            )
}
