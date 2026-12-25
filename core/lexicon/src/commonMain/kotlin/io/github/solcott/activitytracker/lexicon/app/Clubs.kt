package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.LabelRecord
import io.github.solcott.activitytracker.lexicon.textFits
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.datetime.daysUntil
import kotlinx.serialization.json.JsonObject

/*
 * Clubs (`app.activitytracker.club.*`), built on Atmosphere Groups (`lexicon.atgrp`): a club's name, description, avatar, website and
 * join policy are its `org.atgrp.about` and `config`; what's ours is its [ClubProfileRecord] and the AppView's views. The schema types
 * are generated from `lexicons/app/activitytracker/club/` (dev/lexicon-mirror). What's here is what they can't hold: how a reader takes
 * an open value in, the limits no field states, and the role keys, which no lexicon lists.
 */

/** [kind] as a reader treats it: absent or unknown reads as [ClubKind.CLUB]. */
fun ClubKind.of(kind: String?): String = kind?.takeIf { it in all } ?: CLUB

/**
 * The kinds that make a club an organization (clubs/trail-stewards, clubs/organization-accounts, clubs/delegated-verification): a trail
 * organization, a land manager, a league or a team. Every reader of a club's kind (the apps, the AppView's grants and organization views)
 * asks this one set.
 */
val ClubKind.organizationKinds: Set<String>
    get() = ORGANIZATION_KINDS

private val ORGANIZATION_KINDS =
    setOf(ClubKind.ORGANIZATION, ClubKind.LAND_MANAGER, ClubKind.LEAGUE, ClubKind.TEAM, ClubKind.RACE_ORGANIZER)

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
     * How the AppView lists a banned person (clubs/club-moderation). A ban is the club's `banned` label on their account; no app writes
     * this role any more, since a group host refuses a membership without `member`, but the AppView still treats a holder as banned.
     */
    const val BANNED = "banned"
    /**
     * A member a steward club lets post trail updates as the club (clubs/trail-stewards): it writes `club.trailUpdate` into the club's
     * trails space and nothing else beyond what `member` grants.
     */
    const val STEWARD = "steward"

    /** The roles that run a club: write its profile, stewardship application and goals, and its spaces' policies. */
    val RUNNERS: Set<String> = setOf(OWNER, ADMIN)

    /** Whether [roles] hold a role that runs the club ([RUNNERS]). */
    fun runs(roles: Collection<String>): Boolean = roles.any(RUNNERS::contains)

    /** The roles that may post a steward club's trail updates. */
    val TRAIL_POSTERS: Set<String> = setOf(OWNER, ADMIN, STEWARD)

    /** The roles that open Manage club. */
    val MANAGERS: Set<String> = setOf(OWNER, ADMIN, MODERATOR)
}

/**
 * Whether this club is an organization (clubs/trail-stewards, clubs/organization-accounts): a trail organization or a land manager, its
 * absent or unknown kind read as a club.
 */
val ClubViewBasic.isOrganization: Boolean
    get() = ClubKind.of(kind) in ClubKind.organizationKinds

/** Whether this club acts for an organization: one itself, or staff linked to an organization account (clubs/organization-accounts). */
val ClubViewBasic.actsForOrganization: Boolean
    get() = isOrganization || staffOf != null

/**
 * Whether the viewer may post this organization's trail updates as it: a confirmed member, not banned, holding a [ClubRole.TRAIL_POSTERS]
 * role.
 */
val ClubViewBasic.canPostTrailUpdates: Boolean
    get() = actsForOrganization && viewer?.let { it.member && it.banned != true && it.roles.any(ClubRole.TRAIL_POSTERS::contains) } == true

/** Whether the viewer owns or administers this club, the roles that write its profile and stewardship application. */
val ClubViewBasic.viewerOwnsOrAdmins: Boolean
    get() = ClubRole.runs(viewer?.roles.orEmpty())

/** The fewest sports a club names. */
val ClubProfileRecord.Companion.MIN_SPORTS: Int
    get() = 1

/** The reason type's longest value, as the AppView stores it. */
val ClubLabelReason.Companion.MAX_REASON_TYPE: Int
    get() = 128

/**
 * The key a club's label (`com.atproto.label.record`) carries its reason under (clubs/club-moderation): our own field beside the label's,
 * under our namespace, which other readers ignore.
 */
const val CLUB_LABEL_REASON_KEY = "${Nsid.NAMESPACE}.club.labelReason"

/** Why a club labeled it, read from [CLUB_LABEL_REASON_KEY]; null when it says nothing, or nothing we can read. */
val LabelRecord.clubReason: ClubLabelReason?
    get() =
        unknownFields[CLUB_LABEL_REASON_KEY]?.let {
            runCatching { AtJson.decodeFromJsonElement(ClubLabelReason.serializer(), it) }.getOrNull()
        }

/** This label saying why with [reason] under [CLUB_LABEL_REASON_KEY], or as it is when [reason] is null. */
fun LabelRecord.withClubReason(reason: ClubLabelReason?): LabelRecord =
    if (reason == null) {
        this
    } else {
        copy(
            unknownFields =
                JsonObject(unknownFields + (CLUB_LABEL_REASON_KEY to AtJson.encodeToJsonElement(ClubLabelReason.serializer(), reason))),
        )
    }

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
/** Whether a land manager's [jurisdiction] ("Salt Lake County") is filled in and fits its limit. */
fun ClubStewardshipApplicationRecord.Companion.jurisdictionFits(jurisdiction: String): Boolean =
    jurisdiction.isNotBlank() && ActivityRecord.textFits(jurisdiction.trim(), ClubStewardshipApplicationRecord.MAX_JURISDICTION_GRAPHEMES)

/** Whether this club acts for a land manager (clubs/organization-accounts): one itself, or staff of a land-manager account. */
val ClubViewBasic.actsForLandManager: Boolean
    get() = ClubKind.of(kind) == ClubKind.LAND_MANAGER || staffOf?.kind == OrganizationKind.LAND_MANAGER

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

/**
 * The most days a club goal may span, start and end counted (goals/club-goals): the AppView drops a longer one, and the form refuses it.
 */
const val CLUB_GOAL_MAX_DAYS: Int = 366

/** Whether [measure] can count [sport]: "other" has no distance or climbing, so only time and activities count for it. */
fun clubGoalMeasureFits(measure: String, sport: String?): Boolean =
    sport != ClubStatSport.OTHER || measure == ClubGoalMeasure.MOVING_TIME || measure == ClubGoalMeasure.COUNT

/**
 * Whether [this] is a club goal readers take (goals/club-goals): a name that isn't blank and fits, a known measure that fits its sport, a
 * club sport or none, a positive target, and dates that parse, run forward and span fewer than [CLUB_GOAL_MAX_DAYS]. The AppView drops one
 * that isn't, and the form refuses it.
 */
val ClubGoalRecord.isWithinLimits: Boolean
    get() {
        val first = goalDate(start) ?: return false
        val last = goalDate(end) ?: return false
        return name.isNotBlank() &&
            textFits(name, ClubGoalRecord.MAX_NAME_LENGTH, ClubGoalRecord.MAX_NAME_GRAPHEMES) &&
            measure in ClubGoalMeasure.all &&
            (sport == null || sport in ClubStatSport.all) &&
            target > 0 &&
            last >= first &&
            first.daysUntil(last) < CLUB_GOAL_MAX_DAYS &&
            clubGoalMeasureFits(measure, sport)
    }

/** Whether a club goal of [status] is still open: upcoming or in progress, so members may join it and its runners change or end it. */
fun ClubGoalStatus.isOpen(status: String?): Boolean = status == IN_PROGRESS || status == UPCOMING

/** [this] entry's figure for a club goal measure or club rank (their values are the same): distance unless it's another known one. */
fun ClubLeaderEntry.figureOf(measure: String): Long =
    when (measure) {
        ClubGoalMeasure.MOVING_TIME -> movingTime
        ClubGoalMeasure.ELEVATION_GAIN -> elevationGain
        ClubGoalMeasure.COUNT -> count.toLong()
        else -> distance
    }
