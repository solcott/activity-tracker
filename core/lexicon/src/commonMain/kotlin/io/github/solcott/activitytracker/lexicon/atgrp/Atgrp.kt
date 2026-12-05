package io.github.solcott.activitytracker.lexicon.atgrp

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * Atmosphere Groups (`org.atgrp.*`), mirrored as the spec defines it, at the commit `lexicons/org/atgrp/` was copied from
 * (tangled.org/atmospheregroups.org/spec, 0885261, 2026-11-27). The spec is a beta: bump the JSON and this file together, against the
 * group host pinned in docker/compose.yaml. Clubs (`app.activitytracker.club.*`) build on these; nothing here is ours to extend.
 */

/** `org.atgrp.about`, in a group's meta space: how the group presents itself. Key `self`. */
@Serializable
data class AboutRecord(
    /** At most [MAX_DISPLAY_NAME] graphemes. */
    val displayName: String,
    /** At most [MAX_DESCRIPTION] graphemes. */
    val description: String? = null,
    /** PNG, JPEG or WebP, at most 2 MB. */
    val avatar: BlobRef? = null,
    /** http or https. */
    val website: String? = null,
    @SerialName("\$type") val type: String = Nsid.ATGRP_ABOUT,
) {
    companion object {
        const val MAX_DISPLAY_NAME = 64
        const val MAX_DESCRIPTION = 2000
    }
}

/** `org.atgrp.config#joinPolicy`, an open enum. An invite admits its recipient under any policy. */
object JoinPolicy {
    /** Anyone may join. */
    const val OPEN = "open"
    /** A join request waits for approval. */
    const val APPROVAL = "approval"
    /** Only invitees may join. */
    const val INVITE = "invite"
}

/** `org.atgrp.config`, in a group's meta space. Key `self`. */
@Serializable
data class ConfigRecord(
    /** A [JoinPolicy] value. */
    val joinPolicy: String,
    @SerialName("\$type") val type: String = Nsid.ATGRP_CONFIG,
)

/** `org.atgrp.declaration`: an empty record in a group's public repo, there while its meta space is `publicRead`. Key `self`. */
@Serializable data class DeclarationRecord(@SerialName("\$type") val type: String = Nsid.ATGRP_DECLARATION)

/**
 * `org.atgrp.membership`, in a group's members space, written by the group and keyed by the member's DID. A member is one only once their
 * own [ConfirmationRecord] is there too.
 */
@Serializable
data class MembershipRecord(
    /** Role record keys, at most 100. */
    val roles: List<String>,
    val createdAt: Instant,
    @SerialName("\$type") val type: String = Nsid.ATGRP_MEMBERSHIP,
)

/** `org.atgrp.confirmation`: the member's own half of a membership, in their repo in the group's members space. Key `self`. */
@Serializable
data class ConfirmationRecord(
    val createdAt: Instant,
    @SerialName("\$type") val type: String = Nsid.ATGRP_CONFIRMATION,
)

/**
 * `org.atgrp.role`, in a group's members space, keyed by role ID (`[a-z-]+`, at least 3 characters). Its grants within one space live in
 * that space's [SpacePolicy].
 */
@Serializable
data class RoleRecord(
    /** Defaults to the role ID. */
    val displayName: String? = null,
    val description: String? = null,
    /** Given to members admitted through `requestJoin`. Absent means `false`. */
    val default: Boolean? = null,
    /** Group-wide permissions, such as a permission set's `include:` scope. */
    val permissions: List<String>? = null,
    /** Keys of the roles this one may assign, or [ASSIGN_ALL]. */
    val canAssign: List<String>? = null,
    @SerialName("\$type") val type: String = Nsid.ATGRP_ROLE,
) {
    companion object {
        /** In [canAssign]: every role. */
        const val ASSIGN_ALL = "*"
    }
}

/** `org.atgrp.rule`, in a group's members space. Key: a TID. */
@Serializable
data class RuleRecord(
    /** At most 64 graphemes. */
    val title: String,
    /** At most 2000 graphemes. */
    val text: String,
    /** Display order, ascending. */
    val order: Int? = null,
    @SerialName("\$type") val type: String = Nsid.ATGRP_RULE,
)

/** `org.atgrp.space`: the host's index of a group's listed spaces, in its members space. Only the host writes it. */
@Serializable
data class SpaceIndexRecord(
    val space: SpaceUri,
    val createdAt: Instant,
    @SerialName("\$type") val type: String = Nsid.ATGRP_SPACE,
)

/** `org.atgrp.invite`, written by a group into the invitee's inbox space ([Nsid.ATGRP_INBOX]). Deleting it revokes the invite. */
@Serializable
data class InviteRecord(
    val createdAt: Instant,
    val expiresAt: Instant? = null,
    /** At most [MAX_MESSAGE_GRAPHEMES] graphemes. */
    val message: String? = null,
    @SerialName("\$type") val type: String = Nsid.ATGRP_INVITE,
) {
    companion object {
        const val MAX_MESSAGE_GRAPHEMES = 2000
    }
}

/**
 * `org.atgrp.policy`: a group space's policy, given to `com.atproto.space.createSpace` and `updateSpace`. The host publishes it in the
 * space as a `com.atproto.space.policy` record.
 */
@Serializable
data class SpacePolicy(
    /** At most one per role, at most 100. */
    val grants: List<Grant>,
    /** Anyone may read the space. Absent means `false`. */
    val publicRead: Boolean? = null,
    /** Left out of the group's space index. Ignored for meta and members. Absent means `false`. */
    val unlisted: Boolean? = null,
) {
    /** `org.atgrp.policy#grant`: a role's access to one space. */
    @Serializable
    data class Grant(
        /** A role record's key. */
        val role: String,
        /** Its holders read the space. */
        val read: Boolean? = null,
        /** Its holders are writers: their own records in the space sync to readers. */
        val write: Boolean? = null,
        /** Permissions for acting as the group in this space. */
        val permissions: List<String>? = null,
    )
}

/** `org.atgrp.defs#joinRequest`: a pending request, held privately by the host. */
@Serializable data class JoinRequest(val member: Did, val createdAt: Instant, val message: String? = null)

/** The `org.atgrp` permission sets, as the `include:` scopes that grant them. */
object AtgrpScopes {
    /** `requestJoin`, `cancelJoinRequest`, `leaveGroup` and the like, for a person acting as themselves. */
    const val PARTICIPATE = "include:${Nsid.ATGRP_AUTH_PARTICIPATE}"
    const val MANAGE_BASIC = "include:${Nsid.ATGRP_AUTH_MANAGE_BASIC}"
    const val MANAGE_MEMBERS = "include:${Nsid.ATGRP_AUTH_MANAGE_MEMBERS}"
    const val MODERATE = "include:${Nsid.ATGRP_AUTH_MODERATE}"
    /** Everything, roles, policies, spaces and deletion included. */
    const val MANAGE_ADMIN = "include:${Nsid.ATGRP_AUTH_MANAGE_ADMIN}"
}

/** `org.atgrp.requestJoin`, with the caller's service auth: join at once when open or invited, else queue a request. */
object RequestJoin {
    /** Known [Output.status] values. */
    object Status {
        const val PENDING = "pending"
        const val ADMITTED = "admitted"
    }

    @Serializable
    data class Input(
        val group: Did,
        /**
         * An invite in the caller's inbox space. The lexicon says `at-uri`, but an inbox record's URI is a space record URI (`at:space/…`),
         * which `AtUri` refuses, so it's carried as written.
         */
        val invite: String? = null,
        /** Shown to the group with the request. */
        val message: String? = null,
    )

    @Serializable
    data class Output(
        /** A [Status] value. */
        val status: String,
        /** Present when pending. */
        val request: JoinRequest? = null,
        /**
         * Present when admitted. The lexicon says `com.atproto.repo.strongRef`, but the membership lives in the members space, so its URI
         * is a space record URI (`at:space/…`), which [StrongRef]'s `AtUri` refuses: it's carried as written.
         */
        val membership: SpaceRecordRef? = null,
    )

    val method = XrpcProcedure(Nsid.ATGRP_REQUEST_JOIN, Input.serializer(), Output.serializer())
}

/** A `com.atproto.repo.strongRef` to a record in a space: its `at:space/…` URI as written, and its CID. */
@Serializable data class SpaceRecordRef(val uri: String, val cid: String)

/** `org.atgrp.cancelJoinRequest`, with the caller's service auth. */
object CancelJoinRequest {
    @Serializable data class Input(val group: Did)

    val method = XrpcProcedure(Nsid.ATGRP_CANCEL_JOIN_REQUEST, Input.serializer(), JsonObject.serializer())
}

/**
 * `org.atgrp.internal.deleteGroup`, group-host's own method since 0.8.0 (not in the `org.atgrp` spec), with the caller's service auth:
 * deletes the group's account, repo, spaces and the host's state about it, and tombstones its `did:plc` when no steward holds a recovery
 * key. Needs `group.configure`; anyone else is refused `Forbidden`. Members' own records in its spaces stay on their PDSes.
 */
object DeleteGroup {
    @Serializable data class Input(val group: Did)

    @Serializable data class Output(val tombstoned: Boolean? = null)

    val method = XrpcProcedure(Nsid.ATGRP_DELETE_GROUP, Input.serializer(), Output.serializer())
}

/**
 * `org.atgrp.internal.checkAddress`, group-host's own query (not in the `org.atgrp` spec), which anyone may ask: whether [Params.address],
 * one label under the host's handle domain (`riders.clubs.example.com`), is free for a new group. `provisionGroup` refuses a taken one with
 * [HANDLE_NOT_AVAILABLE].
 */
object CheckAddress {
    const val HANDLE_NOT_AVAILABLE = "HandleNotAvailable"

    @Serializable data class Params(val address: String)

    @Serializable data class Output(val address: String, val available: Boolean)

    val method = XrpcQuery(Nsid.ATGRP_CHECK_ADDRESS, Params.serializer(), Output.serializer())
}

/**
 * `org.atgrp.internal.provisionGroup`'s refusals that a club's creator can act on (group-host's own method, called by `OAuthClient`). From
 * 0.10.0 a host starts groups only for its founders unless its operator sets `INVITE_REQUIRED=false`, and refuses anyone else [NOT_ALLOWED]
 * once the app's client and DPoP proof check out; they become one by [RedeemInviteCode] or an operator adding them. A taken handle is
 * [CheckAddress.HANDLE_NOT_AVAILABLE].
 */
object ProvisionGroup {
    const val NOT_ALLOWED = "NotAllowed"
}

/**
 * `org.atgrp.internal.redeemInviteCode`, group-host's own procedure (0.10.0, not in the `org.atgrp` spec), with the caller's service auth:
 * makes the caller one of the host's founders, whom it starts groups for ([ProvisionGroup.NOT_ALLOWED]), spending one of the code's uses. A
 * caller who already may start a group spends nothing. The host trims and lowercases [Input.code]; a code that doesn't exist, is disabled,
 * has no uses left or that the caller used before is refused [INVALID_INVITE_CODE].
 */
object RedeemInviteCode {
    const val INVALID_INVITE_CODE = "InvalidInviteCode"
    const val MAX_CODE = 64

    @Serializable data class Input(val code: String)

    val method = XrpcProcedure(Nsid.ATGRP_REDEEM_INVITE_CODE, Input.serializer(), JsonObject.serializer())
}

/** `org.atgrp.leaveGroup`, with the caller's service auth: deletes their membership. The caller deletes their own confirmation. */
object LeaveGroup {
    @Serializable data class Input(val group: Did)

    val method = XrpcProcedure(Nsid.ATGRP_LEAVE_GROUP, Input.serializer(), JsonObject.serializer())
}

/**
 * group-host's own `org.atgrp.internal.listSpaceRecords`, with the caller's service auth: [group]'s records in [space] that the space's
 * policy lets the caller read. The host's `com.atproto.space.getRecord` wants a space credential instead, which a group's own session
 * doesn't hold, so this is how a club's admins read its records back.
 */
object ListSpaceRecords {
    const val MAX_LIMIT = 100

    @Serializable
    data class Params(
        val group: Did,
        val space: SpaceUri,
        val collection: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    /** One record: [uri] is its `SpaceRecordUri`, as text. */
    @Serializable data class Record(val uri: String, val repo: Did, val value: JsonObject)

    @Serializable data class Output(val records: List<Record>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.ATGRP_LIST_SPACE_RECORDS, Params.serializer(), Output.serializer())
}

/** `org.atgrp.listJoinRequests`, as the group. Approve one by writing the requester's [MembershipRecord]. */
object ListJoinRequests {
    const val MAX_LIMIT = 100

    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val requests: List<JoinRequest>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.ATGRP_LIST_JOIN_REQUESTS, Params.serializer(), Output.serializer())
}

/** `org.atgrp.denyJoinRequest`, as the group. */
object DenyJoinRequest {
    @Serializable data class Input(val member: Did)

    val method = XrpcProcedure(Nsid.ATGRP_DENY_JOIN_REQUEST, Input.serializer(), JsonObject.serializer())
}
