package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.space.OwnSpaces
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.SpacePolicy as GroupPolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

// The policies of the spaces a club creates, and reading and changing who may read them, as the club ([ClubRepository]).

private const val PUBLIC_READ = "publicRead"

/**
 * The club space (design D7), read as meta is: by anyone when [metaPublic], else by every role; owners and admins write its profile, an
 * organization's stewardship application (clubs/trail-stewards) and the club's goals (goals/club-goals).
 */
fun clubSpacePolicy(metaPublic: Boolean): SpacePolicy {
    val write = listOf(CLUB_SPACE_WRITE)
    return policyOf(
        GroupPolicy(
            grants =
                listOf(
                    GroupPolicy.Grant(ClubRole.OWNER, read = true, permissions = write),
                    GroupPolicy.Grant(ClubRole.ADMIN, read = true, permissions = write),
                    GroupPolicy.Grant(ClubRole.MODERATOR, read = true),
                    GroupPolicy.Grant(ClubRole.MEMBER, read = true),
                    GroupPolicy.Grant(ClubRole.APP, read = true),
                ),
            publicRead = metaPublic.takeIf { it },
        ),
    )
}

/**
 * The club's discussion space (clubs/club-discussions): members and moderators read it and write their threads, comments and likes in their
 * own copies; owners and admins too, and write the club's pins as the club; owners, admins and moderators write the club's labels there as
 * the club (clubs/club-moderation); the AppView only reads. Read by anyone when [publicRead], as the members space is.
 */
internal fun discussionSpacePolicy(publicRead: Boolean): SpacePolicy {
    val labels = "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.LABEL_RECORD}"
    val pins = listOf("space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}&collection=${Nsid.LABEL_RECORD}")
    return policyOf(
        GroupPolicy(
            grants =
                listOf(
                    GroupPolicy.Grant(ClubRole.OWNER, read = true, write = true, permissions = pins),
                    GroupPolicy.Grant(ClubRole.ADMIN, read = true, write = true, permissions = pins),
                    GroupPolicy.Grant(ClubRole.MODERATOR, read = true, write = true, permissions = listOf(labels)),
                    GroupPolicy.Grant(ClubRole.MEMBER, read = true, write = true),
                    GroupPolicy.Grant(ClubRole.APP, read = true),
                ),
            publicRead = publicRead.takeIf { it },
        ),
    )
}

/**
 * The club's events space (clubs/club-events): every role reads it and writes its own RSVPs in its own copy; owners, admins and moderators
 * also write events, their details and the club's labels on them as the club (clubs/club-moderation); the AppView only reads. Never read by
 * anyone else: a Public club's events reach non-members only through the AppView.
 */
internal fun eventsSpacePolicy(): SpacePolicy {
    val events =
        listOf(
            "space:${Nsid.SPACE_CLUB_EVENTS}?collection=${Nsid.CALENDAR_EVENT}&collection=${Nsid.CLUB_EVENT_DETAILS}" +
                "&collection=${Nsid.LABEL_RECORD}",
        )
    return policyOf(
        GroupPolicy(
            grants =
                listOf(
                    GroupPolicy.Grant(ClubRole.OWNER, read = true, write = true, permissions = events),
                    GroupPolicy.Grant(ClubRole.ADMIN, read = true, write = true, permissions = events),
                    GroupPolicy.Grant(ClubRole.MODERATOR, read = true, write = true, permissions = events),
                    GroupPolicy.Grant(ClubRole.MEMBER, read = true, write = true),
                    GroupPolicy.Grant(ClubRole.APP, read = true),
                ),
        ),
    )
}

/** What owners and admins write as the club in its club space. */
internal const val CLUB_SPACE_WRITE =
    "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}&collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}&collection=${Nsid.CLUB_GOAL}"

/**
 * An organization club's trails space (segments/trail-updates): anyone may read it; owners, admins and members with the `steward` role
 * write trail updates there as the club; the AppView's app role reads it. No one writes a copy of their own.
 */
internal fun trailsSpacePolicy(): SpacePolicy {
    val updates = listOf("space:${Nsid.SPACE_CLUB_TRAILS}?collection=${Nsid.CLUB_TRAIL_UPDATE}")
    return policyOf(
        GroupPolicy(
            grants =
                listOf(
                    GroupPolicy.Grant(ClubRole.OWNER, read = true, permissions = updates),
                    GroupPolicy.Grant(ClubRole.ADMIN, read = true, permissions = updates),
                    GroupPolicy.Grant(ClubRole.STEWARD, read = true, permissions = updates),
                    GroupPolicy.Grant(ClubRole.APP, read = true),
                ),
            publicRead = true,
        ),
    )
}

/** An `org.atgrp.policy`, carried as a space policy of a type this app doesn't model. */
internal fun policyOf(policy: GroupPolicy): SpacePolicy =
    SpacePolicy.Unknown(
        buildJsonObject {
            put("\$type", "org.atgrp.policy")
            AtJson.encodeToJsonElement(GroupPolicy.serializer(), policy).jsonObject.forEach { (k, v) -> put(k, v) }
        },
    )

/** Sets whether anyone may read [space], keeping the rest of its policy as the host holds it. */
internal suspend fun OwnSpaces.setPublicRead(space: SpaceUri, public: Boolean) {
    updatePolicyKey(space, PUBLIC_READ, JsonPrimitive(true).takeIf { public })
}

/**
 * Gives owners and admins [CLUB_SPACE_WRITE] in the club space [space], keeping the rest of its policy as the host holds it: a club made
 * before stewardship applications has them write its profile alone, and one made before club goals no goals. Changes nothing when they
 * already may.
 */
internal suspend fun OwnSpaces.grantClubSpaceWrite(space: SpaceUri) {
    val json = groupPolicyOf(space)
    val policy = AtJson.decodeFromJsonElement(GroupPolicy.serializer(), JsonObject(json.filterKeys { it != "\$type" }))
    val writers = setOf(ClubRole.OWNER, ClubRole.ADMIN)
    if (policy.grants.filter { it.role in writers }.all { CLUB_SPACE_WRITE in it.permissions.orEmpty() }) return
    // An earlier write CLUB_SPACE_WRITE widens is replaced; every other permission a writer's grant holds stays.
    val grants =
        policy.grants.map { grant ->
            if (grant.role !in writers) grant
            else
                grant.copy(
                    permissions = grant.permissions.orEmpty().filter { it !in EARLIER_WRITES && it != CLUB_SPACE_WRITE } + CLUB_SPACE_WRITE,
                )
        }
    updatePolicyKey(space, GRANTS, AtJson.encodeToJsonElement(ListSerializer(GroupPolicy.Grant.serializer()), grants), json)
}

/** [space]'s group policy as the host holds it. */
private suspend fun OwnSpaces.groupPolicyOf(space: SpaceUri): JsonObject =
    (getSpace(space)?.policy as? SpacePolicy.Unknown)?.json ?: error("$space has no group policy")

/**
 * Sets [key] of [space]'s group policy to [value], or drops it for null, keeping the rest as the host holds it ([current], read if not
 * given).
 */
private suspend fun OwnSpaces.updatePolicyKey(space: SpaceUri, key: String, value: JsonElement?, current: JsonObject? = null) {
    val json = current ?: groupPolicyOf(space)
    val updated = buildJsonObject {
        json.forEach { (k, v) -> if (k != key) put(k, v) }
        if (value != null) put(key, value)
    }
    updateSpace(space, SpacePolicy.Unknown(updated))
}

private const val GRANTS = "grants"

/** What owners and admins wrote in the club space before stewardship applications: the profile alone. */
private const val PROFILE_ONLY_WRITE = "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}"

/** What owners and admins wrote in the club space before club goals: the profile and a stewardship application. */
private const val BEFORE_GOALS_WRITE =
    "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}&collection=${Nsid.CLUB_STEWARDSHIP_APPLICATION}"

/** The writes [CLUB_SPACE_WRITE] replaced, each widened by the next. */
private val EARLIER_WRITES = setOf(PROFILE_ONLY_WRITE, BEFORE_GOALS_WRITE)

/** What the page shows of a club the AppView can't read (clubs/club-page): its handle, and nothing it would have to read. */
internal fun unavailableClub(did: Did, handle: Handle): ClubView =
    ClubView(
        basic =
            ClubViewBasic(
                did = did,
                handle = handle,
                displayName = handle.value,
                sports = emptyList(),
                kind = ClubKind.CLUB,
                joinPolicy = JoinPolicy.INVITE,
                visibility = ClubVisibility.PRIVATE,
                memberCount = 0,
                access = ClubAccess.UNAVAILABLE,
            ),
        memberListVisibility = ClubMemberListVisibility.MEMBERS,
        rules = emptyList(),
    )
