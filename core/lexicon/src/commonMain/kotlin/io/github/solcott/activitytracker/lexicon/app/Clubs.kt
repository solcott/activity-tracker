package io.github.solcott.activitytracker.lexicon.app

import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/*
 * Clubs (`app.activitytracker.club.*`), built on Atmosphere Groups (`lexicon.atgrp`): a club's name, description, avatar, website and
 * join policy are its `org.atgrp.about` and `config`; what's ours is its [ClubProfileRecord] and the AppView's views. The schema types
 * are generated from `lexicons/app/activitytracker/club/` (dev/lexicon-mirror). What's here is what they can't hold: how a reader takes
 * an open value in, the limits no field states, and the role keys, which no lexicon lists.
 */

/** [kind] as a reader treats it: absent or unknown reads as [ClubKind.CLUB]. */
fun ClubKind.of(kind: String?): String = if (kind == ORGANIZATION) ORGANIZATION else CLUB

/** The role keys clubs made here start with (design D2). Other apps' clubs may name others. */
object ClubRole {
    const val OWNER = "owner"
    const val ADMIN = "admin"
    const val MODERATOR = "moderator"
    /** Every membership holds it; the default for those who join. */
    const val MEMBER = "member"
    /** The AppView's reader role: never shown as a member. */
    const val APP = "app"
    /**
     * A banned member's only role (clubs/club-moderation): it grants nothing, and the kept membership keeps them from joining again. The
     * AppView treats its holder as a non-member.
     */
    const val BANNED = "banned"
    /**
     * A member a steward club lets post trail updates as the club (clubs/trail-stewards): it writes `club.trailUpdate` into the club's
     * trails space and nothing else beyond what `member` grants.
     */
    const val STEWARD = "steward"

    /** The roles that may post a steward club's trail updates. */
    val TRAIL_POSTERS: Set<String> = setOf(OWNER, ADMIN, STEWARD)

    /** The roles that open Manage club. */
    val MANAGERS: Set<String> = setOf(OWNER, ADMIN, MODERATOR)
}

/** Whether this club is an organization (clubs/trail-stewards), its absent or unknown kind read as a club. */
val ClubViewBasic.isOrganization: Boolean
    get() = ClubKind.of(kind) == ClubKind.ORGANIZATION

/**
 * Whether the viewer may post this organization's trail updates as it: a confirmed member, not banned, holding a [ClubRole.TRAIL_POSTERS]
 * role.
 */
val ClubViewBasic.canPostTrailUpdates: Boolean
    get() = isOrganization && viewer?.let { it.member && it.banned != true && it.roles.any(ClubRole.TRAIL_POSTERS::contains) } == true

/** Whether the viewer owns or administers this club, the roles that write its profile and stewardship application. */
val ClubViewBasic.viewerOwnsOrAdmins: Boolean
    get() = viewer?.roles.orEmpty().any { it == ClubRole.OWNER || it == ClubRole.ADMIN }

/** The fewest sports a club names. */
val ClubProfileRecord.Companion.MIN_SPORTS: Int
    get() = 1

/** The reason type's longest value, as the AppView stores it. */
val ClubLabelReason.Companion.MAX_REASON_TYPE: Int
    get() = 128

/**
 * The reason from [reasonType] and [rule], blanks dropped and each cut to its limit, or null when neither says anything: how a club writes
 * one and how a reader takes one in.
 */
fun ClubLabelReason.Companion.of(reasonType: String?, rule: String?): ClubLabelReason? {
    val type = reasonType?.trim()?.ifEmpty { null }?.take(MAX_REASON_TYPE)
    val title = rule?.trim()?.ifEmpty { null }?.take(ClubLabelReason.MAX_RULE_LENGTH)
    return if (type == null && title == null) null else ClubLabelReason(reasonType = type, rule = title)
}

/**
 * Whether a stewardship application's texts are each filled in and within their lexicon limits (graphemes and bytes): what the form offers
 * Submit on and what the repository writes.
 */
fun ClubStewardshipApplicationRecord.Companion.textsFit(about: String, relationship: String, contact: String): Boolean {
    fun fits(text: String, max: Int) = text.isNotBlank() && ActivityRecord.textFits(text.trim(), max)
    return fits(about, ClubStewardshipApplicationRecord.MAX_ABOUT_GRAPHEMES) &&
        fits(relationship, ClubStewardshipApplicationRecord.MAX_RELATIONSHIP_GRAPHEMES) &&
        fits(contact, ClubStewardshipApplicationRecord.MAX_CONTACT_GRAPHEMES)
}

/** The longest a trail update applies (segments/trail-updates). */
val ClubTrailUpdateRecord.Companion.MAX_LIFETIME: Duration
    get() = 90.days

/** When a trail update stops applying: its `expiresAt`, never more than [MAX_LIFETIME] after it was created. */
val ClubTrailUpdateRecord.effectiveExpiry: Instant
    get() = minOf(expiresAt, createdAt + ClubTrailUpdateRecord.MAX_LIFETIME)

/** [status] as a reader treats it: open or closed, else none (an unknown value is ignored). */
val ClubTrailUpdateRecord.knownStatus: String?
    get() = status?.takeIf { it == OfficialTrailState.OPEN || it == OfficialTrailState.CLOSED }
