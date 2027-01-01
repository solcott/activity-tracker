package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.appview.ProfileSportRules
import io.github.solcott.activitytracker.appview.ops.ErrorSummary
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Duration.Companion.days
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Table

object Actors : Table("actors") {
    val did = varchar("did", 255)
    val handle = varchar("handle", 255)
    val displayName = text("display_name").nullable()
    val description = text("description").nullable()
    /** The mentions in [description] as [Comments.facets] holds a comment's. */
    val descriptionFacets = text("description_facets").nullable()
    val units = varchar("units", 16).nullable()
    val avatarCid = varchar("avatar_cid", 255).nullable()
    val avatarMime = varchar("avatar_mime", 64).nullable()
    val locality = text("locality").nullable()
    val region = text("region").nullable()
    val country = varchar("country", 2).nullable()
    val birthDate = varchar("birth_date", 10).nullable()
    val gender = text("gender").nullable()
    val weightGrams = long("weight_g").nullable()
    val heightMm = long("height_mm").nullable()
    /** `actor.defs#training` as JSON. */
    val training = text("training").nullable()
    /** `FollowPolicy.APPROVE`, or null for an open policy (the profile record had none, or a value we don't know). */
    val followPolicy = varchar("follow_policy", 16).nullable()
    /**
     * Whose mentions of the athlete count (graph/mention-policy): a known `MentionPolicy`, `mutuals` for a value we don't know, or null
     * while their profile states none, when the default is worked out as it's read (`api/Mentions.kt`).
     */
    val mentionPolicy = varchar("mention_policy", 16).nullable()
    /** The profile record's `sports` as a JSON array of tokens, clamped ([ProfileSportRules.encodeSports]); null when it lists none. */
    val sports = text("sports").nullable()
    /** The profile record's `createdAt`, epoch ms: when the athlete says they joined. Shown, never used for ordering. */
    val profileCreatedAt = long("profile_created_at").nullable()
    val indexedAt = long("indexed_at")
    /** When the athlete's `app.bsky.graph.block` records were last backfilled from their repo; null until then. */
    val bskyBlocksSyncedAt = long("bsky_blocks_synced_at").nullable()
    /** The profile record's `hideWhenSignedOut` (profile/signed-out-visibility): hidden from every query without a viewer. */
    val signedOutHidden = bool("signed_out_hidden").default(false)
    /** Whether their `app.bsky.actor.profile` carries the `!no-unauthenticated` self-label: hidden signed out as [signedOutHidden] is. */
    val bskyNoUnauthenticated = bool("bsky_no_unauthenticated").default(false)
    /** When their `app.bsky.actor.profile` was last read from their repo for its self-labels; null until then. */
    val bskyProfileSyncedAt = long("bsky_profile_synced_at").nullable()
    /** The `#account` status while the account isn't active (`takendown`, `suspended`, `deactivated`); null while it is. */
    val status = varchar("status", 32).nullable()
    /** When [handle] is next checked both ways (identity/handle-verification), in epoch ms; null means due now. */
    val handleCheckDueAt = long("handle_check_due_at").nullable()
    /** Whether the account has an `actor.profile`: only then are its shared activities indexed (feed/formy-activities). */
    val hasProfile = bool("has_profile").default(false)
    /** When its existing shared activities were queued to be read from its repo; null until then, and again once its profile goes. */
    val formyBackfillQueuedAt = long("formy_backfill_queued_at").nullable()
    /** When a run that read its shared activities and profile succeeded; null until then, and again once its profile goes (V106). */
    val formyBackfilledAt = long("formy_backfilled_at").nullable()
    /**
     * Shared activity backfills queued since its profile appeared without a run that succeeded (V107); 0 again on success or once it goes.
     */
    val formyBackfillAttempts = integer("formy_backfill_attempts").default(0)
    /** When its shared activities are due to be queued again after a failed run, the pause doubling per attempt (V107); null means now. */
    val formyBackfillRetryAt = long("formy_backfill_retry_at").nullable()
    override val primaryKey = PrimaryKey(did)
}

/**
 * Other apps' `space.for-my.activity` records in the repos of athletes with a profile (feed/formy-activities), from the repo only: [record]
 * is the record held to its lexicon (`FormyRecords.sanitize`) as JSON, [sport] and [subSport] ours (`FormySports`), times in epoch ms as
 * for [Activities]. [pairedWith] is the athlete's own activity the same-workout rules pair it with (`FormyMatch`), which hides it from
 * every view.
 */
object FormyActivities : Table("formy_activities") {
    val uri = varchar("uri", 512)
    val authorDid = varchar("author_did", 255)
    val rkey = varchar("rkey", 512)
    /** The athlete's `feed.activity` URI at the same rkey: while it's indexed, at any tier, this row isn't served. */
    val activityUri = varchar("activity_uri", 512)
    val cid = varchar("cid", 255)
    val record = text("record")
    val sport = varchar("sport", 64)
    val subSport = varchar("sub_sport", 64).nullable()
    val startedAt = long("started_at")
    val dayPrecision = bool("day_precision")
    val postedAt = long("posted_at")
    val endedAt = long("ended_at")
    val sortAt = long("sort_at")
    val clientId = varchar("client_id", 2048).nullable()
    val pairedWith = varchar("paired_with", 512).nullable()
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/**
 * An rkey whose shared record another app wrote was deleted while one of the athlete's activities held it (feed/formy-adoption): what
 * `feed.getSharedCoreDeletes` lists for the athlete's client to confirm and follow. Dropped when the record returns, the activity goes, or
 * after [io.github.solcott.activitytracker.appview.index.CORE_DELETE_TTL].
 */
object FormyCoreDeletes : Table("formy_core_deletes") {
    val authorDid = varchar("author_did", 255)
    val rkey = varchar("rkey", 512)
    val seenAt = long("seen_at")
    override val primaryKey = PrimaryKey(authorDid, rkey)
}

object Activities : Table("activities"), PlacedRow {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    val record = text("record")
    val sport = varchar("sport", 64)
    val subSport = varchar("sub_sport", 64).nullable()
    val startedAt = long("started_at")
    /** The timeline's feed position (feed/timeline-order): the earlier of [postedAt] and 5 days after [endedAt] (`index/FeedPosition`). */
    val sortAt = long("sort_at")
    /** When it was posted (`createdAt`), capped at when it was indexed. */
    val postedAt = long("posted_at")
    /** Its start plus its elapsed time, from this row's own record. */
    val endedAt = long("ended_at")
    val indexedAt = long("indexed_at")
    /** Its `importBatch`, kept only when it is a TID (feed/import-cards). */
    val importBatch = varchar("import_batch", 13).nullable()
    /** The athlete's own activity this one is another recording of; null for an activity in its own right. */
    val recordingOf = varchar("recording_of", 512).nullable()
    /** Another athlete's activity this one claims to copy (`copyOf`, feed/activity-invites); paired only through an invite. */
    val copyOf = varchar("copy_of", 512).nullable()
    /** Its `clubsHidden`: kept off every club feed (clubs/club-feed). */
    val clubsHidden = bool("clubs_hidden").default(false)
    /** The [io.github.solcott.activitytracker.lexicon.app.Visibility] it's served at: its tier space's key, or public for the repo. */
    override val visibility = varchar("visibility", 16).default(Visibility.PUBLIC)
    /** Where the row came from: [Origins.REPO] or the tier space's URI. Only that origin's delete removes it. */
    override val origin = varchar("origin", 512).default(Origins.REPO)
    // The record's core summary fields gear usage totals (`index/ActivitySummary`); nullable only for rows from before V36.
    /** Seconds. */
    val elapsedTime = long("elapsed_time").nullable()
    /** Seconds. */
    val movingTime = long("moving_time").nullable()
    /** Meters. */
    val distance = long("distance").nullable()
    /** Meters. */
    val elevationGain = long("elevation_gain").nullable()
    /** Meters. */
    val elevationLoss = long("elevation_loss").nullable()
    /** Seconds: `dive.bottomTime`. */
    val diveBottomTime = long("dive_bottom_time").nullable()
    /** The epoch day of the local start date: [startedAt] shifted by the record's `utcOffset`. */
    val startedOn = long("started_on").nullable()
    /** The year of [startedOn]. */
    val startedYear = integer("started_year").nullable()
    /** Its club sport (`ClubStatSport`, clubs/club-stats), from [sport] and [subSport]; null only until the stats backfill fills it. */
    val statSport = varchar("stat_sport", 16).nullable()
    override val primaryKey = PrimaryKey(uri)
}

/**
 * Activities whose athlete moved their start to another moment (feed/time-correction, `index/ActivityMoves.kt`), derived from the record
 * and every tier's details. It says more than a viewer may see, so nothing here is served to anyone but the athlete.
 */
object ActivityMoves : Table("activity_moves") {
    val activityUri = varchar("activity_uri", 512)
    val authorDid = varchar("author_did", 255)
    /** When it was recorded; null for a combined activity holding a moved recording. */
    val recordedAt = long("recorded_at").nullable()
    override val primaryKey = PrimaryKey(activityUri)
}

/**
 * A combined activity's claim on a member ([io.github.solcott.activitytracker.lexicon.app.ActivityRecord.combined]), one row per listed
 * member of the author's own. Whether it counts is checked at read time (`Views.validMembers`).
 */
object ActivityMembers : Table("activity_members") {
    val memberUri = varchar("member_uri", 512)
    val combinedUri = varchar("combined_uri", 512)
    val authorDid = varchar("author_did", 255)
    override val primaryKey = PrimaryKey(memberUri, combinedUri)
}

/**
 * An athlete's segment settings (`actor.segmentPrefs`), from their `self` space. Segment tracks are used only while [matching]; while
 * [hideFromLeaderboards], no leaderboard lists them. Never served.
 */
object SegmentPrefs : Table("segment_prefs") {
    val did = varchar("did", 255)
    val matching = bool("matching")
    val updatedAt = long("updated_at")
    val hideFromLeaderboards = bool("hide_from_leaderboards").default(false)
    override val primaryKey = PrimaryKey(did)
}

/**
 * An athlete's leaderboard brackets (`actor.leaderboardBrackets`), from their `self` space, while they've chosen age, weight and gender
 * boards. Each bracket is null when absent or unknown. Used only to filter leaderboards; never served.
 */
object LeaderboardBrackets : Table("leaderboard_brackets") {
    val did = varchar("did", 255)
    val ageGroup = varchar("age_group", 16).nullable()
    val weightClass = varchar("weight_class", 16).nullable()
    val gender = varchar("gender", 16).nullable()
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * An athlete's segment track (`feed.segmentTrack`): an activity's track trimmed by their privacy zones, from their `self` space. Its points
 * stay in the blob at [dataCid], read only while their [SegmentPrefs.matching] is on ([usableSegmentTracks]) or their [GroupPrefs.mode] is
 * ([groupableTracks]), each purpose only under its own; never served.
 */
object SegmentTracks : Table("segment_tracks") {
    val uri = varchar("uri", 512)
    val authorDid = varchar("author_did", 255)
    val activityUri = varchar("activity_uri", 512)
    val dataCid = varchar("data_cid", 255)
    val zonesRevision = varchar("zones_revision", 32).nullable()
    val indexedAt = long("indexed_at")
    /** The athlete excluded the activity from leaderboards; it keeps its efforts. Never served. */
    val leaderboardExcluded = bool("leaderboard_excluded").default(false)
    /** The athlete left the group on the activity (feed/group-activities): it's paired with no one. Never served. */
    val groupExcluded = bool("group_excluded").default(false)
    override val primaryKey = PrimaryKey(uri)
}

/**
 * An athlete's grouping choice (`actor.groupPrefs`, feed/group-activities), from their `self` space: a `GroupMode` value, an unknown one
 * stored as it came and counting as off. Never served.
 */
object GroupPrefs : Table("group_prefs") {
    val did = varchar("did", 255)
    val mode = varchar("mode", 16)
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * Two athletes' activities done together (feed/group-activities), matched from their groupable segment tracks ([groupableTracks]).
 * [activityA] sorts before [activityB], so a pair has one row. Each side's visibility is its partner tier: the narrowest of its activity's
 * tier and its Start time and Map categories', kept current by `tiers` jobs. Served only through `hydrate`, which checks the pair rule and
 * the viewer's access again.
 */
object ActivityGroupPairs : Table("activity_group_pairs") {
    val activityA = varchar("activity_a", 512)
    val activityB = varchar("activity_b", 512)
    val authorA = varchar("author_a", 255)
    val authorB = varchar("author_b", 255)
    val visibilityA = varchar("visibility_a", 16)
    val visibilityB = varchar("visibility_b", 16)
    val matchedAt = long("matched_at")
    override val primaryKey = PrimaryKey(activityA, activityB)
}

/**
 * An athlete's invite of a follower to their own activity (`feed.activityInvite`, feed/activity-invites), from their `self` space only,
 * keyed by its rkey ([io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord.rkey]). Whether it counts (a follow, no block,
 * among the first 20) is checked when read (`inviteLive`). Served only to the inviter and the invitee.
 */
object ActivityInvites : Table("activity_invites") {
    val inviterDid = varchar("inviter_did", 255)
    val rkey = varchar("rkey", 512)
    val activityUri = varchar("activity_uri", 512)
    val inviteeDid = varchar("invitee_did", 255)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(inviterDid, rkey)
}

/**
 * An invite's activity and the invitee's first copy of it (feed/activity-invites), apart from matched pairs ([ActivityGroupPairs]) so
 * nothing that drops those touches these. Each side's visibility is its partner tier, as there. Served only through `partnersOf`, which
 * checks the invite pair rule and the viewer's access again.
 */
object ActivityInvitePairs : Table("activity_invite_pairs") {
    val originalUri = varchar("original_uri", 512)
    val copyUri = varchar("copy_uri", 512)
    val inviterDid = varchar("inviter_did", 255)
    val inviteeDid = varchar("invitee_did", 255)
    val inviteRkey = varchar("invite_rkey", 512)
    val originalVisibility = varchar("original_visibility", 16)
    val copyVisibility = varchar("copy_visibility", 16)
    val pairedAt = long("paired_at")
    override val primaryKey = PrimaryKey(originalUri, copyUri)
}

/**
 * Each new or re-lined segment a creator had indexed (segments/segment-records), by when: what the daily limit counts, so deleting a
 * segment doesn't free its slot. Pruned past the window as new rows arrive, and dropped with the account.
 */
object SegmentCreations : Table("segment_creations") {
    val authorDid = varchar("author_did", 255)
    val segmentUri = varchar("segment_uri", 512)
    val createdAt = long("created_at")
}

/**
 * A table of lines with their bounding box, in degrees × 10^7, and where their data came from: [Segments], [Paths] and
 * [SegmentCandidateRows]. Each declares these columns under the same names.
 */
open class BoxedLineTable(name: String) : Table(name) {
    val minLatE7 = integer("min_lat_e7")
    val maxLatE7 = integer("max_lat_e7")
    val minLngE7 = integer("min_lng_e7")
    val maxLngE7 = integer("max_lng_e7")
    val dataSource = varchar("data_source", 64)
    val license = varchar("license", 64)
}

/** A segment (`feed.segment`), indexed from its creator's repo only. [distanceM] and the bounding box are computed from [line]. */
object Segments : BoxedLineTable("segments") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val name = varchar("segment_name", 1000)
    /** A [io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup] value. */
    val sport = varchar("sport", 64)
    /** A known [io.github.solcott.activitytracker.lexicon.app.SegmentKind] value: a record with none is a run. */
    val kind = varchar("kind", 16).default(SegmentKind.RUN)
    /**
     * A known [io.github.solcott.activitytracker.lexicon.app.TrackType] value on a segment of kind track (segments/lap-tracks), paired with
     * its sport group; null for every other kind.
     */
    val trackType = varchar("track_type", 16).nullable()
    /** The record's precision-6 encoded polyline. */
    val line = text("line")
    /** The record as indexed: the shared `AtJson` model, re-encoded with only the fields it knows. */
    val record = text("record")
    val distanceM = long("distance_m")
    /** When this version was indexed. */
    val indexedAt = long("indexed_at")
    /** A [io.github.solcott.activitytracker.lexicon.app.SegmentStatus] value, derived here and never read from the record. */
    val status = varchar("status", 16)
    /** The earlier segment this one duplicates, when [status] is duplicate. */
    val duplicateOf = varchar("duplicate_of", 512).nullable()
    /** When the segment was first indexed, never changed by an edit: which of two segments came first. */
    val firstIndexedAt = long("first_indexed_at")
    /**
     * The segment naming this one's segment group (segments/segment-groups): the earliest-indexed live segment of its kind whose line it
     * follows either way, or itself. Null until a segment indexed before segment groups is given one, which reads as itself (`groupKey`).
     */
    val groupUri = varchar("group_uri", 512).nullable()
    /**
     * The name every view serves (segments/segment-names): its latest adopted [SegmentNameProposals] row still in effect, else [name] (the
     * record's, the original). Recomputed by `recomputeCurrentName`.
     */
    val currentName = varchar("current_name", 1000)
    /**
     * Each trail detail's latest adopted community value still in effect (segments/trail-detail-suggestions), a JSON list of
     * `CommunityValue`s; null when none. Recomputed by `recomputeTrailCommunity`.
     */
    val trailCommunity = text("trail_community").nullable()
    /**
     * Meters climbed along [line] by smoothed terrain heights (segments/segment-elevation); null when the tiles don't cover it or it isn't
     * sampled yet.
     */
    val terrainGainM = long("terrain_gain_m").nullable()
    val terrainLossM = long("terrain_loss_m").nullable()
    /**
     * The smoothed terrain heights behind [terrainGainM], evenly spaced from the line's start to its end, in decimeters and
     * comma-separated; null exactly when [terrainGainM] is.
     */
    val terrainProfile = text("terrain_profile").nullable()
    /**
     * The steepest absolute grade over about 50 m of the smoothed terrain behind [terrainProfile], in tenths of a percent; null exactly
     * when [terrainProfile] is, or when it was sampled before this was.
     */
    val terrainMaxGrade = integer("terrain_max_grade").nullable()
    /**
     * The median across [effortAthletes] athletes of each one's median effort gain; null when no effort has elevation. Never per effort.
     */
    val effortGainM = long("effort_gain_m").nullable()
    val effortLossM = long("effort_loss_m").nullable()
    /**
     * How many distinct athletes have efforts with elevation here; the view serves the effort values only once it reaches the threshold.
     */
    val effortAthletes = integer("effort_athletes").default(0)
    override val primaryKey = PrimaryKey(uri)
}

/**
 * Operators' pins on a segment (segments/segment-pins): one row per segment and [kind] (`SegmentPinKind`), beating the derived status or
 * current name, kept when the segment's record is deleted. Operator data: never in a record, a space or an XRPC response.
 */
object SegmentPinRows : Table("segment_pins") {
    val segmentUri = varchar("segment_uri", 512)
    val kind = varchar("kind", 16)
    /** For a status pin: active, archived or duplicate. */
    val status = varchar("status", 16).nullable()
    /** For a duplicate pin, the segment it duplicates. */
    val duplicateOf = varchar("duplicate_of", 512).nullable()
    /** For a name pin, the name, trimmed. */
    val name = varchar("pinned_name", 1000).nullable()
    /** For a name pin taken from a proposal, the proposal and its proposer, whose labels end the pin's effect. */
    val proposalUri = varchar("proposal_uri", 512).nullable()
    val proposerDid = varchar("proposer_did", 255).nullable()
    /** For a status pin, the derived status at pin time, or as a change of line, sport or kind derived it since: unpinning starts here. */
    val priorStatus = varchar("prior_status", 16).nullable()
    /** The operator's DID. */
    val pinnedBy = varchar("pinned_by", 255)
    val pinnedAt = long("pinned_at")
    val note = varchar("note", 500).nullable()
    override val primaryKey = PrimaryKey(segmentUri, kind)
}

/**
 * A table of proposals locals vote on (segments/segment-names, segments/trail-detail-suggestions): the record and the version votes count
 * for, what it proposes for, and its lifecycle. [state] (in the column [stateColumn]) is a `ProposalState` value. An adopted proposal whose
 * record was deleted keeps its row with [recordGone] set.
 */
abstract class ProposalRows(name: String, stateColumn: String) : Table(name) {
    /** Who proposed it. */
    abstract val author: Column<String>
    val uri = varchar("uri", 512)
    /** The version votes count for. */
    val cid = varchar("cid", 255)
    val segmentUri = varchar("segment_uri", 512)
    val state = varchar(stateColumn, 16)
    /** When it was accepted, or last edited. */
    val openedAt = long("opened_at")
    val closedAt = long("closed_at").nullable()
    /** The counted totals when it closed. */
    val finalUp = integer("final_up").nullable()
    val finalDown = integer("final_down").nullable()
    val recordGone = bool("record_gone").default(false)
    override val primaryKey = PrimaryKey(uri)
}

/** An accepted `feed.segmentNameProposal` (segments/segment-names), from its proposer's repo. */
object SegmentNameProposals : ProposalRows("segment_name_proposals", stateColumn = "proposal_state") {
    val proposerDid = varchar("proposer_did", 255)
    val name = varchar("proposed_name", 1000)
    override val author: Column<String>
        get() = proposerDid
}

/**
 * A `feed.post` (feed/posts), from its author's repo or their followers or mutuals space; the narrowest copy is the row, as for
 * [Activities]. [proposalUri] is the proposal it shares, joined when served, so a post is served only while that proposal is indexed.
 */
object Posts : Table("posts"), PlacedRow {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    val record = text("record")
    /** The shared proposal; null on a quote. */
    val proposalUri = varchar("proposal_uri", 512).nullable()
    /** The quoted post (feed/quote-posts); null on a post sharing a proposal. */
    val quotedUri = varchar("quoted_uri", 512).nullable()
    val quotedCid = varchar("quoted_cid", 255).nullable()
    val text = varchar("post_text", 10_000).nullable()
    /** The mentions in [text] as [Comments.facets] holds a comment's. */
    val facets = text("facets").nullable()
    /** As the record gives it. */
    val createdAt = long("created_at")
    /** The feed position (feed/timeline-order): [createdAt] capped at when it was first indexed. */
    val sortAt = long("sort_at")
    val indexedAt = long("indexed_at")
    override val visibility = varchar("visibility", 16).default(Visibility.PUBLIC)
    /** [Origins.REPO] or the tier space's URI. */
    override val origin = varchar("origin", 512).default(Origins.REPO)
    override val primaryKey = PrimaryKey(uri)
}

/**
 * A quote's chain (feed/quote-posts): the post at [depth] 1 is the one [postUri] quotes, at 2 the one that quotes, and so on, up to
 * [MAX_DEPTH]. Kept by the indexer (`index/PostIndex.kt`); a post's rows outlive its row, and are rebuilt when it's indexed again.
 */
object PostQuoteChains : Table("post_quote_chains") {
    val postUri = varchar("post_uri", 512)
    val ancestorUri = varchar("ancestor_uri", 512)
    val depth = integer("chain_depth")
    override val primaryKey = PrimaryKey(postUri, depth)

    /** The deepest chain served is [MAX_SERVED]; one row deeper marks a quote too far from its first post. */
    const val MAX_SERVED = 8
    const val MAX_DEPTH = MAX_SERVED + 1
}

/** A `feed.segmentNameVote` from its voter's `interactions` space, on the proposal version [proposalCid]. Never served. */
object SegmentNameVotes : Table("segment_name_votes") {
    val uri = varchar("uri", 512)
    val voterDid = varchar("voter_did", 255)
    val proposalUri = varchar("proposal_uri", 512)
    val proposalCid = varchar("proposal_cid", 255)
    val up = bool("vote_up")
    /** When this version was indexed: of a voter's votes on one proposal, the latest counts. */
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** A `feed.trailDetailSuggestion` (segments/trail-detail-suggestions), from its author's repo. */
object TrailDetailSuggestions : ProposalRows("trail_detail_suggestions", stateColumn = "suggestion_state") {
    val authorDid = varchar("author_did", 255)
    /** A [io.github.solcott.activitytracker.lexicon.app.TrailDetail] name. */
    val detail = varchar("detail", 32)
    /** Only the detail's fields, as a `TrailAttributes` JSON object. */
    val value = text("detail_value")
    override val author: Column<String>
        get() = authorDid
}

/**
 * A `feed.trailDetailVote` (segments/trail-detail-suggestions), from its voter's interactions space: on a suggestion ([suggestionUri]), or
 * a confirmation of a segment's [detail] holding [value].
 */
object TrailDetailVotes : Table("trail_detail_votes") {
    val uri = varchar("uri", 512)
    val voterDid = varchar("voter_did", 255)
    val suggestionUri = varchar("suggestion_uri", 512).nullable()
    val suggestionCid = varchar("suggestion_cid", 255).nullable()
    val segmentUri = varchar("segment_uri", 512).nullable()
    val detail = varchar("detail", 32).nullable()
    /** The confirmed value, normalized `TrailAttributes` JSON. */
    val value = text("detail_value").nullable()
    /** A [io.github.solcott.activitytracker.lexicon.app.TrailDetailVoteDirection] value. */
    val direction = varchar("direction", 16)
    /** When this version was indexed: of a voter's votes on one subject, the latest counts. */
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** Trail reports (`feed.trailReport`, segments/trail-reports), indexed from repos only. */
object TrailReports : Table("trail_reports") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val segmentUri = varchar("segment_uri", 512)
    val note = text("note").nullable()
    /** The mentions in [note] as [Comments.facets] holds a comment's. */
    val facets = text("facets").nullable()
    /** Whether it holds a known tag, so only these count toward conditions. */
    val hasConditions = bool("has_conditions")
    /** When first indexed, epoch milliseconds, which dates it; a rewrite keeps it. */
    val indexedAt = long("indexed_at")
    /** [indexedAt]'s UTC date, `YYYY-MM-DD`, for the per-day limit. */
    val dayUtc = varchar("day_utc", 10)
    /** The organization club it was posted for (clubs/trail-stewards), shown as the club's only while its author may post for it. */
    val clubDid = varchar("club_did", 255).nullable()
    override val primaryKey = PrimaryKey(uri)
}

/** Each trail report's known condition tags. */
object TrailReportTags : ReportTagTable("trail_report_tags")

/** Each trail report's photos in order, which `/img/media` serves while the report and its author are served. */
object TrailReportBlobs : PhotoBlobTable("trail_report_blobs", recordColumn = "report_uri", didColumn = "author_did") {
    val reportUri: Column<String>
        get() = recordUri

    val authorDid: Column<String>
        get() = blobDid
}

/**
 * A record's photos in order ([TrailReportBlobs], [ClubTrailUpdateBlobs]): the record's URI in [recordColumn], the DID whose blobs they are
 * in [didColumn], each table naming those two its own way.
 */
open class PhotoBlobTable(name: String, recordColumn: String, didColumn: String) : Table(name) {
    val recordUri = varchar(recordColumn, 512)
    val sortIndex = integer("sort_index")
    val blobDid = varchar(didColumn, 255)
    val cid = varchar("cid", 255)
    val mimeType = varchar("mime_type", 64)
    val alt = text("alt").nullable()
    val width = integer("width").nullable()
    val height = integer("height").nullable()
    override val primaryKey = PrimaryKey(recordUri, sortIndex)
}

/** A trail or road (`feed.path`, segments/segment-paths), indexed only from the segment importer's repo. */
object Paths : BoxedLineTable("paths") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    /** A [io.github.solcott.activitytracker.lexicon.app.PathKind] value. */
    val kind = varchar("kind", 16)
    val name = varchar("path_name", 1000)
    /** The record's line pieces, precision-6 encoded polylines, one per line (no encoded polyline holds a newline). */
    val lines = text("lines")
    val lengthM = long("length_m")
    val attribution = varchar("attribution", 1000).nullable()
    val indexedAt = long("indexed_at")
    /** The sport groups it is open to, comma-separated; null for any, as a road. */
    val sports = varchar("sports", 255).nullable()
    /** Its record's `trail` (segments/trail-attributes), AtJson-encoded and cleaned; null when nothing is known. */
    val trail = text("trail").nullable()
    /**
     * Its record's credits for pieces of [lines] from other sources (segments/segment-paths), AtJson-encoded, only those naming pieces
     * [lines] holds and none an earlier one names; null when none.
     */
    val credits = text("credits").nullable()
    /**
     * Whether terrain covered every piece of [lines] when last sampled (segments/path-profile); false until then, and when a piece wasn't
     * covered, so tiles added later are tried again.
     */
    val terrainComplete = bool("terrain_complete").default(false)

    /**
     * Its record's official description, cleaned, and photo, its blob in the importer's repo, each with its credit (segments/path-media);
     * null for none.
     */
    val media = OfficialMediaColumns(this)
    /** A river path's USGS monitoring location (segments/whitewater-sections), from its record; null for none or another kind. */
    val riverUsgsSite = varchar("river_usgs_site", 32).nullable()
    /** Its runnable range in litres per second, from its record; both null without one. */
    val riverRunnableFromLps = long("river_runnable_from_lps").nullable()
    val riverRunnableToLps = long("river_runnable_to_lps").nullable()
    override val primaryKey = PrimaryKey(uri)
}

/** Each covered [Paths] line piece's terrain profile (segments/path-profile), replaced whole each time the path is sampled. */
object PathTerrain : Table("path_terrain") {
    val pathUri = varchar("path_uri", 512)
    /** The piece's index in [Paths.lines]. */
    val piece = integer("piece")
    /** Smoothed heights in decimeters, comma-separated, evenly spaced from the piece's start to its end. */
    val profileDm = text("profile_dm")
    val lengthM = long("length_m")
    /** The piece's own climb and descent, counted alone; the path's are counted over its pieces joined up when served (`climbOf`). */
    val gainM = long("gain_m")
    val lossM = long("loss_m")
    /** The steepest absolute grade in tenths of a percent. */
    val maxGrade = integer("max_grade")
    override val primaryKey = PrimaryKey(pathUri, piece)
}

/** The 0.01° cells each [Paths] line piece passes through, as [SegmentCellIndex] for segments. */
object PathCellIndex : Table("path_cells") {
    val cell = long("cell")
    val pathUri = varchar("path_uri", 512)
    override val primaryKey = PrimaryKey(cell, pathUri)
}

/** Which run segments lie on which path (`PathOverlap`), whatever their status; queries keep only live ones. */
object PathSegments : Table("path_segments") {
    val pathUri = varchar("path_uri", 512)
    val segmentUri = varchar("segment_uri", 512)
    override val primaryKey = PrimaryKey(pathUri, segmentUri)
}

/**
 * The importer's segments a path names, in its sections or outside them (segments/segment-paths), by URI whether or not the segment is
 * indexed yet; a named segment lies on the path once it follows it as far as any segment must. Replaced with the path, dropped with it.
 */
object PathMembers : Table("path_members") {
    val pathUri = varchar("path_uri", 512)
    val segmentUri = varchar("segment_uri", 512)
    override val primaryKey = PrimaryKey(pathUri, segmentUri)
}

/** Run segments whose paths are worked out once again (segments/segment-paths), drained by the path-repath worker. */
object PathRepaths : Table("path_repaths") {
    val segmentUri = varchar("segment_uri", 512)
    override val primaryKey = PrimaryKey(segmentUri)
}

/**
 * The sections of a trail path (segments/segment-paths): each importer segment named after one, by URI, with the section's name and place
 * in the path record. A segment is in at most one section of a path.
 */
object PathSectionSegments : Table("path_section_segments") {
    val pathUri = varchar("path_uri", 512)
    val segmentUri = varchar("segment_uri", 512)
    val sectionName = varchar("section_name", 1000)
    val sectionOrder = integer("section_order")
    override val primaryKey = PrimaryKey(pathUri, segmentUri)
}

/**
 * The official description and photo of a [PathSectionSegments] section, by its place in the path's record (segments/path-media), from the
 * agency trail folded into it; a section without media has no row. Replaced with the path's sections and dropped with the path.
 */
object PathSectionMedia : Table("path_section_media") {
    val pathUri = varchar("path_uri", 512)
    val sectionOrder = integer("section_order")
    val authorDid = varchar("author_did", 255)
    val media = OfficialMediaColumns(this)
    override val primaryKey = PrimaryKey(pathUri, sectionOrder)
}

/** The [io.github.solcott.activitytracker.location.SegmentCells] each segment's line passes through. */
object SegmentCellIndex : Table("segment_cells") {
    val cell = long("cell")
    val segmentUri = varchar("segment_uri", 512)
    override val primaryKey = PrimaryKey(cell, segmentUri)
}

/**
 * A site of a known [kind] (`feed.site`, or a `feed.diveSite` not yet moved, as kind dive; sites/site-records), indexed from its creator's
 * repo only. [status] is derived here and never read from the record; [currentName] is what every view serves (sites/site-names), [name]
 * the record's, the original. [record] holds it as a `feed.site`, whichever [collection] it was read from.
 */
object Sites : Table("sites") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val name = varchar("site_name", 1000)
    val currentName = varchar("current_name", 1000)
    /** The record as indexed: the shared `AtJson` model, re-encoded with only the fields it knows. */
    val record = text("record")
    val latE7 = integer("lat_e7")
    val lngE7 = integer("lng_e7")
    val radiusM = integer("radius_m")
    val dataSource = varchar("data_source", 64)
    val license = varchar("license", 64)
    /** A [io.github.solcott.activitytracker.lexicon.app.SegmentStatus] value. */
    val status = varchar("status", 16)
    /** The earlier site this one duplicates, when [status] is duplicate. */
    val duplicateOf = varchar("duplicate_of", 512).nullable()
    /** When the site was first indexed, never changed by an edit: which of two sites came first. */
    val firstIndexedAt = long("first_indexed_at")
    val indexedAt = long("indexed_at")
    /** A known `feed.defs#siteKind` (sites/site-kinds): sites of other kinds aren't indexed. */
    val kind = varchar("kind", 32)
    /** The collection the record was read from: `feed.site`, or a `feed.diveSite` not yet moved (sites/site-moves). */
    val collection = varchar("collection", 128)
    /** The record's elevation in whole metres, for a summit or pass (sites/summits); null otherwise or when unknown. */
    val elevationM = integer("elevation_m").nullable()
    override val primaryKey = PrimaryKey(uri)
}

/**
 * A `feed.diveSite` moved to a `feed.site` under the same rkey (sites/site-moves): [oldUri], which every lookup resolves to [newUri]. The
 * old record's later delete removes nothing.
 */
object SiteMoves : Table("site_moves") {
    val oldUri = varchar("old_uri", 512)
    val newUri = varchar("new_uri", 512)
    val movedAt = long("moved_at")
    override val primaryKey = PrimaryKey(oldUri)
}

/** The cells (`SegmentCells`) a site's radius touches. */
object SiteCells : Table("site_cells") {
    val cell = long("cell")
    val siteUri = varchar("site_uri", 512)
    override val primaryKey = PrimaryKey(cell, siteUri)
}

/** A creator's new sites of every kind, for the daily limit; a delete doesn't touch it, and a move isn't new. */
object SiteCreations : Table("site_creations") {
    val authorDid = varchar("author_did", 255)
    val siteUri = varchar("site_uri", 512)
    val createdAt = long("created_at")
}

/**
 * An activity's visit to a site (sites/site-visits), matched from its usable segment track: derived private data, served only to viewers
 * admitted to [visibility], the narrowest of the activity's and its Map category's. The dive's conditions are copied with [diveTier], its
 * Dive category's tier, and served only to viewers admitted to that too. At most one per activity.
 */
object SiteVisits : Table("site_visits"), ActivityTierRow {
    override val activityUri = varchar("activity_uri", 512)
    val siteUri = varchar("site_uri", 512)
    val trackUri = varchar("track_uri", 512)
    override val authorDid = varchar("author_did", 255)
    override val visibility = varchar("visibility", 16)
    /** The dive's local date, `YYYY-MM-DD`. */
    val startedOn = varchar("started_on", 10)
    /** Tenths of a degree Celsius. */
    val minTemperature = long("min_temperature").nullable()
    /** Centimeters. */
    val visibilityCm = long("visibility_cm").nullable()
    /** Centimeters. */
    val maxDepthCm = long("max_depth_cm").nullable()
    /**
     * The tier the conditions are served at: a dive's Dive category tier. A visit to a site of any other kind has no conditions, and this
     * is its own [visibility].
     */
    val diveTier = varchar("dive_tier", 16)
    /** Seconds into the track when a summit or pass was first reached (sites/summits); null for a visit by entry, a dive's. */
    val reachedS = long("reached_s").nullable()
    /** Seconds the track spent inside a surf spot it visits by dwell (sites/water-spots); null for any other visit. */
    val insideS = long("inside_s").nullable()
    override val primaryKey = PrimaryKey(activityUri, siteUri)
}

/**
 * The live crags within 2 km of an activity's usable segment track (sites/crags), with whole metres from each centre to the track and
 * whether the dwell rule chose it, written by the matcher's `track` job and served only to the activity's athlete (`getActivityCrags`).
 * Dropped with the track's other segment use (`index/SegmentUse.kt`).
 */
object ActivityCrags : Table("activity_crags") {
    val activityUri = varchar("activity_uri", 512)
    val siteUri = varchar("site_uri", 512)
    val trackUri = varchar("track_uri", 512)
    val authorDid = varchar("author_did", 255)
    val distanceM = integer("distance_m")
    val chosen = bool("chosen")
    override val primaryKey = PrimaryKey(activityUri, siteUri)
}

/**
 * Each indexed venue's facilities (sites/venues), from its public record, for site search's `facilities`; replaced when the venue is
 * indexed and dropped with it.
 */
object SiteVenueFacilities : Table("site_venue_facilities") {
    val siteUri = varchar("site_uri", 512)
    val facility = varchar("facility", 32)
    override val primaryKey = PrimaryKey(siteUri, facility)
}

/**
 * The live venue whose radius holds the first position of an activity's usable segment track, when it admits the activity (sites/venues): a
 * suggestion for the athlete's Venue strip, never a visit. Written by the matcher's `track` job, served only to the activity's athlete
 * (`getActivityVenues`), and dropped with the track's other segment use (`index/SegmentUse.kt`).
 */
object ActivityVenueStarts : Table("activity_venue_starts") {
    val activityUri = varchar("activity_uri", 512)
    val siteUri = varchar("site_uri", 512)
    val trackUri = varchar("track_uri", 512)
    val authorDid = varchar("author_did", 255)
    override val primaryKey = PrimaryKey(activityUri)
}

/** Climbers' public condition reports on crags (sites/site-conditions), keyed like [TrailReports]. */
object SiteReports : Table("site_reports") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val siteUri = varchar("site_uri", 512)
    val note = text("note").nullable()
    /** The mentions in [note] as [Comments.facets] holds a comment's. */
    val facets = text("facets").nullable()
    /** Whether it holds a known tag, so only these count toward conditions. */
    val hasConditions = bool("has_conditions")
    /** A spot report's water temperature in tenths of a degree Celsius (sites/water-spots); null on a crag or when not given. */
    val waterTemp = integer("water_temp").nullable()
    /** When first indexed, epoch milliseconds, which dates it; a rewrite keeps it. */
    val indexedAt = long("indexed_at")
    /** [indexedAt]'s UTC date, `YYYY-MM-DD`, for the per-day limit. */
    val dayUtc = varchar("day_utc", 10)
    override val primaryKey = PrimaryKey(uri)
}

/** Each site report's known condition tags. */
object SiteReportTags : ReportTagTable("site_report_tags")

/** Each site report's photos in order: what the media redirect serves while the report and its author are. */
object SiteReportBlobs : PhotoBlobTable("site_report_blobs", recordColumn = "report_uri", didColumn = "author_did") {
    val reportUri: Column<String>
        get() = recordUri

    val authorDid: Column<String>
        get() = blobDid
}

/**
 * Each closure-bearing dataset the AppView polls (sites/crags, `siteClosures` mappings): the kind it closes, why and who sets it, its
 * season (`MM-DD` days in [timeZone]) when it has one, and its schedule, as [OfficialStatusDatasets] keeps a status-bearing one's.
 */
object SiteClosureDatasets : PolledDatasetTable("site_closure_datasets") {
    val kind = varchar("kind", 32)
    val reason = varchar("reason", 1000)
    val setBy = varchar("set_by", 1000)
    val orgDid = varchar("org_did", 2048).nullable()
    val seasonFrom = varchar("season_from", 5).nullable()
    val seasonTo = varchar("season_to", 5).nullable()
    val timeZone = varchar("time_zone", 64).nullable()
}

/**
 * Each closure dataset's features (sites/crags, `siteClosures` mappings), polled with geometry: its shape ([ClosureShape]'s JSON), the
 * bounding box in 1e-7 degrees it may close sites in (a point's widened by 100 m), the live [featureState] when the mapping reads a status
 * field (null for a seasonal one) and [since] when a poll first saw it so.
 */
object SiteClosureFeatures : Table("site_closure_features") {
    val datasetId = varchar("dataset_id", 64)
    val featureKey = varchar("feature_key", 128)
    val geometry = text("geometry")
    val minLatE7 = integer("min_lat_e7")
    val minLngE7 = integer("min_lng_e7")
    val maxLatE7 = integer("max_lat_e7")
    val maxLngE7 = integer("max_lng_e7")
    val featureState = varchar("feature_state", 16).nullable()
    val since = long("since").nullable()
    val seenAt = long("seen_at")
    override val primaryKey = PrimaryKey(datasetId, featureKey)
}

/** The cells each usable segment track's pieces pass through, written when it's matched. Dropped with the track. */
object SegmentTrackCells : Table("segment_track_cells") {
    val cell = long("cell")
    val trackUri = varchar("track_uri", 512)
    override val primaryKey = PrimaryKey(cell, trackUri)
}

/**
 * One pass of an activity over a segment, matched from its usable segment track. Derived private data: served only to viewers admitted to
 * [visibility], the narrowest of the activity's own and its Map and Pace/Speed categories'. All of an activity's efforts are replaced at
 * once whenever it's matched.
 */
object SegmentEfforts : Table("segment_efforts"), ActivityTierRow {
    /** Deterministic, so a rematch writes the same rows: the activity, segment and start offset. */
    val id = varchar("id", 1100)
    val segmentUri = varchar("segment_uri", 512)
    override val activityUri = varchar("activity_uri", 512)
    val trackUri = varchar("track_uri", 512)
    override val authorDid = varchar("author_did", 255)
    val sport = varchar("sport", 64)
    val eBike = bool("e_bike")
    /** Seconds from the activity's start. */
    val startOffsetS = long("start_offset_s")
    /** Seconds from the segment's start to its end; on a track, the seconds on the track (segments/lap-tracks). */
    val elapsedS = long("elapsed_s")
    /** On a track that counts laps, the laps counted; null on every other segment and on pump and BMX tracks. */
    val lapCount = integer("lap_count").nullable()
    /**
     * On a track that counts laps, the fastest lap within its group's speed cap, in milliseconds; null on every other segment, and when no
     * lap was within it. Served only on a ranked track or a circuit.
     */
    val bestLapMs = long("best_lap_ms").nullable()
    override val visibility = varchar("visibility", 16)
    /**
     * The narrowest of [visibility] and its activity's Start time category's: the tier a race effort is known as one at
     * (segments/segment-leaderboards). Null on efforts matched before V131, read as Only me.
     */
    val raceVisibility = varchar("race_visibility", 16).nullable()
    /** The activity's local date, `YYYY-MM-DD`; served only with the effort. */
    val startedOn = varchar("started_on", 10)
    /** When the pass started, epoch milliseconds: its activity's start plus [startOffsetS]. Orders equal Mayors counts; never served. */
    val startedAt = long("started_at").default(0L)
    /** Meters climbed and descended over the pass by its track's altitude; null without altitude. Only ever aggregated, never served. */
    val elevationGainM = long("elevation_gain_m").nullable()
    val elevationLossM = long("elevation_loss_m").nullable()
    /**
     * The median distance in whole metres from the track's points along the pass to the line, for the importer's segments only
     * (segments/trail-data-quality); null otherwise. Only ever aggregated ([SegmentLineFits]), never served.
     */
    val fitM = short("fit_m").nullable()
    override val primaryKey = PrimaryKey(id)
}

/**
 * The efforts segment boards rank (dev/appview-read-path), derived from [SegmentEfforts] and the rows it joins by
 * `segments/BoardEfforts.kt` alone: one row per effort that passes every check the same for every viewer, keyed by the effort's [id].
 * [board] is its `SegmentBoard` type; [tier] the narrowest of the effort's and its activity's tiers as a level (0 public, 1 followers, 2
 * mutuals, 3 only the athlete); [withheldUntil] null while it is served and unhidden to everyone, else when that ends (epoch millis,
 * [Long.MAX_VALUE] for never). Never served; only boards read it.
 */
object SegmentBoardEfforts : Table("segment_board_efforts") {
    val id = varchar("id", 1100)
    val segmentUri = varchar("segment_uri", 512)
    val authorDid = varchar("author_did", 255)
    val activityUri = varchar("activity_uri", 512)
    val board = varchar("board", 64)
    val elapsedS = long("elapsed_s")
    /** What boards rank by, in milliseconds: a run's [elapsedS] × 1000, a track's best lap down to the tenth (segments/lap-tracks). */
    val rankMs = long("rank_ms")
    val startedOn = varchar("started_on", 10)
    val startedAt = long("started_at")
    val tier = short("tier")
    val withheldUntil = long("withheld_until").nullable()
    /**
     * Null for an ordinary effort; for a race effort (a `course_board_holds` window holds its start), the level its race mark and the
     * hidden board apply at: the narrowest of [tier] and its activity's Start time category's.
     */
    val raceTier = short("race_tier").nullable()
    override val primaryKey = PrimaryKey(id)
}

/** The trusted labelers [SegmentBoardEfforts] was last built with ([labelers], sorted and comma-joined): one row, id 1. */
object SegmentBoardBuilds : Table("segment_board_builds") {
    val id = integer("id")
    val labelers = text("labelers")
    val builtAt = long("built_at")
    override val primaryKey = PrimaryKey(id)
}

/**
 * A candidate segment the segment importer staged (segments/segment-candidates): a public line held only here, never served by a feed
 * query, matched for efforts or counted as a duplicate. [distanceM] and the bounding box are computed from [line].
 */
object SegmentCandidateRows : BoxedLineTable("segment_candidates") {
    /** The importer's id. */
    val id = varchar("id", 64)
    val region = varchar("region", 64)
    /** The import run that last staged it; finishing a run removes the region's candidates of other runs. */
    val revision = varchar("revision", 64)
    /** A [io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup] value. */
    val sport = varchar("sport", 64)
    /** A known [io.github.solcott.activitytracker.lexicon.app.SegmentKind] value, as [Segments.kind]. */
    val kind = varchar("kind", 16).default(SegmentKind.RUN)
    /** A track candidate's type, as [Segments.trackType]; null for every other kind. */
    val trackType = varchar("track_type", 16).nullable()
    val name = varchar("candidate_name", 1000)
    /** A precision-6 encoded polyline. */
    val line = text("line")
    val distanceM = long("distance_m")
    /** Who to credit for the line's data, at most 100 graphemes; null when it names nobody. */
    val attribution = varchar("attribution", 1000).nullable()
    /** Its sport group may travel its line only this way (segments/segment-direction), as the importer staged it. */
    val oneWay = bool("one_way").default(false)
    /**
     * A [io.github.solcott.activitytracker.lexicon.app.SegmentClimbs] value the importer staged (segments/segment-direction); null for
     * none.
     */
    val climb = varchar("climb", 16).nullable()
    /** Its trail attributes as staged (segments/trail-attributes), AtJson-encoded and cleaned; null when none are known. */
    val trail = text("trail").nullable()
    /** Its mapped features as staged (segments/official-trail-status), newline-joined; null for none. */
    val features = text("features").nullable()
    /** Enough distinct athletes passed it; never undone until its line or sport changes. The only thing revealed about its riders. */
    val ridden = bool("ridden").default(false)
    val stagedAt = long("staged_at")
    override val primaryKey = PrimaryKey(id)
}

/**
 * A removed active segment or site the segment importer didn't create (segments/segment-handoffs, sites/site-handoffs), kept so the
 * importer can republish it under [id]. Holds only what its record held: a segment's [sport], [segmentKind] and [line], or a site's centre
 * and [radiusM], and its [originalName]. Its adopted names stay in [SegmentNameProposals] under [oldUri] until [successorUri] takes them.
 * Nothing about who rode or dived it.
 */
object SubjectHandoffs : Table("subject_handoffs") {
    /** Derived from [oldUri] alone (`handoffId`), so staging the same removal again finds the same row. */
    val id = varchar("id", 64)
    /** [HandoffKind.SEGMENT] or [HandoffKind.SITE]. */
    val kind = varchar("subject_kind", 16)
    val oldUri = varchar("old_uri", 512)
    val sport = varchar("sport", 64).nullable()
    val segmentKind = varchar("segment_kind", 16).nullable()
    val line = text("line").nullable()
    val latE7 = integer("lat_e7").nullable()
    val lngE7 = integer("lng_e7").nullable()
    val radiusM = integer("radius_m").nullable()
    /** A site's kind; null for a segment, and for a site handed off before sites had kinds, which was a dive site. */
    val siteKind = varchar("site_kind", 32).nullable()
    val originalName = varchar("original_name", 1000)
    /** The live subject that took over: the importer's copy, or a live duplicate. Null while the handoff is pending. */
    val successorUri = varchar("successor_uri", 512).nullable()
    val stagedAt = long("staged_at")
    override val primaryKey = PrimaryKey(id)
}

/** What a [SubjectHandoffs] row hands off. */
object HandoffKind {
    const val SEGMENT = "segment"
    const val SITE = "site"
}

/** The [io.github.solcott.activitytracker.location.SegmentCells] each candidate's line passes through. */
object SegmentCandidateCells : Table("segment_candidate_cells") {
    val cell = long("cell")
    val candidateId = varchar("candidate_id", 64)
    override val primaryKey = PrimaryKey(cell, candidateId)
}

/**
 * One usable segment track that passes a candidate from start to end. Derived private data, like an effort: never served, replaced whenever
 * the track is matched and dropped with it.
 */
object SegmentCandidateRiders : Table("segment_candidate_riders") {
    val candidateId = varchar("candidate_id", 64)
    val trackUri = varchar("track_uri", 512)
    val authorDid = varchar("author_did", 255)
    /** As [SegmentEfforts.fitM], over every pass of the track over the candidate. */
    val fitM = short("fit_m").nullable()
    override val primaryKey = PrimaryKey(candidateId, trackUri)
}

/**
 * The dataset each staged candidate came from (segments/trail-data-quality), by candidate id, which is also the record key of the segment
 * published from it. Never deleted on restaging, so a published segment keeps its dataset.
 */
object SegmentDatasets : Table("segment_datasets") {
    val candidateId = varchar("candidate_id", 64)
    val dataset = varchar("dataset", 64)
    override val primaryKey = PrimaryKey(candidateId)
}

/**
 * Each imported line's fit (segments/trail-data-quality): the median of its distinct athletes' median distances, kept only once at least
 * `SEGMENT_ACTIVE_ATHLETES` athletes give it. No athlete ids or counts, so the admin site reads it directly.
 */
object SegmentLineFits : Table("segment_line_fits") {
    /** A segment's AT-URI ([LineKind.SEGMENT]) or a staged candidate's id ([LineKind.CANDIDATE]). */
    val lineId = varchar("line_id", 512)
    val lineKind = varchar("line_kind", 16)
    val dataset = varchar("dataset", 64)
    val fitM = integer("fit_m")
    override val primaryKey = PrimaryKey(lineId)
}

/** What a [SegmentLineFits] row is the fit of. */
object LineKind {
    const val SEGMENT = "segment"
    const val CANDIDATE = "candidate"
}

/** Lines whose efforts or candidate rides changed since they were last fitted, for the matcher to refit ([SegmentLineFits]). */
object LineFitRefits : Table("line_fit_refits") {
    val lineId = varchar("line_id", 512)
    override val primaryKey = PrimaryKey(lineId)
}

/** Each dataset's quality as the quality job last computed it (segments/trail-data-quality): no athlete ids or counts. */
object DatasetQualityRows : Table("dataset_quality") {
    val dataset = varchar("dataset", 64)
    /** The median of its fitted lines' fits; null when none has one. */
    val fitM = integer("fit_m").nullable()
    val fittedLines = integer("fitted_lines")
    val unfittedLines = integer("unfitted_lines")
    /** Per trail detail, the segments serving it from the importer and those riders corrected: an AtJson list of `DetailCorrections`. */
    val corrections = text("corrections")
    val computedAt = long("computed_at")
    override val primaryKey = PrimaryKey(dataset)
}

/** Each region's latest import quality report (segments/segment-import), as the importer sent it, AtJson-encoded. */
object ImportQuality : Table("import_quality") {
    val region = varchar("region", 64)
    val revision = varchar("revision", 64)
    val report = text("report")
    val finishedAt = long("finished_at")
    override val primaryKey = PrimaryKey(region)
}

/** The matcher's queue (`SegmentMatcher`): one row per [kind] and subject, so enqueueing twice is one job. */
object SegmentMatchJobs : Table("segment_match_jobs") {
    /** A `SegmentJobs` kind: `track`, `segment`, `candidate`, `tiers`, `group`, `site` or `elevation`. */
    val kind = varchar("kind", 16)
    val subjectUri = varchar("subject_uri", 512)
    /** When it's due, epoch millis; pushed later on a failed attempt. */
    val enqueuedAt = long("enqueued_at")
    val attempts = integer("attempts").default(0)
    /** The last failed attempt's error (`ErrorSummary`); null until one fails, and again once it's enqueued afresh. */
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH).nullable()
    /** When its current run of failed attempts began, epoch millis. */
    val firstFailedAt = long("first_failed_at").nullable()
    /** The runner holding it (dev/segment-job-claims), `<machine>/<lane>/<n>`; null while unclaimed. Enqueueing never changes it. */
    val claimedBy = varchar("claimed_by", CLAIMED_BY_LENGTH).nullable()
    /** When [claimedBy]'s claim runs out unless renewed, epoch millis; a passed one may be claimed again. */
    val leaseUntil = long("lease_until").nullable()
    override val primaryKey = PrimaryKey(kind, subjectUri)

    /** The longest runner id [claimedBy] holds. */
    const val CLAIMED_BY_LENGTH = 64
}

/**
 * Segment jobs that gave up after their retries (dev/worker-telemetry), one per kind and subject, for operators to see and replay (enqueue
 * the job again and delete the row). A later success of the same job, the subject's account's deletion and [RETENTION] remove a row.
 */
object SegmentJobFailures : Table("segment_job_failures") {
    val kind = varchar("kind", 16)
    val subjectUri = varchar("subject_uri", 512)
    val attempts = integer("attempts")
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH)
    val firstFailedAt = long("first_failed_at")
    /** When it gave up, epoch millis. */
    val failedAt = long("failed_at")
    override val primaryKey = PrimaryKey(kind, subjectUri)

    val RETENTION = 30.days
}

/** An activity's photos ([io.github.solcott.activitytracker.lexicon.app.ActivityRecord.media]), in order. */
object ActivityMediaBlobs : Table("activity_media") {
    val activityUri = varchar("activity_uri", 512)
    val sortIndex = integer("sort_index")
    val authorDid = varchar("author_did", 255)
    val cid = varchar("cid", 255)
    val mimeType = varchar("mime_type", 64)
    override val primaryKey = PrimaryKey(activityUri, sortIndex)
}

object Likes : Table("likes") {
    val uri = varchar("uri", 512)
    val authorDid = varchar("author_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    val subjectCid = varchar("subject_cid", 255)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")

    /** `repo`, or the URI of the `interactions` space the like came from. */
    val origin = varchar("origin", 512).default(Origins.REPO)
    override val primaryKey = PrimaryKey(uri)
}

/** A `feed.repost` of a post (feed/reposts), from the reposter's repo or `interactions` space; never of an activity or their own post. */
object Reposts : Table("reposts") {
    val uri = varchar("uri", 512)
    val authorDid = varchar("author_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    val subjectCid = varchar("subject_cid", 255)
    /** As the record gives it. */
    val createdAt = long("created_at")
    /** The repost's feed position (feed/timeline-order): [createdAt] capped at when it was first indexed. */
    val sortAt = long("sort_at")
    val indexedAt = long("indexed_at")

    /** `repo`, or the URI of the `interactions` space the repost came from. */
    val origin = varchar("origin", 512).default(Origins.REPO)
    override val primaryKey = PrimaryKey(uri)
}

object Comments : Table("comments") {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    val authorDid = varchar("author_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    val text = text("text")
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")

    /** `repo`, or the URI of the `interactions` space the comment came from. */
    val origin = varchar("origin", 512).default(Origins.REPO)

    /** The [Visibility] the comment was written for, normalised when indexed: never shown wider than this. */
    val audience = varchar("audience", 16).default(Visibility.PUBLIC)

    /** The top-level comment of the thread (`reply.root`), or [uri] itself for a top-level comment. */
    val threadUri = varchar("thread_uri", 512)

    /** The rest of `reply.root`'s strong ref; null on a top-level comment. */
    val threadCid = varchar("thread_cid", 255).nullable()

    /** The comment a reply answers (`reply.parent`); null on a top-level comment. */
    val parentUri = varchar("parent_uri", 512).nullable()
    val parentCid = varchar("parent_cid", 255).nullable()

    /** The record's facets as a JSON array, as written: serving judges them (`api/Mentions.kt`). Null for none. */
    val facets = text("facets").nullable()
    override val primaryKey = PrimaryKey(uri)
}

/** The texts an Inbox lists (graph/inbox-updates), by the [token] [InboxItems] keeps and the [collection] of the record that holds each. */
enum class InboxSource(val token: String, val collection: String) {
    COMMENT("comment", Nsid.FEED_COMMENT),
    ACTIVITY("activity", Nsid.FEED_ACTIVITY),
    POST("post", Nsid.FEED_POST),
    TRAIL_REPORT("trailReport", Nsid.FEED_TRAIL_REPORT),
    SITE_REPORT("siteReport", Nsid.FEED_SITE_REPORT),
    BIO("bio", Nsid.ACTOR_PROFILE),
    THREAD("thread", Nsid.CLUB_THREAD),

    /** A club's description, in its `org.atgrp.about`, by the address of the record that holds its mentions. */
    CLUB_ABOUT("clubAbout", Nsid.CLUB_PROFILE);

    companion object {
        /** The text a record of [collection] holds, comments aside; null for one that takes no mentions. */
        fun textIn(collection: String): InboxSource? = entries.firstOrNull { it != COMMENT && it.collection == collection }
    }
}

/** What people did that an Inbox lists (graph/inbox-reactions), by the [token] [InboxItems.textKind] keeps for each. */
enum class InboxDeed(val token: String) {
    LIKE("like"),
    REPOST("repost"),

    /** [InboxItems.writerDid] followed the athlete, by a row for the pair that outlives the record. */
    FOLLOW("follow"),

    /** [InboxItems.writerDid] approved the athlete's follow; likewise one row for the pair. */
    APPROVAL("approval"),

    /** [InboxItems.writerDid] joined the athlete's activity from their invite, by the invite's address. */
    JOIN("join"),
}

/**
 * That a comment or another text is for [did] (graph/inbox-updates): one row per account a comment mentions, answers or is on the activity
 * or post of, or that a description, post, bio, report's note, club thread or club's description mentions, except its writer, written with
 * the text (`index/InboxIndex.kt`) and deleted with it; and what others did ([InboxDeed], `index/ReactionInboxIndex.kt`). A row is only a
 * candidate: whether [did] may read the text, and which of its reasons holds, is judged each time it's read (`api/Inbox.kt`).
 */
object InboxItems : Table("inbox_items") {
    val did = varchar("did", 255)

    /** The comment ([Comments.uri]), the record whose text it is, the like or repost, or an [InboxDeed]'s own key. */
    val uri = varchar("uri", 512)

    /** What the text is ([InboxSource.token]), or what was done ([InboxDeed.token]). */
    val textKind = varchar("text_kind", 16).default(InboxSource.COMMENT.token)

    /**
     * The text's writer, or whoever did it, held here so an Inbox full of mentions its athlete's policy refuses is read without their
     * texts.
     */
    val writerDid = varchar("writer_did", 255)

    /** The club whose thread, comment on a thread, or description it is, for the mentions clubmates may make; null for any other text. */
    val clubDid = varchar("club_did", 255).nullable()

    /**
     * Its place in the list: when the comment was first held or the mention first made, or when that was written if it is long before. Set
     * once.
     */
    val sortAt = long("sort_at")

    /** What was liked or reposted, or the activity that was joined; null for any other row. */
    val subjectUri = varchar("subject_uri", 512).nullable()

    /** One of the text's facets names [did]; always so for a text that is neither a comment nor a quote of theirs. */
    val mentions = bool("mentions").default(false)

    /** The comment answers one of [did]'s, by the URI of its parent. */
    val replies = bool("replies").default(false)

    /** The comment is on an activity or a post of [did]'s, by the URI of its subject. */
    val own = bool("own").default(false)

    /** The post quotes one of [did]'s, by the URI it quotes. */
    val quotes = bool("quotes").default(false)
    override val primaryKey = PrimaryKey(did, uri)
}

/** How far [did] has read their Inbox (`notification.seen`), from their `self` space. Never served; read only for their own queries. */
object InboxSeen : Table("inbox_seen") {
    val did = varchar("did", 255)
    val seenAt = long("seen_at")
    val updatedAt = long("updated_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * An athlete's hide of [commentUri] (`feed.commentHide`). It counts only when [authorDid] is the athlete whose activity the comment is on,
 * which serving checks, so a stranger's hide is an inert row.
 */
object CommentHides : Table("comment_hides") {
    val uri = varchar("uri", 512)

    /** `repo`, or the URI of the `interactions` space the hide came from. */
    val origin = varchar("origin", 512)
    val authorDid = varchar("author_did", 255)
    val commentUri = varchar("comment_uri", 512)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri, origin)
}

/**
 * A graph edge table: [authorDid]'s record at [uri] about [subjectDid] (a follow, an approval, a block or a mute), with its claimed
 * [createdAt] and when it was indexed. The column names are each table's migrations'.
 */
open class GraphEdges(name: String) : Table(name) {
    val uri = varchar("uri", 512)
    val authorDid = varchar("author_did", 255)
    val subjectDid = varchar("subject_did", 255)
    val createdAt = long("created_at")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/** [GraphEdges] that may come from more than one place, each row with the [origin] it was indexed from. */
open class HeldGraphEdges(name: String) : GraphEdges(name) {
    val origin = varchar("origin", 512)
}

object Follows : GraphEdges("follows")

/**
 * `graph.followApproval` records: [authorDid] approved [subjectDid]'s follow. Only approvals stored at rkey = their subject are indexed, so
 * there's at most one per pair and deleting it removes the follower.
 */
object FollowApprovals : GraphEdges("follow_approvals")

/**
 * Blocks: `graph.block` from the author's interactions space ([origin] is its URI) or `app.bsky.graph.block` from their repo ([origin] is
 * `repo`). A pair is blocked while any row names it, in either direction (`blocked` in `api/Blocks.kt`).
 */
object Blocks : HeldGraphEdges("blocks")

/** `graph.mute` records from the author's interactions space. */
object Mutes : HeldGraphEdges("mutes")

/** Labels from the trusted labelers, the newest per source, subject and value; [uri] is a record's AT-URI or an account's DID. */
object Labels : Table("labels") {
    val src = varchar("src", 255)
    val uri = varchar("uri", 512)
    val value = varchar("val", 128)
    /** The record version the label names; null for any. */
    val cid = varchar("cid", 255).nullable()
    /** When the labeler created it, epoch millis. */
    val cts = long("cts")
    /** When it stops applying, epoch millis; null for never. */
    val exp = long("expires_at").nullable()
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(src, uri, value)
}

/** Each labeler's last read `subscribeLabels` seq. */
object LabelCursors : Table("label_cursors") {
    val src = varchar("src", 255)
    val seq = long("seq")
    override val primaryKey = PrimaryKey(src)
}

/** The audit log of moderator views of non-public subjects; never their content. */
object ModerationAccess : Table("moderation_access") {
    val moderatorDid = varchar("moderator_did", 255)
    val subjectUri = varchar("subject_uri", 512)
    /** The Ozone subject status the view relied on. */
    val reportRef = varchar("report_ref", 255)
    val at = long("accessed_at")
}

object JetstreamCursor : Table("jetstream_cursor") {
    val id = integer("id")
    val timeUs = long("time_us")
    override val primaryKey = PrimaryKey(id)
}

/** `feed.activityStreams` records, which share their activity's rkey. Who may see one is enforced in `ActivityStreamsViews`. */
object ActivityStreams : Table("activity_streams"), ActivityTierRow, PlacedRow {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    override val activityUri = varchar("activity_uri", 512)
    override val visibility = varchar("visibility", 16)
    /** JSON array of channel tokens. */
    val channels = text("channels")
    val blobCid = varchar("blob_cid", 255)
    val indexedAt = long("indexed_at")
    /** As [Activities.origin]. */
    override val origin = varchar("origin", 512).default(Origins.REPO)
    /** The raw record JSON; null on rows indexed before V15. */
    val record = text("record").nullable()
    /** An activity has one streams record per tier holding its channels, all under one URI, so each origin's copy is a row. */
    override val primaryKey = PrimaryKey(uri, origin)
}

/**
 * `feed.activityDetails` records: an activity's summary fields in a detail category narrower than it, one per tier, all under the
 * activity's rkey, so each origin's copy is a row. Indexed only from tier spaces, and served at [visibility], where the record is stored
 * (`Views.hydrate`).
 */
object ActivityDetails : Table("activity_details"), ActivityTierRow, PlacedRow {
    val uri = varchar("uri", 512)
    /** As [Activities.origin]; never [Origins.REPO]. */
    override val origin = varchar("origin", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    override val activityUri = varchar("activity_uri", 512)
    override val visibility = varchar("visibility", 16)
    /** The record as indexed: the shared `AtJson` model, re-encoded with only the fields it knows. */
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri, origin)
}

/**
 * `feed.activityZones` records, which share their activity's rkey. Served at [visibility], where the record is stored, and only alongside
 * streams the viewer may see (`ActivityStreamsViews`).
 */
object ActivityZones : Table("activity_zones"), ActivityTierRow, PlacedRow {
    val uri = varchar("uri", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    override val activityUri = varchar("activity_uri", 512)
    override val visibility = varchar("visibility", 16)
    /** As [Activities.origin]. */
    override val origin = varchar("origin", 512)
    /** `activityZones#zoneSnapshot` as JSON. */
    val heartRateZones = text("heart_rate_zones").nullable()
    val powerZones = text("power_zones").nullable()
    /** The raw record JSON, so the row can become a [RecordShadows] copy mid-move. */
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)
}

/**
 * `gear.item` records, from repos and tier spaces, placed by origin like [Activities]: one row per item at its canonical URI, the narrower
 * copy mid-move, the other in [RecordShadows]. Served as `gearView`s on activities that list them ([ActivityGear]) and with their usage.
 */
object GearItems : Table("gear_items"), TierRow, PlacedRow {
    val uri = varchar("uri", 512)
    /** As [Activities.origin]. */
    override val origin = varchar("origin", 512)
    val cid = varchar("cid", 255)
    override val authorDid = varchar("author_did", 255)
    override val visibility = varchar("visibility", 16)
    val name = varchar("item_name", 1000)
    val type = varchar("item_type", 64)
    val kind = varchar("item_kind", 64).nullable()
    val brand = varchar("brand", 1280).nullable()
    val model = varchar("model", 1280).nullable()
    val photoCid = varchar("photo_cid", 255).nullable()
    val photoMime = varchar("photo_mime", 64).nullable()
    val photoAlt = varchar("photo_alt", 3000).nullable()
    val retiredAt = long("retired_at").nullable()
    /** Meters: `startingDistance`. */
    val startingDistance = long("starting_distance").nullable()
    /** Seconds: `startingTime`. */
    val startingTime = long("starting_time").nullable()
    /** The raw record JSON, so the row can become a [RecordShadows] copy mid-move. */
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri)

    override val servedRecord
        get() = uri

    override val servedCid
        get() = cid
}

/**
 * `gear.item#mount`s of the held copy of each item ([componentUri]): mounted on [parentUri] from [mountedFrom] until [mountedTo] (epoch ms;
 * null while mounted). Only mounts `GearMounts` keeps; the parent may not be indexed yet.
 */
object GearMountRows : Table("gear_mounts") {
    val componentUri = varchar("component_uri", 512)
    val parentUri = varchar("parent_uri", 512)
    val mountedFrom = long("mounted_from")
    val mountedTo = long("mounted_to").nullable()
    val authorDid = varchar("author_did", 255)
    override val primaryKey = PrimaryKey(componentUri, mountedFrom)
}

/**
 * The gear an activity lists: one row per reference to its author's own `gear.item`, by the [origin] and kind ([listedIn]) of the record
 * listing it (the activity record, [SOURCE_RECORD], or a details record, [SOURCE_DETAILS]), served at [visibility], that record's tier.
 */
object ActivityGear : Table("activity_gear"), ListedTierRow {
    override val activityUri = varchar("activity_uri", 512)
    override val origin = varchar("origin", 512)
    override val listedIn = varchar("listed_in", 16)
    val gearUri = varchar("gear_uri", 512)
    val position = integer("sort_index")
    override val authorDid = varchar("author_did", 255)
    override val visibility = varchar("visibility", 16)
    override val primaryKey = PrimaryKey(activityUri, origin, listedIn, gearUri)

    const val SOURCE_RECORD = ListedTierRow.RECORD
    const val SOURCE_DETAILS = ListedTierRow.DETAILS
}

/** Decoded `activityStreams#streamData`, cached by the blob's CID. */
object ActivityStreamData : Table("activity_stream_data") {
    val blobCid = varchar("blob_cid", 255)
    val data = text("stream_data")
    val fetchedAt = long("fetched_at")
    override val primaryKey = PrimaryKey(blobCid)
}

/**
 * Stream data that couldn't be fetched (feed/detail-visibility), by where it came from: [KIND_CONTENT] isn't fetched again under its CID,
 * [KIND_UNAVAILABLE] not before [retryAt].
 */
object ActivityStreamFetchFailures : Table("activity_stream_fetch_failures") {
    val blobCid = varchar("blob_cid", 255)
    val authorDid = varchar("author_did", 255)
    val origin = varchar("origin", 512)
    val kind = varchar("kind", 16)
    val failures = integer("failures")
    val retryAt = long("retry_at").nullable()
    /** Why it last failed (`ErrorSummary`, or the AppView's own reason), never the fetched bytes. */
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH).nullable()
    val lastFailedAt = long("last_failed_at").nullable()
    override val primaryKey = PrimaryKey(blobCid, authorDid, origin)

    /** Fetched, but not valid stream data or too large: the CID names those bytes, so they're as bad from anywhere. */
    const val KIND_CONTENT = "content"

    /** Missing, or its host couldn't be reached. */
    const val KIND_UNAVAILABLE = "unavailable"
}

/** Values of [Activities.origin], [ActivityStreams.origin] and [ActivityZones.origin] besides a space URI. */
object Origins {
    /** The athlete's repo, through Jetstream. */
    const val REPO = "repo"
}

/**
 * The wider copy of a record that two origins hold at once mid-move. The narrower copy is the row in [Activities], [ActivityStreams] or
 * [ActivityZones]; this one is promoted to it if that copy is deleted first.
 */
object RecordShadows : Table("record_shadows") {
    val uri = varchar("uri", 512)
    val origin = varchar("origin", 512)
    val collection = varchar("collection", 255)
    val visibility = varchar("visibility", 16)
    val cid = varchar("cid", 255)
    val record = text("record")
    val indexedAt = long("indexed_at")
    override val primaryKey = PrimaryKey(uri, origin)
}

/** An athlete tier space the AppView syncs as a member. */
object SpaceSync : Table("space_sync") {
    val space = varchar("space_uri", 512)
    val authorityDid = varchar("authority_did", 255)
    /** The authority repo's last indexed revision; null until the first backfill finishes. */
    val repoRev = varchar("repo_rev", 32).nullable()
    /**
     * When the notification registration lapses, epoch millis: the expiry of the credential its latest `authorizeSpaceSync` issued. Null
     * before the first one.
     */
    val registeredUntil = long("registered_until").nullable()
    /**
     * The opaque secret this AppView registered for the space's notifications: the space host sends it back on `confirmRegistration` and
     * `notifySpaceUpdate`, which carry no service auth. Null until the space's first sync; kept stable after that.
     */
    val notifyToken = varchar("notify_token", 64).nullable()
    /** Consecutive failed syncs, for backoff. */
    val failures = integer("failures").default(0)
    /** The last failed sync's error (`ErrorSummary`) and when; null once a sync succeeds. */
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH).nullable()
    val lastErrorAt = long("last_error_at").nullable()
    /** When the last sync succeeded, epoch millis; null before the first one. */
    val syncedAt = long("synced_at").nullable()
    /** The authority repo's LtHash state as of [repoRev]; null until a backfill matches its head commit. */
    val setHash = binary("set_hash").nullable()
    /** When the current run of `SpaceNotFound` answers began, epoch millis; null while there's none. */
    val notFoundSince = long("not_found_since").nullable()
    /**
     * How many notices the space has had: a sync that sees it grow while it ran is due again at once, since it may have read the log before
     * the write. Kept here, not in memory, so a notice an API process answered reaches the worker's sync (dev/appview-roles).
     */
    val notices = integer("notices").default(0)
    /** Whether a notice, an announcement or an operator made it due, so it goes before polls and is always pulled; false once tried. */
    val urgent = bool("urgent").default(false)
    /** The space's revision its latest authorization answered (`spaceRev`); null before the space's first update. */
    val spaceRev = varchar("space_rev", 64).nullable()
    /** When its ops were last read, epoch millis, rather than skipped because [spaceRev] hadn't moved; null after a failure. */
    val pulledAt = long("pulled_at").nullable()
    /** When a sync last found a new [repoRev], epoch millis: how long it has been quiet decides how often it's polled. */
    val changedAt = long("changed_at").nullable()
    val nextAttemptAt = long("next_attempt_at")
    val createdAt = long("created_at")
    override val primaryKey = PrimaryKey(space)
}

/** Admin site sessions (admin/admin-site): a SHA-256 of each session cookie's secret, never the secret, and its CSRF token. */
object AdminSessions : Table("admin_sessions") {
    val tokenHash = varchar("token_hash", 64)
    val did = varchar("did", 255)
    val csrfToken = varchar("csrf_token", 64)
    val createdAt = long("created_at")
    val expiresAt = long("expires_at")
    override val primaryKey = PrimaryKey(tokenHash)
}

/** The audit log of admin site actions and refused attempts (admin/admin-site): identifiers and settings only, never record content. */
object AdminActions : Table("admin_actions") {
    val id = long("id").autoIncrement()
    val adminDid = varchar("admin_did", 255)
    val action = varchar("action_name", 128)
    val target = varchar("target", 512).nullable()
    /** The action's other form fields as a JSON object of strings. */
    val params = text("params")
    /** `ok`, `refused: <why>` or `failed: <error class>`. */
    val outcome = varchar("outcome", 255)
    val at = long("acted_at")
    override val primaryKey = PrimaryKey(id)
}

/** Actors whose Bluesky block backfill failed (graph/blocks), backing off until [nextAttemptAt]; deleted on success. */
object BskyBlockBackfillFailures : Table("bsky_block_backfill_failures") {
    val did = varchar("did", 255)
    /** Consecutive failures. */
    val failures = integer("failures")
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH)
    val nextAttemptAt = long("next_attempt_at")
    override val primaryKey = PrimaryKey(did)
}

/**
 * Jetstream events the indexer failed on and skipped (admin/ingest-health), one row per [subject]: a record's AT-URI, or the DID for an
 * identity or account event. Identifiers, the event's time and the recorded error summary only, never the record. The account's deletion,
 * an operator's dismissal and [RETENTION] remove a row.
 */
object IngestFailures : Table("ingest_failures") {
    val subject = varchar("subject", 512)
    val did = varchar("did", 255)
    /** `commit`, `identity` or `account`. */
    val kind = varchar("kind", 16)
    val collection = varchar("collection", 255).nullable()
    /** The event's own time (Jetstream's `time_us`), unix µs. */
    val eventTimeUs = long("event_time_us")
    /** How many times an event for [subject] failed, replays included. */
    val attempts = integer("attempts")
    val lastError = varchar("last_error", ErrorSummary.MAX_LENGTH)
    val firstFailedAt = long("first_failed_at")
    val failedAt = long("failed_at")
    override val primaryKey = PrimaryKey(subject)

    val RETENTION = 30.days
}

/**
 * One reindex of an account (admin/repo-reindex), queued by an operator and run by `RepoReindexer`: its progress and outcome, as counts,
 * identifiers and short error codes, never record content. [state] is a `ReindexState` name, [phase] a `ReindexPhase` one.
 */
object RepoReindexes : Table("repo_reindexes") {
    val id = long("id").autoIncrement()
    val did = varchar("did", 255)
    val requestedBy = varchar("requested_by", 255)
    val requestedAt = long("requested_at")
    val resyncSpaces = bool("resync_spaces")
    val startedAt = long("started_at").nullable()
    val finishedAt = long("finished_at").nullable()
    val state = varchar("run_state", 16)
    val phase = varchar("phase", 16).nullable()
    val rev = varchar("rev", 32).nullable()
    val carBytes = long("car_bytes").nullable()
    val recordsSeen = integer("records_seen")
    val recordsUnchanged = integer("records_unchanged")
    val recordsIndexed = integer("records_indexed")
    val recordsInvalid = integer("records_invalid")
    val recordsRemoved = integer("records_removed")
    val recordsLive = integer("records_live")
    val spacesResynced = integer("spaces_resynced").nullable()
    val errorCode = varchar("error_code", 32).nullable()
    val errorMessage = varchar("error_message", 512).nullable()
    /** The collections the run is limited to, comma-separated; null for every indexed collection. */
    val collections = varchar("collections", 512).nullable()
    override val primaryKey = PrimaryKey(id)
}

/**
 * The mapped datasets' features each of the segment importer's segments and paths lies along (segments/official-trail-status), from its
 * record's `features`, in the record's order; replaced on each update and dropped with the record. Only the importer's records have rows.
 */
object RecordFeatures : Table("record_features") {
    val uri = varchar("uri", 512)
    /** `<dataset id>:<key>`. */
    val feature = varchar("feature", 128)
    val sortIndex = integer("sort_index")
    override val primaryKey = PrimaryKey(uri, feature)
}

/** Each status-bearing dataset the poller reads (segments/official-trail-status), as configured at startup, and its schedule. */
object OfficialStatusDatasets : PolledDatasetTable("official_status_datasets") {
    /** Who sets it, shown as "Closed by <source>". */
    val setBy = varchar("set_by", 1000)
    /** The organization its mapping names as setting it (clubs/organization-accounts), if any. */
    val orgDid = varchar("org_did", 2048).nullable()
}

/**
 * A dataset a poller reads on a schedule ([OfficialStatusDatasets], [SiteClosureDatasets]): its [id], its interval, when it's next due, the
 * last complete successful read (null before one), and the failed reads since, which double the wait up to 4 intervals.
 */
open class PolledDatasetTable(name: String) : Table(name) {
    val id = varchar("id", 64)
    val intervalMs = long("interval_ms")
    val nextDueAt = long("next_due_at")
    val lastSuccessAt = long("last_success_at").nullable()
    val failures = integer("failures").default(0)
    override val primaryKey = PrimaryKey(id)
}

/** Each polled feature's current state (segments/official-trail-status). Public data from the land manager, the same for everyone. */
object OfficialFeatureStatus : Table("official_feature_status") {
    val datasetId = varchar("dataset_id", 64)
    val featureKey = varchar("feature_key", 128)
    /** An [io.github.solcott.activitytracker.traildatasets.OfficialState] value. */
    val state = varchar("feature_state", 16)
    /** When a poll first saw [state]; null when it was so before the first poll. */
    val since = long("since").nullable()
    /** The poll that last listed it. */
    val seenAt = long("seen_at")
    override val primaryKey = PrimaryKey(datasetId, featureKey)
}

/**
 * Each USGS gauge an indexed river path links (segments/whitewater-sections), as
 * [io.github.solcott.activitytracker.appview.segments.GaugePoller] polls it.
 */
object RiverGauges : Table("river_gauges") {
    val usgsSite = varchar("usgs_site", 32)
    /** Its name as USGS writes it; null until read. */
    val name = varchar("gauge_name", 1000).nullable()
    val nameReadAt = long("name_read_at").nullable()
    val nextPollAt = long("next_poll_at")
    /** Failed polls since the last success, which double the wait up to 4 intervals. */
    val failures = integer("failures").default(0)
    val lastSuccessAt = long("last_success_at").nullable()
    override val primaryKey = PrimaryKey(usgsSite)
}

/** A gauge's discharge readings of the last 24 hours, in whole litres per second. */
object RiverGaugeReadings : Table("river_gauge_readings") {
    val usgsSite = varchar("usgs_site", 32)
    val observedAt = long("observed_at")
    val flowLps = long("flow_lps")
    override val primaryKey = PrimaryKey(usgsSite, observedAt)
}
