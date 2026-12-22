package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.atgrp.InboxSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MembersSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.MetaSpaceType
import io.github.solcott.activitytracker.lexicon.community.AiPreferenceRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord

/**
 * The NSIDs of the lexicons this module mirrors that aren't ours (dev/module-boundaries): Bluesky's, the Lexicon Community's, Atmosphere
 * Groups', for-my.space's and atproto's. `Nsid` in :core-lexicon aliases each, so app code names them beside our own.
 */
object AtprotoNsid {
    /**
     * Bluesky's public block record. The AppView honors an athlete's Bluesky blocks as blocks here too; the one `app.bsky.*` record a
     * client writes is [BSKY_FEED_POST].
     */
    const val BSKY_GRAPH_BLOCK = "app.bsky.graph.block"

    /**
     * Bluesky's public profile record. The AppView reads only its self-labels, and only for athletes, to honour `!no-unauthenticated`
     * (profile/signed-out-visibility); a client reads the athlete's own to start their profile from it (profile/onboarding). Clients never
     * write `app.bsky.*` records.
     */
    const val BSKY_ACTOR_PROFILE = "app.bsky.actor.profile"

    /**
     * Bluesky's public follow record. A client lists the athlete's own to suggest whom to follow here (graph/bluesky-suggestions); the
     * AppView never indexes it and clients never write it.
     */
    const val BSKY_GRAPH_FOLLOW = "app.bsky.graph.follow"

    /**
     * Bluesky's public verification record, in the verifier's repo. The AppView indexes it only from operator-trusted outside verifiers
     * (identity/outside-verifications) and never writes one.
     */
    const val BSKY_GRAPH_VERIFICATION = "app.bsky.graph.verification"

    /**
     * Bluesky's public typeahead search, which a client calls on Bluesky's public AppView only after the person chose to search all Bluesky
     * accounts at sign-in (auth/handle-typeahead). The AppView never calls it.
     */
    const val BSKY_SEARCH_ACTORS_TYPEAHEAD = "app.bsky.actor.searchActorsTypeahead"

    /** Bluesky's rich text facet, which a club thread's text uses for links and tags. Not ours: its features keep Bluesky's names. */
    const val BSKY_RICHTEXT_FACET = "app.bsky.richtext.facet"

    /**
     * Bluesky's post. The one `app.bsky.*` record a client writes: an athlete's post of their own Public activity, made only when they
     * press Post (feed/bluesky-cross-post).
     */
    const val BSKY_FEED_POST = "app.bsky.feed.post"

    /** A link card embedded in a Bluesky post. */
    const val BSKY_EMBED_EXTERNAL = "app.bsky.embed.external"

    /*
     * The Lexicon Community calendar (`community.lexicon.*`, mirrored in `lexicon/community`), which club events are written in. Not ours:
     * they keep their own names whatever the app's namespace becomes, and they're indexed only from club events spaces, never the firehose.
     */
    const val CALENDAR_EVENT = "community.lexicon.calendar.event"
    const val CALENDAR_RSVP = "community.lexicon.calendar.rsvp"

    /** Space type: the Lexicon Community's calendar space, key `any`, declaring [CALENDAR_EVENT] and [CALENDAR_RSVP]. */
    const val SPACE_CALENDAR_COLLECTION = CalendarCollectionSpaceType.NSID
    const val LOCATION_ADDRESS = "community.lexicon.location.address"
    const val LOCATION_FSQ = "community.lexicon.location.fsq"
    const val LOCATION_GEO = "community.lexicon.location.geo"
    const val LOCATION_HTHREE = "community.lexicon.location.hthree"

    /**
     * The Lexicon Community's AI preference (`community.lexicon.preference.ai`, privacy/ai-preference): what an athlete allows AI to do
     * with their public data. The app writes one per collection of ours, never the account-wide `self`; the AppView indexes them from
     * repos.
     */
    const val AI_PREFERENCE = AiPreferenceRecord.TYPE

    /*
     * Atmosphere Groups (`org.atgrp.*`, mirrored in `lexicon/atgrp`), which clubs are built on. Not ours: they keep the spec's names
     * whatever the app's namespace becomes.
     */
    const val ATGRP_ABOUT = "org.atgrp.about"
    const val ATGRP_CONFIG = "org.atgrp.config"
    /** An empty record in a group's public repo while its meta space is `publicRead`: how the AppView finds clubs on Jetstream. */
    const val ATGRP_DECLARATION = "org.atgrp.declaration"
    const val ATGRP_MEMBERSHIP = "org.atgrp.membership"
    const val ATGRP_CONFIRMATION = "org.atgrp.confirmation"
    const val ATGRP_ROLE = "org.atgrp.role"
    const val ATGRP_RULE = "org.atgrp.rule"
    /** The host's index of a group's spaces, in its members space. */
    const val ATGRP_SPACE = "org.atgrp.space"
    const val ATGRP_INVITE = "org.atgrp.invite"
    /** Space type: a group's `about` and `config` (key `self`). */
    const val ATGRP_META = MetaSpaceType.NSID
    /** Space type: a group's roles, memberships, confirmations, rules and space index (key `self`). */
    const val ATGRP_MEMBERS = MembersSpaceType.NSID
    /** Space type: a person's invites from groups, under their own DID (key `self`). */
    const val ATGRP_INBOX = InboxSpaceType.NSID
    const val ATGRP_REQUEST_JOIN = "org.atgrp.requestJoin"
    const val ATGRP_CANCEL_JOIN_REQUEST = "org.atgrp.cancelJoinRequest"
    const val ATGRP_LEAVE_GROUP = "org.atgrp.leaveGroup"

    /** group-host's own delete (not in the `org.atgrp` spec), which its console uses (`atgrp.DeleteGroup`). */
    const val ATGRP_DELETE_GROUP = "org.atgrp.internal.deleteGroup"

    /** group-host's own check that an address under its handle domain is free for a new group (`atgrp.CheckAddress`). */
    const val ATGRP_CHECK_ADDRESS = "org.atgrp.internal.checkAddress"

    /** group-host's own: whether a domain handle points at a group yet (`atgrp.CheckGroupHandle`; clubs/trail-stewards). */
    const val ATGRP_CHECK_GROUP_HANDLE = "org.atgrp.internal.checkGroupHandle"

    /** group-host's own: changes a group's handle to one that points at it (`atgrp.UpdateGroupHandle`; clubs/trail-stewards). */
    const val ATGRP_UPDATE_GROUP_HANDLE = "org.atgrp.internal.updateGroupHandle"

    /** group-host's own (0.10.0): redeem an invite code to become one of the founders it starts groups for (`atgrp.RedeemInviteCode`). */
    const val ATGRP_REDEEM_INVITE_CODE = "org.atgrp.internal.redeemInviteCode"

    /** group-host's own: a group space's records, for a signed-in caller its policy lets read (`atgrp.ListSpaceRecords`). */
    const val ATGRP_LIST_SPACE_RECORDS = "org.atgrp.internal.listSpaceRecords"
    const val ATGRP_LIST_JOIN_REQUESTS = "org.atgrp.listJoinRequests"
    const val ATGRP_DENY_JOIN_REQUEST = "org.atgrp.denyJoinRequest"
    const val ATGRP_AUTH_PARTICIPATE = "org.atgrp.authParticipate"
    const val ATGRP_AUTH_MANAGE_BASIC = "org.atgrp.authManageBasic"
    const val ATGRP_AUTH_MANAGE_MEMBERS = "org.atgrp.authManageMembers"
    const val ATGRP_AUTH_MODERATE = "org.atgrp.authModerate"
    const val ATGRP_AUTH_MANAGE_ADMIN = "org.atgrp.authManageAdmin"

    /** A group's label values and the report reasons it accepts, in its members space (key `self`). */
    const val ATGRP_LABELER = "org.atgrp.labeler"
    /** The moderation methods a group's host serves (`atgrp/AtgrpMod.kt`), vendored from group-host. */
    const val ATGRP_MOD_SUBMIT_REPORT = "org.atgrp.mod.submitReport"
    const val ATGRP_MOD_QUERY_SUBJECTS = "org.atgrp.mod.querySubjects"
    const val ATGRP_MOD_QUERY_SUBJECT_HISTORY = "org.atgrp.mod.querySubjectHistory"
    const val ATGRP_MOD_UPDATE_SUBJECT = "org.atgrp.mod.updateSubject"
    const val ATGRP_MOD_SUBMIT_APPEAL = "org.atgrp.mod.submitAppeal"
    const val ATGRP_MOD_QUERY_SELF_HISTORY = "org.atgrp.mod.querySelfHistory"
    const val ATGRP_MOD_DEFS = "org.atgrp.mod.defs"

    /*
     * for-my.space (`space.for-my.*`, mirrored in `lexicon/formy`), the app-neutral activity record other atproto fitness apps write. Not
     * ours: it keeps its own names whatever the app's namespace becomes.
     */
    /**
     * Another app's activity in an athlete's repo (feed/formy-activities), indexed from the firehose for athletes with a profile in the app
     * and shown read-only; a copy in a space is ignored. The AppView never writes it.
     */
    const val FORMY_ACTIVITY = FormyActivityRecord.TYPE

    /** A label written as a record in a space (atproto Spaces): how a club moderates its own spaces (clubs/club-moderation). */
    const val LABEL_RECORD = "com.atproto.label.record"
}
