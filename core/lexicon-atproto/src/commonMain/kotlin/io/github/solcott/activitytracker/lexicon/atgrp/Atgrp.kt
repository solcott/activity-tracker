package io.github.solcott.activitytracker.lexicon.atgrp

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * Atmosphere Groups (`org.atgrp.*`). The types the spec defines are generated from `lexicons/org/atgrp/` (dev/lexicon-mirror), copied from
 * the spec at tangled.org/atmospheregroups.org/spec and, for `labeler` and `mod.*`, from the group host, each at the commit
 * `lexicons/upstream.json` pins. The spec is a beta: bump the JSON against the group host the manifest pins. What's here is what the spec
 * doesn't define: group-host's own methods (`org.atgrp.internal.*`, which have no lexicons), the permission sets as scopes, and helpers
 * the generated types can't hold. Clubs (`app.activitytracker.club.*`) build on these; nothing here is ours to extend.
 */

/** In [RoleRecord.canAssign]: every role. */
val RoleRecord.Companion.ASSIGN_ALL: String
    get() = "*"

/** The `org.atgrp` permission sets, as the `include:` scopes that grant them. */
object AtgrpScopes {
    /** `requestJoin`, `cancelJoinRequest`, `leaveGroup` and the like, for a person acting as themselves. */
    const val PARTICIPATE = "include:${AtprotoNsid.ATGRP_AUTH_PARTICIPATE}"
    const val MANAGE_BASIC = "include:${AtprotoNsid.ATGRP_AUTH_MANAGE_BASIC}"
    const val MANAGE_MEMBERS = "include:${AtprotoNsid.ATGRP_AUTH_MANAGE_MEMBERS}"
    const val MODERATE = "include:${AtprotoNsid.ATGRP_AUTH_MODERATE}"
    /** Everything, roles, policies, spaces and deletion included. */
    const val MANAGE_ADMIN = "include:${AtprotoNsid.ATGRP_AUTH_MANAGE_ADMIN}"
}

/** A `com.atproto.repo.strongRef` to a record in a space: its `at:space/…` URI as written, and its CID. */
@Serializable data class SpaceRecordRef(val uri: String, val cid: String)

/**
 * `org.atgrp.internal.deleteGroup`, group-host's own method since 0.8.0 (not in the `org.atgrp` spec), with the caller's service auth:
 * deletes the group's account, repo, spaces and the host's state about it, and tombstones its `did:plc` when no steward holds a recovery
 * key. Needs `group.configure`; anyone else is refused `Forbidden`. Members' own records in its spaces stay on their PDSes.
 */
object DeleteGroup {
    @Serializable data class Input(val group: Did)

    @Serializable data class Output(val tombstoned: Boolean? = null)

    val method = XrpcProcedure(AtprotoNsid.ATGRP_DELETE_GROUP, Input.serializer(), Output.serializer())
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

    val method = XrpcQuery(AtprotoNsid.ATGRP_CHECK_ADDRESS, Params.serializer(), Output.serializer())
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

    val method = XrpcProcedure(AtprotoNsid.ATGRP_REDEEM_INVITE_CODE, Input.serializer(), JsonObject.serializer())
}

/**
 * `org.atgrp.internal.checkGroupHandle`, group-host's own query (0.10.0, not in the `org.atgrp` spec), with the caller's service auth:
 * whether [Params.handle], a domain, points at [Params.group] yet, through its `_atproto` TXT record or `/.well-known/atproto-did`
 * (clubs/trail-stewards). Manage club's Check asks it before [UpdateGroupHandle].
 */
object CheckGroupHandle {
    @Serializable data class Params(val group: Did, val handle: String)

    @Serializable data class Output(val ready: Boolean)

    val method = XrpcQuery(AtprotoNsid.ATGRP_CHECK_GROUP_HANDLE, Params.serializer(), Output.serializer())
}

/**
 * `org.atgrp.internal.updateGroupHandle`, group-host's own procedure (0.10.0), with the caller's service auth as `deleteGroup` takes it:
 * changes [Input.group]'s handle to [Input.handle]. Refused [NOT_POINTING] for a domain that doesn't point at the group yet,
 * [INVALID_HANDLE] or [HANDLE_NOT_AVAILABLE].
 */
object UpdateGroupHandle {
    const val NOT_POINTING = "NotPointing"
    const val INVALID_HANDLE = "InvalidHandle"
    const val HANDLE_NOT_AVAILABLE = "HandleNotAvailable"

    @Serializable data class Input(val group: Did, val handle: String)

    val method = XrpcProcedure(AtprotoNsid.ATGRP_UPDATE_GROUP_HANDLE, Input.serializer(), JsonObject.serializer())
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

    val method = XrpcQuery(AtprotoNsid.ATGRP_LIST_SPACE_RECORDS, Params.serializer(), Output.serializer())
}
