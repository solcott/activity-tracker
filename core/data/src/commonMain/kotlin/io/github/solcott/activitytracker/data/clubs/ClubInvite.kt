package io.github.solcott.activitytracker.data.clubs

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/**
 * A pending invite in the athlete's `org.atgrp.inbox` (clubs/club-invites): the [club] that wrote it as the AppView serves it, the invite's
 * [uri] (which `requestJoin` cites) and [rkey], what it says and when it lapses.
 */
@Immutable
data class ClubInvite(
    val club: ClubViewBasic,
    val uri: String,
    val rkey: String,
    val message: String?,
    val expiresAt: Instant?,
)

/**
 * The athlete's club invites as the Inbox lists them (graph/people-inbox, clubs/club-invites): [pending] ones they haven't answered, and
 * [declined] ones still in their inbox, which they can still accept until the club revokes them or they lapse.
 */
@Immutable data class ClubInvites(val pending: List<ClubInvite> = emptyList(), val declined: List<ClubInvite> = emptyList())

/**
 * An invite this account sent as a club (clubs/club-invites), kept so an owner, admin or moderator can see it and revoke it: the host lists
 * no club's records across the inboxes it wrote to, so this device remembers what it sent.
 */
@Immutable @Serializable data class SentClubInvite(val invitee: ProfileViewBasic, val rkey: String, val sentAt: Instant)

/** [invitee] has no `org.atgrp.inbox` yet, so they need to open Clubs in the app before a club can invite them. */
class ClubInboxMissingException(val invitee: Did) : Exception("$invitee has no club inbox")

/** A pending request to join a club, read live from its host (clubs/club-membership), with who asked as the AppView names them. */
@Immutable data class ClubJoinRequest(val requester: ProfileViewBasic, val message: String?, val createdAt: Instant)

/** A hand-over the club refused before it began: the caller is its last owner and would leave, or it already has three owners. */
class ClubHandOverRefusedException(message: String) : Exception(message)
