package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.MAX_REASON_TYPE
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq

// Clubs (clubs/club-records, V85): what the AppView reads of Atmosphere groups with its app role, from their meta, members and club
// spaces (sync/ClubSpaces.kt, index/ClubIndex.kt) and their host's writer listing. Nothing here is written back.

/** One row per club the AppView knows of. */
object Clubs : Table("clubs") {
    val did = varchar("did", 255)
    val handle = varchar("handle", 255)
    val displayName = text("display_name").nullable()
    /** [displayName] and [handle] folded (lower case, no accents) for search ([ClubSearchText]). */
    val searchName = text("search_name").nullable()
    val description = text("description").nullable()
    /** `club.profile` descriptionFacets as a JSON array, as written; null for none. They count only as [descriptionSha256] says. */
    val descriptionFacets = text("description_facets").nullable()
    /** `club.profile` descriptionSha256: the hash of the [description] [descriptionFacets] belong to (`clubDescription`). */
    val descriptionSha256 = varchar("description_sha256", 64).nullable()
    /** `club.profile` createdAt; null while the AppView holds no profile of the club's. */
    val profileCreatedAt = long("profile_created_at").nullable()
    val avatarCid = varchar("avatar_cid", 255).nullable()
    val avatarMime = varchar("avatar_mime", 64).nullable()
    val website = text("website").nullable()
    /** `org.atgrp.config` joinPolicy as written; null or unknown is served as invite. */
    val joinPolicy = varchar("join_policy", 32).nullable()
    /** Whether the meta space is `publicRead` (Public or Unlisted). */
    val metaPublic = bool("meta_public").default(false)
    /** `club.profile` membersShown: non-members who see the club see the members listed there ([ClubPrefsListed]). */
    val membersShown = bool("members_shown").default(false)
    /** `club.profile` unlisted: left out of search though its meta is public. */
    val unlisted = bool("unlisted").default(false)
    val homeLat = integer("home_lat").nullable()
    val homeLng = integer("home_lng").nullable()
    val homeName = text("home_name").nullable()
    val areaMinLat = integer("area_min_lat").nullable()
    val areaMinLng = integer("area_min_lng").nullable()
    val areaMaxLat = integer("area_max_lat").nullable()
    val areaMaxLng = integer("area_max_lng").nullable()
    val coverCid = varchar("cover_cid", 255).nullable()
    val coverMime = varchar("cover_mime", 64).nullable()
    val kind = varchar("kind", 32).nullable()
    /** The organization account its profile names as the one it acts for (`club.profile#org`); counts only both ways. */
    val orgDid = varchar("org_did", 255).nullable()
    /** `ClubAccess`: full (the app role), limited (only a public meta) or unavailable. */
    val access = varchar("access", 16).default("unavailable")
    /** The members space's `listWriters` cursor: confirmations are read for writers after it. */
    val writersCursor = varchar("writers_cursor", 64).nullable()
    /** The discussion space's `listWriters` cursor: writer repos are read again after it (clubs/club-discussions). */
    val discussionWritersCursor = varchar("discussion_writers_cursor", 64).nullable()
    /** When [handle] is next checked both ways, in epoch ms; null is due now (identity/handle-verification). */
    val handleCheckDueAt = long("handle_check_due_at").nullable()
    /** The events space's `listWriters` cursor: writer repos are read again after it (clubs/club-events). */
    val eventsWritersCursor = varchar("events_writers_cursor", 64).nullable()
    val createdAt = long("created_at")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(did)
}

/** A club's sports (`club.profile` sports, clamped), for the sport filter. */
object ClubSports : Table("club_sports") {
    val clubDid = varchar("club_did", 255)
    val sport = varchar("sport", 64)
    override val primaryKey = PrimaryKey(clubDid, sport)
}

/**
 * Each athlete the club wrote an `org.atgrp.membership` for, or who wrote an `org.atgrp.confirmation` in its members space. A member counts
 * only with both ([hasMembership] and [confirmed]); a lone confirmation is ignored.
 */
object ClubMembers : Table("club_members") {
    val clubDid = varchar("club_did", 255)
    val memberDid = varchar("member_did", 255)
    /** The membership's role keys as a JSON array; null while there's no membership. */
    val roles = text("roles").nullable()
    val hasMembership = bool("has_membership").default(false)
    val confirmed = bool("confirmed").default(false)
    /** The member's repo revision the confirmation was last read at. */
    val confirmationRev = varchar("confirmation_rev", 32).nullable()
    /** When both first held, epoch millis; null until then. */
    val joinedAt = long("joined_at").nullable()
    val updatedAt = long("updated_at")
    /**
     * Banned (clubs/club-moderation): their membership holds `banned`, or the club labeled their account `banned`. A banned member counts
     * as a non-member everywhere ([io.github.solcott.activitytracker.appview.index.refreshBanned]).
     */
    val banned = bool("banned").default(false)
    override val primaryKey = PrimaryKey(clubDid, memberDid)
}

/** A club's `org.atgrp.role` records. */
object ClubRoles : Table("club_roles") {
    val clubDid = varchar("club_did", 255)
    val rkey = varchar("rkey", 512)
    val displayName = text("display_name").nullable()
    /** JSON arrays. */
    val permissions = text("permissions").nullable()
    val canAssign = text("can_assign").nullable()
    val isDefault = bool("is_default").default(false)
    override val primaryKey = PrimaryKey(clubDid, rkey)
}

/** A club's `org.atgrp.rule` records. */
object ClubRules : Table("club_rules") {
    val clubDid = varchar("club_did", 255)
    val rkey = varchar("rkey", 512)
    val title = text("title")
    val body = text("body")
    val ord = integer("ord").nullable()
    override val primaryKey = PrimaryKey(clubDid, rkey)
}

/**
 * An athlete's club feed choices (`actor.clubPrefs`, clubs/club-feed), from their `self` space: one row while the record exists, its hidden
 * clubs in [ClubPrefsHidden]. Its default is the client's to apply, so it isn't kept. Never served.
 */
object ClubPrefs : Table("club_prefs") {
    val did = varchar("did", 255)
    val updatedAt = long("updated_at")
    /** `actor.clubPrefs#statsHidden`: listed in no club's stats (clubs/club-stats). */
    val statsHidden = bool("stats_hidden").default(false)
    override val primaryKey = PrimaryKey(did)
}

/** A club whose feed shows none of [did]'s activities (`actor.clubPrefs#hiddenClubs`). */
object ClubPrefsHidden : Table("club_prefs_hidden") {
    val did = varchar("did", 255)
    val clubDid = varchar("club_did", 255)
    override val primaryKey = PrimaryKey(did, clubDid)
}

/** A club whose non-members may see [did] in its member list (`actor.clubPrefs#listedClubs`, clubs/club-membership). */
object ClubPrefsListed : Table("club_prefs_listed") {
    val did = varchar("did", 255)
    val clubDid = varchar("club_did", 255)
    override val primaryKey = PrimaryKey(did, clubDid)
}

/** A club whose stats leave [did] out (`actor.clubPrefs#statsHiddenClubs`, clubs/club-stats). */
object ClubPrefsStatsHidden : Table("club_prefs_stats_hidden") {
    val did = varchar("did", 255)
    val clubDid = varchar("club_did", 255)
    override val primaryKey = PrimaryKey(did, clubDid)
}

/**
 * An athlete's totals of the activities that count in club stats (clubs/club-stats, `index/ClubStatTotals.kt`) for one club sport and one
 * local [day] (epoch day): derived from [Activities], recomputed whenever theirs change, and served only summed with others' or as their
 * own board entry. Not who saw what, and not per club: membership and the stats choices apply when read.
 */
object AthleteDayTotals : Table("athlete_day_totals") {
    val did = varchar("did", 255)
    val sport = varchar("sport", 16)
    val day = long("epoch_day")
    /** Meters. */
    val distance = long("distance")
    /** Seconds. */
    val movingTime = long("moving_time")
    /** Meters. */
    val elevationGain = long("elevation_gain")
    val count = integer("activity_count")
    override val primaryKey = PrimaryKey(did, sport, day)
}

/** [AthleteDayTotals] summed per month, keyed by the epoch day of the month's first day, for the long periods. */
object AthleteMonthTotals : Table("athlete_month_totals") {
    val did = varchar("did", 255)
    val sport = varchar("sport", 16)
    val month = long("month_day")
    val distance = long("distance")
    val movingTime = long("moving_time")
    val elevationGain = long("elevation_gain")
    val count = integer("activity_count")
    override val primaryKey = PrimaryKey(did, sport, month)
}

/** The athletes whose stats totals were built once from all their activities, so the backfill skips them. */
object AthleteStatTotalsBuilt : Table("athlete_stat_totals_built") {
    val did = varchar("did", 255)
    override val primaryKey = PrimaryKey(did)
}

/**
 * A thread (`club.thread`, clubs/club-discussions) from a member's copy of a club's discussion space, held to the lexicon's limits. Dated
 * by when it was first indexed ([indexedAt], [dayUtc] for the daily per-author limit), which a rewrite keeps.
 */
object ClubThreads : Table("club_threads") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val clubDid = varchar("club_did", 255)
    val authorDid = varchar("author_did", 255)
    val rkey = varchar("rkey", 512)
    val title = text("title")
    val text = text("text").nullable()
    /** The record's facets as a JSON array; null for none. */
    val facets = text("facets").nullable()
    /** The kept photos (`boundedPhotos`) as a JSON array of `#image`; null for none. */
    val images = text("images").nullable()
    /** `activity`, `segment`, `site`, `diveSite`, or `unknown` for an embed this AppView can't show; null for none. */
    val embedKind = varchar("embed_kind", 16).nullable()
    val embedUri = varchar("embed_uri", 512).nullable()
    /** As the record gives it, capped at [indexedAt]. */
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    val dayUtc = varchar("day_utc", 10)
    /** The discussion space's URI: comments and likes on the thread count only from there. */
    val origin = varchar("origin", 512)
    override val primaryKey = PrimaryKey(uri)
}

/** A `club.pin` from the club's own copy of its discussion space. The latest per subject counts. */
object ClubPins : Table("club_pins") {
    val uri = varchar("uri", 512)
    val clubDid = varchar("club_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    /** A `ClubPinKind`, unknown read as a pin. */
    val kind = varchar("kind", 16)
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** Each writer repo of one kind of club space, at the revision its records were last read at (`writerRev`, `setWriterRev`). */
open class ClubSpaceWriters(name: String) : Table(name) {
    val clubDid = varchar("club_did", 255)
    val writerDid = varchar("writer_did", 255)
    val rev = varchar("rev", 32)
    override val primaryKey = PrimaryKey(clubDid, writerDid)
}

/** Each writer repo of a club's discussion space, at the revision its records were last read at. */
object ClubDiscussionWriters : ClubSpaceWriters("club_discussion_writers")

/**
 * A club event (clubs/club-events) from the club's own copy of its events space: its `community.lexicon.calendar.event` and its
 * `club.eventDetails`, merged by key. Either may be indexed first: a row with no [cid] has only its details and isn't served.
 */
object ClubEvents : Table("club_events") {
    val clubDid = varchar("club_did", 255)
    val rkey = varchar("rkey", 512)
    /** `at://<club>/community.lexicon.calendar.event/<rkey>`. */
    val uri = varchar("uri", 512)
    /** The event record's; null while only its details are indexed. */
    val cid = varchar("cid", 255).nullable()
    val name = text("event_name").nullable()
    val description = text("description").nullable()
    /** Epoch millis. */
    val startsAt = long("starts_at").nullable()
    val endsAt = long("ends_at").nullable()
    /** The calendar status token as written; read with `CalendarEventStatus.of`. */
    val status = varchar("status", 128).nullable()
    /** The first geo location, in 1e-7 degrees. */
    val meetingLat = integer("meeting_lat").nullable()
    val meetingLng = integer("meeting_lng").nullable()
    val meetingName = text("meeting_name").nullable()
    /** The first address or place another calendar app set, as one line (`CalendarEventRecord.placeLine`). */
    val meetingPlace = text("meeting_place").nullable()
    val hasDetails = bool("has_details").default(false)
    val kind = varchar("kind", 16).nullable()
    val sportGroup = varchar("sport_group", 32).nullable()
    val routeUri = varchar("route_uri", 512).nullable()
    /** The kept pace groups as a JSON array of `club.eventDetails#paceGroup`; null for none. */
    val paceGroups = text("pace_groups").nullable()
    val cap = integer("cap").nullable()
    val timeZone = varchar("time_zone", 64).nullable()
    val seriesId = varchar("series_id", 64).nullable()
    /** When first indexed. */
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(clubDid, rkey)
}

/**
 * A club event's race (clubs/race-events): its window, in epoch millis, kept with its details only when valid. Whether the club is a race
 * organizer is read with it ([io.github.solcott.activitytracker.appview.api.RaceViews]).
 */
object ClubEventRaces : Table("club_event_races") {
    val eventUri = varchar("event_uri", 512)
    val clubDid = varchar("club_did", 255)
    val windowStart = long("window_start")
    val windowEnd = long("window_end")
    override val primaryKey = PrimaryKey(eventUri)
}

/** A race's course as written, in order from 0; which segments count is read with it. */
object ClubEventRaceCourse : Table("club_event_race_course") {
    val eventUri = varchar("event_uri", 512)
    val position = integer("course_position")
    val segmentUri = varchar("segment_uri", 512)
    override val primaryKey = PrimaryKey(eventUri, position)
}

/**
 * An operator's decision on a race's course grant (segments/trail-updates, admin/segment-tools), keyed by the race's event: operator data
 * like [Stewardships]. [orgDid] is the race organizer the race's club acts for, [clubDid] that club. [requestedAt] is when the request the
 * state answers was indexed; [windowStart], [windowEnd] and [courseHash] are the race as asked, and a rewrite changing them sets the row
 * back to waiting, keeping the last decision's [decidedAt] and [decidedBy].
 */
object CourseGrants : Table("course_grants") {
    val eventUri = varchar("event_uri", 512)
    val orgDid = varchar("org_did", 255)
    val clubDid = varchar("club_did", 255)
    val state = varchar("grant_state", 16)
    val requestedAt = long("requested_at")
    val windowStart = long("window_start")
    val windowEnd = long("window_end")
    val courseHash = varchar("course_hash", 64)
    val decidedAt = long("decided_at").nullable()
    val decidedBy = varchar("decided_by", 255).nullable()
    override val primaryKey = PrimaryKey(eventUri)
}

/** A race's course-grant request text, written for operators and printed only on the admin site; dropped with the request or the event. */
object CourseGrantRequests : Table("course_grant_requests") {
    val eventUri = varchar("event_uri", 512)
    val contact = varchar("contact", 3000)
    val about = varchar("about", 10000).nullable()
    /** Moves whenever the request, its window or its course changes: an operator's `seen`. */
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(eventUri)
}

/**
 * What marks race efforts (segments/segment-leaderboards): one row per course segment of each race whose course grant is approved and not
 * revoked, still a race and not cancelled, with the race window. Written only by `refreshCourseHolds`.
 */
object CourseBoardHolds : Table("course_board_holds") {
    val eventUri = varchar("event_uri", 512)
    val segmentUri = varchar("segment_uri", 512)
    val startsAt = long("starts_at")
    val endsAt = long("ends_at")
    override val primaryKey = PrimaryKey(eventUri, segmentUri)
}

/**
 * An athlete's choice to be shown on a race's results (`feed.raceResultsOptIn`, segments/race-boards), from their `self` space only, one
 * row per record: they're shown while any row names the race. Used only to filter race boards and served only to them.
 */
object RaceOptIns : Table("race_opt_ins") {
    val uri = varchar("uri", 512)
    val origin = varchar("origin", 512)
    val athleteDid = varchar("athlete_did", 255)
    val eventUri = varchar("event_uri", 512)
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/**
 * A member's answer to a club event, from their own copy of the club's events space: their `community.lexicon.calendar.rsvp` and
 * `club.rsvpDetails`, both keyed with the event's key. [status] is null while only the details are indexed.
 */
object ClubRsvps : Table("club_rsvps") {
    val clubDid = varchar("club_did", 255)
    val eventRkey = varchar("event_rkey", 512)
    val authorDid = varchar("author_did", 255)
    /** A `CalendarRsvpStatus` value. */
    val status = varchar("status", 128).nullable()
    val paceGroup = varchar("pace_group", 64).nullable()
    /** When an answer of Going was first indexed, kept across answers: the waitlist's order. */
    val firstGoingAt = long("first_going_at").nullable()
    /**
     * They were on the event's waitlist when it was last worked out (`settleWaitlist`). Only to tell who came off it: the event's page
     * works the waitlist out each time.
     */
    val waiting = bool("waiting").default(false)
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(clubDid, eventRkey, authorDid)
}

/** Whether an answer is to the event beside it in a join: the key alone, saying nothing of who may see either. */
internal fun answersEvent(): Op<Boolean> = (ClubRsvps.clubDid eq ClubEvents.clubDid) and (ClubRsvps.eventRkey eq ClubEvents.rkey)

/**
 * A club event's last change, for each member who had answered Going or Maybe when it changed (clubs/club-updates): a newer one replaces
 * it. Whether it still holds and they may know of it is decided on every read (`api/InboxClubUpdates.kt`). Only ever served to [did].
 */
object InboxEventUpdates : Table("inbox_event_updates") {
    val did = varchar("did", 255)
    val clubDid = varchar("club_did", 255)
    val eventRkey = varchar("event_rkey", 512)
    /** A `ClubEventChange` value. */
    val change = varchar("event_change", 16)
    /** Its place in the Inbox: when the change was indexed, in epoch millis. */
    val sortAt = long("sort_at")
    override val primaryKey = PrimaryKey(did, clubDid, eventRkey)
}

/**
 * An attendee's activity linked to a club event (clubs/club-events "Recorded activities are linked to the event"), derived by the `event`
 * job. [visibility] is the activity's partner tier: the narrowest of its tier and its Start time and Map categories'.
 */
object ClubEventActivities : Table("club_event_activities") {
    val eventUri = varchar("event_uri", 512)
    val activityUri = varchar("activity_uri", 512)
    val clubDid = varchar("club_did", 255)
    val athleteDid = varchar("athlete_did", 255)
    val visibility = varchar("visibility", 16)
    val linkedAt = long("linked_at")
    override val primaryKey = PrimaryKey(eventUri, activityUri)
}

/** A member's private calendar feed for a club: only the token's SHA-256, as lower-case hex. Deleted when they leave. */
object ClubCalendarTokens : Table("club_calendar_tokens") {
    val clubDid = varchar("club_did", 255)
    val memberDid = varchar("member_did", 255)
    val tokenHash = varchar("token_hash", 64)
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(clubDid, memberDid)
}

/**
 * Athletes who told the AppView they have an `org.atgrp.inbox` (clubs/club-records, `club.notifyInbox`): only the fact and when it was last
 * told, never anything of the inbox. Served only through `club.getInboxes`, to a club's managers. Deleted with the account.
 */
object ClubInboxes : Table("club_inboxes") {
    val did = varchar("did", 255)
    val announcedAt = long("announced_at")
    override val primaryKey = PrimaryKey(did)
}

/** Each writer repo of a club's events space, at the revision its RSVPs were last read at. */
object ClubEventWriters : ClubSpaceWriters("club_event_writers")

/**
 * A club's labels (clubs/club-moderation): `com.atproto.label.record`s from the club's own copy of one of its spaces, keyed by that
 * record's space and key. [subjectUri] is a record's repo-style URI in [subjectSpace], the same space, or an account's DID ([subjectSpace]
 * null, from the members space only). Honoured only inside the club ([io.github.solcott.activitytracker.appview.api.clubLabelled],
 * [io.github.solcott.activitytracker.appview.api.clubAccountServed]).
 */
object ClubLabels : Table("club_labels") {
    val spaceUri = varchar("space_uri", 512)
    val rkey = varchar("rkey", 512)
    val clubDid = varchar("club_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    val subjectSpace = varchar("subject_space", 512).nullable()
    val value = varchar("val", 128)
    /** The subject version it names; null for any. */
    val cid = varchar("cid", 255).nullable()
    /** When the club created it, epoch millis. */
    val cts = long("cts")
    /** When it stops applying, epoch millis; null for never. */
    val exp = long("expires_at").nullable()
    val indexedAt = long("indexed_at")
    /** Why, when the club said: the reason most reporters gave (a `ModReasonType` value) and the rule's title the moderator named. */
    val reasonType = varchar("reason_type", ClubLabelReason.MAX_REASON_TYPE).nullable()
    val ruleTitle = varchar("rule_title", ClubLabelReason.MAX_RULE_LENGTH).nullable()
    override val primaryKey = PrimaryKey(spaceUri, rkey)
}

/** A club's `org.atgrp.labeler`: its value definitions as a JSON array, for each value's severity. */
object ClubLabelers : Table("club_labelers") {
    val clubDid = varchar("club_did", 255)
    val definitions = text("definitions").nullable()
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(clubDid)
}

/**
 * An organization club's application to look after trails (clubs/trail-stewards), its `club.stewardshipApplication` from its club space.
 * [subjects] is a JSON array of AT-URIs; the box is in 1e-7 degrees. [indexedAt] is when this version was indexed: a rewrite applies again.
 */
object StewardshipApplications : Table("stewardship_applications") {
    val clubDid = varchar("club_did", 255)
    val about = text("about")
    val relationship = text("relationship")
    val contact = varchar("contact", 2000)
    val areaMinLat = integer("area_min_lat").nullable()
    val areaMinLng = integer("area_min_lng").nullable()
    val areaMaxLat = integer("area_max_lat").nullable()
    val areaMaxLng = integer("area_max_lng").nullable()
    val subjects = text("subjects")
    /** `GrantRole.STEWARD` or `LAND_MANAGER`: what it applies to be. */
    val role = varchar("grant_role", 16).default("steward")
    /** For a land manager, the jurisdiction it names. */
    val jurisdiction = varchar("jurisdiction", 1000).nullable()
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(clubDid)
}

/**
 * An operator's decision on an organization's grant (clubs/trail-stewards, clubs/organization-accounts): operator data, like segment pins,
 * which outlives the application. Keyed by the organization's DID ([orgDid], its club's for a club-only organization); [clubDid] is the
 * club the operator confirmed to act for it. [state] is approved, rejected or suspended; [applicationIndexedAt] names the application
 * decided. [approvedAt] begins the current run of approval (the earlier steward wins a trail two cover); [domainFailingSince] is set while
 * the organization's handle isn't a verified domain of its own. A land manager's [boundary] is GeoJSON, its bounding box the area columns.
 */
object Stewardships : Table("stewardships") {
    val orgDid = varchar("org_did", 255)
    val clubDid = varchar("club_did", 255)
    val role = varchar("grant_role", 16).default("steward")
    val boundaryName = varchar("boundary_name", 1000).nullable()
    val boundarySource = varchar("boundary_source", 255).nullable()
    val boundary = text("boundary").nullable()
    val state = varchar("stewardship_state", 16)
    val areaMinLat = integer("area_min_lat").nullable()
    val areaMinLng = integer("area_min_lng").nullable()
    val areaMaxLat = integer("area_max_lat").nullable()
    val areaMaxLng = integer("area_max_lng").nullable()
    val applicationIndexedAt = long("application_indexed_at")
    val decidedAt = long("decided_at")
    val decidedBy = varchar("decided_by", 255)
    val approvedAt = long("approved_at").nullable()
    val domainFailingSince = long("domain_failing_since").nullable()
    override val primaryKey = PrimaryKey(orgDid)
}

/**
 * Public jurisdiction boundaries the segment importer stages from boundary datasets (`importer.putBoundaries`,
 * clubs/organization-accounts), which operators pick from as a land manager's on the admin site; no view serves them. [geometry] is GeoJSON
 * as staged, its bounding box the box columns in 1e-7 degrees.
 */
object BoundaryCandidates : Table("boundary_candidates") {
    val dataset = varchar("dataset", 64)
    val key = varchar("boundary_key", 64)
    val revision = varchar("revision", 64)
    val name = varchar("boundary_name", 1000)
    val kind = varchar("kind", 32)
    val geometry = text("geometry")
    val minLat = integer("min_lat")
    val minLng = integer("min_lng")
    val maxLat = integer("max_lat")
    val maxLng = integer("max_lng")
    val datasetTitle = varchar("dataset_title", 1000)
    val license = varchar("license", 64)
    val attribution = varchar("attribution", 1000).nullable()
    val stagedAt = long("staged_at")
    override val primaryKey = PrimaryKey(dataset, key)
}

/** The paths and segments a grant's approval names, by the organization's DID. */
object StewardshipSubjects : Table("stewardship_subjects") {
    val orgDid = varchar("org_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    override val primaryKey = PrimaryKey(orgDid, subjectUri)
}

/**
 * An account's `actor.organization` (clubs/organization-accounts), from its repo: its kind (`OrganizationKind`), about, contact and the
 * club it names as its staff ([clubDid]), a link that counts only while that club's [Clubs.orgDid] names the account back.
 */
object Organizations : Table("organizations") {
    val did = varchar("did", 255)
    val kind = varchar("kind", 32)
    val about = text("about").nullable()
    val contact = varchar("contact", 2000).nullable()
    val clubDid = varchar("club_did", 255).nullable()
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(did)
}

/** A class an operator set on an organization (`OrganizationClass`), counting only while its domain verifies. Operator data. */
object OrgClasses : Table("org_classes") {
    val did = varchar("did", 255)
    val orgClass = varchar("org_class", 16)
    val setBy = varchar("set_by", 255)
    val setAt = long("set_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * An operator's decision on a brand (clubs/organization-accounts): [domain] is the verified handle, lowercased, it was decided for, and
 * [decision] `approved` or `declined` (a revoke writes `declined`). Operator data; counted when read ([Brands]).
 */
object BrandReviews : Table("brand_reviews") {
    val did = varchar("did", 255)
    val domain = varchar("decided_domain", 255)
    val decision = varchar("decision", 16)
    val decidedBy = varchar("decided_by", 255)
    val decidedAt = long("decided_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * A club's trail update (segments/trail-updates), from its trails space, keyed by its repo-style URI. [expiresAt] is capped at 90 days
 * after it was created; [indexedAt], kept on a rewrite, dates it.
 */
object ClubTrailUpdates : Table("club_trail_updates") {
    val uri = varchar("uri", 512)
    val clubDid = varchar("club_did", 255)
    val status = varchar("status", 16).nullable()
    val reopensAt = long("reopens_at").nullable()
    /**
     * Its schedule (segments/trail-updates): its status applies only from [startsAt] (null: when it was indexed) to [endsAt] (null: its
     * expiry). Both null for an update without one.
     */
    val startsAt = long("starts_at").nullable()
    val endsAt = long("ends_at").nullable()
    val notice = text("notice").nullable()
    val createdAt = long("created_at")
    val expiresAt = long("expires_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

object ClubTrailUpdateSubjects : Table("club_trail_update_subjects") {
    val updateUri = varchar("update_uri", 512)
    val subjectUri = varchar("subject_uri", 512)
    override val primaryKey = PrimaryKey(updateUri, subjectUri)
}

object ClubTrailUpdateTags : Table("club_trail_update_tags") {
    val updateUri = varchar("update_uri", 512)
    val tag = varchar("tag", 32)
    override val primaryKey = PrimaryKey(updateUri, tag)
}

/** A trail update notice's photos in order, which `/img/club` serves from the club's trails space while the update is live. */
object ClubTrailUpdateBlobs : PhotoBlobTable("club_trail_update_blobs", recordColumn = "update_uri", didColumn = "club_did") {
    val updateUri: Column<String>
        get() = recordUri

    val clubDid: Column<String>
        get() = blobDid
}
