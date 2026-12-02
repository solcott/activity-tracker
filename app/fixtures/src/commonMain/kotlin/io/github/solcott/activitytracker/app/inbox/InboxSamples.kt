package io.github.solcott.activitytracker.app.inbox

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.People
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.invites.fakeInvite
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

// The Inbox (graph/people-inbox): Alice, who approves followers, with two requests and one invite waiting.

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

    private val loaded =
        InboxState(ContentStates.loaded(requests), ContentStates.loaded(invites), approvesFollowers = true, viewer = Fixed.ALICE)

    /** The content-loading states, both sections loading, failing and loading again together. */
    val all: Map<String, InboxState>
        get() =
            mapOf(
                SampleKind.LOADING to InboxState(ContentStates.loading(InboxRequests()), ContentStates.loading(InboxInvites())),
                SampleKind.FAILED to InboxState(ContentStates.failed(InboxRequests()), ContentStates.failed(InboxInvites())),
                SampleKind.EMPTY to
                    InboxState(ContentStates.loaded(InboxRequests()), ContentStates.loaded(InboxInvites()), approvesFollowers = true),
                SampleKind.LOADED to loaded,
                SampleKind.REFRESHING to
                    loaded.copy(requests = ContentStates.refreshing(requests), invites = ContentStates.refreshing(invites)),
                SampleKind.REFRESH_FAILED to
                    loaded.copy(requests = ContentStates.refreshFailed(requests), invites = ContentStates.refreshFailed(invites)),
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
                        viewer = Fixed.ALICE,
                    ),
                "nothingWaiting" to InboxState(ContentStates.loaded(InboxRequests()), ContentStates.loaded(InboxInvites())),
                "invitesFailed" to loaded.copy(invites = ContentStates.failed(InboxInvites())),
                "needsSignIn" to loaded.copy(needsSignIn = true),
                "answering" to
                    loaded.copy(
                        answeringRequests = persistentSetOf(People.follower.did),
                        error = UiError(UiError.Kind.AnswerFollowRequest, DataError.Network),
                    ),
            )
}
