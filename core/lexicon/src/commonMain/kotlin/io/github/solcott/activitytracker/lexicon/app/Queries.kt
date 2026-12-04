package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.NoParamsSerializer
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** The optional feed filters shared by [GetTimeline] and [GetAuthorActivities]. */
object FeedFilterParams {
    /** Most `type` values one request may carry. */
    const val MAX_TYPES = 20

    /** Longest `type` value: a sport and a sub-sport (each up to 64 chars) joined by [TYPE_SEPARATOR]. */
    const val MAX_TYPE_LENGTH = 129

    const val TYPE_SEPARATOR = ':'
}

object GetTimeline {
    @Serializable
    data class Params(
        val limit: Int? = null,
        val cursor: String? = null,
        /** Only these types, any one matching: a [Sport] (every sub-sport) or `sport:subSport` (exactly). See [FeedFilterParams]. */
        val type: List<String>? = null,
        /** Only activities that started at or after this. */
        val since: Instant? = null,
        /** Only activities that started before this. */
        val until: Instant? = null,
    )

    /** [feed] is activities, import cards, posts and reposted posts ([TimelineItem]) by feed position, newest first. */
    @Serializable
    data class Output(val feed: List<TimelineItem>, val cursor: String? = null) {
        /** [feed]'s activities, without its import cards. */
        val activities: List<ActivityView>
            get() = feed.mapNotNull { (it as? TimelineItem.Activity)?.view }

        /** [feed]'s import cards. */
        val importCards: List<ImportCardView>
            get() = feed.mapNotNull { (it as? TimelineItem.ImportCard)?.card }

        /** [feed]'s posts, without those it holds through a repost. */
        val posts: List<PostView>
            get() = feed.mapNotNull { (it as? TimelineItem.Post)?.post }

        /** [feed]'s posts held through a repost (feed/reposts), with why. */
        val reposted: List<RepostedPostView>
            get() = feed.mapNotNull { (it as? TimelineItem.Repost)?.reposted }

        companion object {
            /** A timeline of [activities] alone. */
            fun ofActivities(activities: List<ActivityView>, cursor: String? = null) =
                Output(activities.map(TimelineItem::Activity), cursor)
        }
    }

    val method = XrpcQuery(Nsid.FEED_GET_TIMELINE, Params.serializer(), Output.serializer())
}

object GetAuthorActivities {
    @Serializable
    data class Params(
        val actor: String,
        val limit: Int? = null,
        val cursor: String? = null,
        /** As [GetTimeline.Params.type]. */
        val type: List<String>? = null,
        /** As [GetTimeline.Params.since]. */
        val since: Instant? = null,
        /** As [GetTimeline.Params.until]. */
        val until: Instant? = null,
    )

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_AUTHOR_ACTIVITIES, Params.serializer(), Output.serializer())
}

/** An athlete's posts the viewer may see (feed/posts), newest first by feed position. */
object GetAuthorPosts {
    @Serializable data class Params(val actor: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val posts: List<PostView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_AUTHOR_POSTS, Params.serializer(), Output.serializer())
}

/** One post the viewer may see (feed/post-page), by the rules every read of posts uses; `NotFound` otherwise. */
object GetPost {
    @Serializable data class Params(val uri: AtUri)

    @Serializable data class Output(val post: PostView)

    val method = XrpcQuery(Nsid.FEED_GET_POST, Params.serializer(), Output.serializer())
}

/** An athlete's activities from one batch import ([ActivityRecord.importBatch]) the viewer may see, newest started first. */
object GetImportBatch {
    @Serializable
    data class Params(
        val actor: String,
        /** A [io.github.solcott.activitytracker.lexicon.Tid]. */
        val batch: String,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_IMPORT_BATCH, Params.serializer(), Output.serializer())
}

/** An athlete's activities that started in [since, until), oldest first; finds what a file import would duplicate. */
object GetAuthorActivitiesByStart {
    @Serializable
    data class Params(
        val actor: String,
        /** Inclusive. */
        val since: Instant,
        /** Exclusive. */
        val until: Instant,
        /** Only this [Sport]. */
        val sport: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_AUTHOR_ACTIVITIES_BY_START, Params.serializer(), Output.serializer())
}

/**
 * One gear item and its usage for the viewer: the author's counts all of their activities that list it, anyone else's only the activities
 * whose gear they may see. `NotFound` when the item isn't indexed or the viewer may not see it.
 */
object GetGear {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        val gear: GearView,
        val usage: GearUsage,
        val retired: Boolean,
        /** A [Visibility] value; only for the item's author. */
        val visibility: String? = null,
        /** Items mounted on it the viewer may see: those mounted now first, then those mounted before. */
        val components: List<GearComponent>? = null,
        /** The periods it was mounted on a parent the viewer may see, oldest first. */
        val mounts: List<GearMountView>? = null,
    )

    val method = XrpcQuery(Nsid.GEAR_GET_GEAR, Params.serializer(), Output.serializer())
}

/** An athlete's gear items the viewer may see, each with its totals for the viewer: items in use first, then by name. */
object GetActorGear {
    @Serializable data class Params(val actor: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val items: List<ActorGearItem>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GEAR_GET_ACTOR_GEAR, Params.serializer(), Output.serializer())
}

/** The activities counted in an item's usage for the viewer, newest first by start. `NotFound` as for [GetGear]. */
object GetGearActivities {
    @Serializable data class Params(val uri: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GEAR_GET_GEAR_ACTIVITIES, Params.serializer(), Output.serializer())
}

/** A single activity. Its comments come from [GetComments]. */
object GetActivity {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        val activity: ActivityView,
        /** Deprecated: always empty, and still written (`[]`) only for clients from before [GetComments]. */
        val comments: List<CommentView> = emptyList(),
    )

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY, Params.serializer(), Output.serializer())
}

/**
 * `app.activitytracker.moderation.getSubject`: for moderators, a reported activity or comment at any visibility, with photo links signed
 * for them; one that isn't Public only while it's under review.
 */
object GetSubject {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        /** A [Visibility] value. */
        val visibility: String,
        val activity: ActivityView? = null,
        val comment: CommentView? = null,
    )

    val method = XrpcQuery(Nsid.MODERATION_GET_SUBJECT, Params.serializer(), Output.serializer())
}

/** `app.activitytracker.moderation.getRole`: the caller's role on the app's labeler team; null when they're not on it. */
object GetModerationRole {
    /** The roles that may open subjects. */
    val MODERATOR_ROLES = setOf("admin", "moderator")

    @Serializable data class Output(val role: String? = null)

    val method = XrpcQuery(Nsid.MODERATION_GET_ROLE, NoParamsSerializer, Output.serializer())
}

/** An activity's streams, if the viewer may see them; zones only if the viewer may also see its [ActivityZonesRecord] where it's stored. */
object GetActivityStreams {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        val uri: AtUri,
        /** A [Visibility] value: the widest of [parts]. */
        val visibility: String,
        val channels: List<String>,
        /** Merged from every part, a narrower part's channels winning ([ActivityStreamData.overlaid]). */
        val data: ActivityStreamData,
        val heartRateZones: ZoneSnapshot? = null,
        val powerZones: ZoneSnapshot? = null,
        /** From the activity's zones record: left out, like the zones, unless the viewer may see that record. */
        val trainingLoad: TrainingLoad? = null,
        /** Each streams record served, widest first. Null from an AppView that predates detail categories: one part at [visibility]. */
        val parts: List<StreamsPart>? = null,
    )

    /** `#part`: one streams record served, by the tier ([Visibility] value) it's stored in, and the channels it holds. */
    @Serializable data class StreamsPart(val visibility: String, val channels: List<String>)

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY_STREAMS, Params.serializer(), Output.serializer())
}

/** The caller's invites they haven't accepted (feed/activity-invites), newest first, declined ones included. Requires auth. */
object GetActivityInvites {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val invites: List<InviteView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY_INVITES, Params.serializer(), Output.serializer())
}

/**
 * One invite naming the caller, with what it lets them copy: [InviteView.record] and the core and speed channels in [data]. NotFound for
 * anyone but the invitee, and once the invite lapsed, was cancelled or was accepted.
 */
object GetActivityInvite {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        val invite: InviteView,
        /** Null when the activity has no streams. */
        val channels: List<String>? = null,
        val data: ActivityStreamData? = null,
    )

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY_INVITE, Params.serializer(), Output.serializer())
}

/** The followers the caller added to their own [Params.activity], oldest first; empty for anyone else's. */
object GetActivityInvitees {
    @Serializable data class Params(val activity: AtUri)

    @Serializable data class Output(val invitees: List<InviteeView>)

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY_INVITEES, Params.serializer(), Output.serializer())
}

/** Athletes whose reposts of a post the viewer is shown (feed/reposts), most recent first; `NotFound` when they may not see it. */
object GetReposts {
    @Serializable data class Params(val uri: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val uri: AtUri, val reposts: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_REPOSTS, Params.serializer(), Output.serializer())
}

/** Quotes of a post the viewer is shown (feed/quote-posts), newest first by feed position; `NotFound` when they may not see it. */
object GetQuotes {
    @Serializable data class Params(val uri: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val posts: List<PostView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_QUOTES, Params.serializer(), Output.serializer())
}

object GetLikes {
    @Serializable data class Params(val uri: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val uri: AtUri, val likes: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_LIKES, Params.serializer(), Output.serializer())
}

/**
 * An activity's comments, oldest first, a page at a time ([limit], [cursor]), by the same rule as its `commentCount`, plus hidden ones
 * (marked) for its athlete and their commenters. Given [Params.uris], just those of them listed for the viewer instead, with no cursor.
 */
object GetComments {
    /** Most [Params.uris] one request may carry. */
    const val MAX_URIS = 25

    @Serializable
    data class Params(
        /** The activity. */
        val uri: AtUri,
        val limit: Int? = null,
        val cursor: String? = null,
        /** Lookup mode: instead of a page, these comments and replies only, at most [MAX_URIS]; [limit] and [cursor] are ignored. */
        val uris: List<AtUri>? = null,
        /** Thread mode: a page of this top-level comment's replies in [Output.comments]. Not allowed with [uris]. */
        val root: AtUri? = null,
    )

    @Serializable
    data class Output(
        val uri: AtUri,
        /** Page mode: the page's listed top-level comments, for clients from before replies. Lookup and thread mode: the result. */
        val comments: List<CommentView>,
        val cursor: String? = null,
        /** Page mode only: the page's threads. */
        val threads: List<ThreadView>? = null,
    )

    val method = XrpcQuery(Nsid.FEED_GET_COMMENTS, Params.serializer(), Output.serializer())
}

object GetProfile {
    @Serializable data class Params(val actor: String)

    val method = XrpcQuery(Nsid.ACTOR_GET_PROFILE, Params.serializer(), ProfileView.serializer())
}

object GetFollowers {
    @Serializable data class Params(val actor: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val subject: ProfileViewBasic, val followers: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GRAPH_GET_FOLLOWERS, Params.serializer(), Output.serializer())
}

object GetFollows {
    @Serializable data class Params(val actor: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val subject: ProfileViewBasic, val follows: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GRAPH_GET_FOLLOWS, Params.serializer(), Output.serializer())
}

/** Accounts whose follows of the caller wait for approval, newest first. Includes ones the caller declined. Requires auth. */
object GetFollowRequests {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val requests: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GRAPH_GET_FOLLOW_REQUESTS, Params.serializer(), Output.serializer())
}

/** Accounts the caller blocks, from either kind of block record, newest first. Requires auth. */
object GetBlocks {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val blocks: List<BlockView>, val cursor: String? = null)

    /** `#blockView`: [sources] holds [BlockSource] values; only an [BlockSource.APP] block can be removed by this app. */
    @Immutable @Serializable data class BlockView(val actor: ProfileViewBasic, val sources: List<String>, val createdAt: Instant)

    val method = XrpcQuery(Nsid.GRAPH_GET_BLOCKS, Params.serializer(), Output.serializer())
}

/** Known values of [GetBlocks.BlockView.sources]. */
object BlockSource {
    /** An `app.activitytracker.graph.block` in the athlete's interactions space. */
    const val APP = "app"

    /** An `app.bsky.graph.block` in the athlete's repo. */
    const val BLUESKY = "bluesky"
}

/** Accounts the caller mutes, newest first. Requires auth. */
object GetMutes {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val mutes: List<ProfileViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.GRAPH_GET_MUTES, Params.serializer(), Output.serializer())
}

/** Athletes of this app matching [Params.q] by handle, display name or DID, best matches first. Requires auth. */
object SearchActors {
    @Serializable data class Params(val q: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val actors: List<ProfileViewBasic>, val cursor: String? = null)

    /** The lexicon's `maxLength` for [Params.q]. */
    const val MAX_QUERY_LENGTH = 100

    val method = XrpcQuery(Nsid.ACTOR_SEARCH_ACTORS, Params.serializer(), Output.serializer())
}

/** A segment, with the signed-in viewer's own fastest effort on it. `NotFound` when it isn't indexed. */
object GetSegment {
    @Serializable data class Params(val uri: AtUri)

    @Serializable
    data class Output(
        val segment: SegmentView,
        /** The segment's terrain profile, only when [SegmentView.elevationSource] is [SegmentElevationSource.TERRAIN]. */
        val elevationProfile: ElevationProfile? = null,
        /**
         * The segment group's other segments the viewer could find (segments/segment-groups), earliest indexed first; empty when it's
         * alone.
         */
        val groupMembers: List<GroupMember> = emptyList(),
    )

    /** `app.activitytracker.feed.getSegment#groupMember`: another segment of the segment group. */
    @Immutable
    @Serializable
    data class GroupMember(
        val uri: AtUri,
        /** A [SegmentSportGroup] value. */
        val sport: String,
        /** A [SegmentKind] value; null means [SegmentKind.RUN]. */
        val kind: String? = null,
        /** Its current name. */
        val name: String,
        /** Its line, encoded as [SegmentRecord.line] is. */
        val line: String,
    )

    val method = XrpcQuery(Nsid.FEED_GET_SEGMENT, Params.serializer(), Output.serializer())
}

/**
 * Segments whose line passes through a box (1e-7 degrees), at most [MAX_SPAN_E7] on either side, else `InvalidRequest`. One request
 * examines a bounded number of segments, so a page may hold fewer than `limit`, or none, with a cursor: keep paging while there is one.
 * Only a page without a cursor ends the search.
 */
object SearchSegments {
    @Serializable
    data class Params(
        val minLat: Int,
        val minLng: Int,
        val maxLat: Int,
        val maxLng: Int,
        /** Only this [SegmentSportGroup]. */
        val sport: String? = null,
        /** Only these [SegmentSportGroup]s, at most [SegmentSportGroup.all]'s count; when set, [sport] is ignored. */
        val sports: List<String>? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val segments: List<SegmentView>, val cursor: String? = null)

    /** One degree, in 1e-7 degrees. */
    const val MAX_SPAN_E7 = 10_000_000

    val method = XrpcQuery(Nsid.FEED_SEARCH_SEGMENTS, Params.serializer(), Output.serializer())
}

/**
 * Segments whose current name contains `q`, best match first and then nearest `near` (segments/segment-records), never lifts. The box (1e-7
 * degrees) and the centre are each optional but whole, else `InvalidRequest`; with a box, a page may hold fewer than `limit`, or none, with
 * a cursor: keep paging while there is one. Results are segment groups (segments/segment-groups), each ranked by its best match: a page
 * holds every member of its segment groups the search would serve, next to each other, so `limit` and the cursor count segment groups, not
 * segments.
 */
object SearchSegmentNames {
    @Serializable
    data class Params(
        val q: String,
        val minLat: Int? = null,
        val minLng: Int? = null,
        val maxLat: Int? = null,
        val maxLng: Int? = null,
        val nearLat: Int? = null,
        val nearLng: Int? = null,
        /** Only this [SegmentSportGroup]. */
        val sport: String? = null,
        /** Only these [SegmentSportGroup]s, at most [SegmentSportGroup.all]'s count; when set, [sport] is ignored. */
        val sports: List<String>? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val segments: List<SegmentView>, val cursor: String? = null)

    /** The lexicon's `maxLength` for [Params.q]. */
    const val MAX_QUERY_LENGTH = 100

    val method = XrpcQuery(Nsid.FEED_SEARCH_SEGMENT_NAMES, Params.serializer(), Output.serializer())
}

/**
 * A trail or road and every segment on it the viewer could find, never lifts (segments/segment-paths). `NotFound` when it isn't indexed.
 */
object GetPath {
    @Serializable data class Params(val uri: AtUri)

    /**
     * [sections]: the path's sections holding any of [segments], in its record's order, each with only those segments. [profile]: its
     * terrain profile (segments/path-profile), null when none of its pieces has one.
     */
    @Serializable
    data class Output(
        val path: PathView,
        val segments: List<SegmentView>,
        val sections: List<SectionView> = emptyList(),
        val profile: PathProfile? = null,
        /** Each of [segments]' leaderboard leaders (segments/segment-leaderboards); a segment with none is left out. */
        val leaders: List<SegmentLeader> = emptyList(),
    )

    /**
     * `app.activitytracker.feed.getPath#segmentLeader`: [segment]'s default leaderboard of type [board], all time and everyone, its first
     * entry and the viewer's own, as [GetSegmentLeaderboard] serves them.
     */
    @Immutable
    @Serializable
    data class SegmentLeader(val segment: AtUri, val board: String, val leader: LeaderboardEntry, val viewer: LeaderboardEntry? = null)

    /**
     * `app.activitytracker.feed.getPath#pathProfile`: each covered line piece's profile in the lines' order, the meters they climb ([gain])
     * and descend ([loss]) together, and where each returned segment lies along one ([spans]).
     */
    @Immutable
    @Serializable
    data class PathProfile(val pieces: List<PieceProfile>, val gain: Int, val loss: Int, val spans: List<SegmentSpan>)

    /**
     * `app.activitytracker.feed.getPath#pieceProfile`: the line piece at [piece] in [PathView.lines], its smoothed terrain [heights] in
     * decimeters evenly spaced from its start to its end, its [lengthMeters], and its steepest grade in tenths of a percent.
     */
    @Immutable
    @Serializable
    data class PieceProfile(val piece: Int, val heights: List<Int>, val lengthMeters: Long, val maxGrade: Int? = null)

    /**
     * `app.activitytracker.feed.getPath#segmentSpan`: the returned [segment] lies along the piece at [piece] from [startMeters] to
     * [endMeters] along it, nearer end first.
     */
    @Immutable @Serializable data class SegmentSpan(val segment: AtUri, val piece: Int, val startMeters: Long, val endMeters: Long)

    /**
     * `app.activitytracker.feed.getPath#sectionView`: a section of the path, the URIs of the returned segments in it, and its land
     * manager's [description] and [photo] (segments/path-media), null for none.
     */
    @Immutable
    @Serializable
    data class SectionView(
        val name: String,
        val segments: List<AtUri>,
        val description: OfficialTextView? = null,
        val photo: OfficialPhotoView? = null,
    )

    val method = XrpcQuery(Nsid.FEED_GET_PATH, Params.serializer(), Output.serializer())
}

/** The views of up to [MAX_URIS] trails and roads, leaving out those not indexed (segments/segment-paths). */
object GetPaths {
    @Serializable data class Params(val uris: List<AtUri>)

    @Serializable data class Output(val paths: List<PathView>)

    /** The lexicon's `maxLength` for [Params.uris]. */
    const val MAX_URIS = 25

    val method = XrpcQuery(Nsid.FEED_GET_PATHS, Params.serializer(), Output.serializer())
}

/**
 * Trails and roads, and segment groups on none, found by name (segments/segment-paths): ranked by their best match among the path's name
 * and its segments' current names, then nearest `near`; `limit` and the cursor count results. The box and centre are as
 * [SearchSegmentNames]'s.
 */
object SearchPathNames {
    @Serializable
    data class Params(
        val q: String,
        val minLat: Int? = null,
        val minLng: Int? = null,
        val maxLat: Int? = null,
        val maxLng: Int? = null,
        val nearLat: Int? = null,
        val nearLng: Int? = null,
        /** Count only this [SegmentSportGroup]. */
        val sport: String? = null,
        /** Only these [SegmentSportGroup]s, at most [SegmentSportGroup.all]'s count; when set, [sport] is ignored. */
        val sports: List<String>? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    /** `#result`: a [path], or a [group]'s counted segments on no path; exactly one is set. */
    @Immutable @Serializable data class Result(val path: PathView? = null, val group: List<SegmentView>? = null)

    @Serializable data class Output(val results: List<Result>, val cursor: String? = null)

    /** The lexicon's `maxLength` for [Params.q]. */
    const val MAX_QUERY_LENGTH = 100

    /** The lexicon's `maximum` for [Params.limit]. */
    const val MAX_LIMIT = 50

    val method = XrpcQuery(Nsid.FEED_SEARCH_PATH_NAMES, Params.serializer(), Output.serializer())
}

/** The efforts on an activity the viewer may see, in the order they began; unpaged. `NotFound` when the viewer may not see the activity. */
object GetActivitySegments {
    @Serializable data class Params(val activity: AtUri)

    @Serializable data class Output(val efforts: List<EffortView>)

    val method = XrpcQuery(Nsid.FEED_GET_ACTIVITY_SEGMENTS, Params.serializer(), Output.serializer())
}

/** One athlete's efforts on a segment the viewer may see, fastest first. `NotFound` when the segment isn't indexed. */
object GetSegmentEfforts {
    @Serializable data class Params(val segment: AtUri, val actor: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val efforts: List<EffortView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_SEGMENT_EFFORTS, Params.serializer(), Output.serializer())
}

/**
 * A segment's leaderboard (segments/segment-leaderboards): each athlete's fastest ranked effort the viewer may see, fastest first, plus the
 * viewer's own entry. Only an active segment has entries. `NotFound` when the segment isn't served; `InvalidRequest` for an unknown
 * [Params.period], [Params.scope] or bracket, or [LeaderboardScope.FOLLOWING] without a viewer.
 */
object GetSegmentLeaderboard {
    @Serializable
    data class Params(
        val segment: AtUri,
        /** A [LeaderboardPeriod] value; null means [LeaderboardPeriod.ALL_TIME]. */
        val period: String? = null,
        /** A [LeaderboardScope] value; null means [LeaderboardScope.EVERYONE]. */
        val scope: String? = null,
        /** A [SegmentBoard] value; null means the listed type with the most efforts. */
        val board: String? = null,
        /** A [LeaderboardAgeGroup] value: only athletes in it (segments/leaderboard-brackets). Null means every athlete. */
        val ageGroup: String? = null,
        /** A [LeaderboardWeightClass] value: only athletes in it. Null means every athlete. */
        val weightClass: String? = null,
        /** A [LeaderboardGender] value: only athletes of it. Null means every athlete. */
        val gender: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    /**
     * [board] is the type served (null when the segment has none to list), and [boards] the types the viewer may see ranked efforts of,
     * most first.
     */
    @Serializable
    data class Output(
        val entries: List<LeaderboardEntry>,
        val viewer: LeaderboardEntry? = null,
        val cursor: String? = null,
        val board: String? = null,
        val boards: List<String> = emptyList(),
    )

    val method = XrpcQuery(Nsid.FEED_GET_SEGMENT_LEADERBOARD, Params.serializer(), Output.serializer())
}

object GetSegmentMayors {
    @Serializable
    data class Params(
        val segment: AtUri,
        /** A [MayorPeriod] value; null means [MayorPeriod.LAST_90_DAYS]. */
        val period: String? = null,
        /** A [LeaderboardScope] value; null means [LeaderboardScope.EVERYONE]. */
        val scope: String? = null,
        /** A [SegmentBoard] value; null means the listed type with the most efforts. */
        val board: String? = null,
        /** A [LeaderboardAgeGroup] value: only athletes in it (segments/leaderboard-brackets). Null means every athlete. */
        val ageGroup: String? = null,
        /** A [LeaderboardWeightClass] value: only athletes in it. Null means every athlete. */
        val weightClass: String? = null,
        /** A [LeaderboardGender] value: only athletes of it. Null means every athlete. */
        val gender: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    /**
     * [board] is the type served (null when the segment has none to list), and [boards] the types the viewer may see ranked efforts of,
     * most first.
     */
    @Serializable
    data class Output(
        val entries: List<MayorEntry>,
        val viewer: MayorEntry? = null,
        val cursor: String? = null,
        val board: String? = null,
        val boards: List<String> = emptyList(),
    )

    val method = XrpcQuery(Nsid.FEED_GET_SEGMENT_MAYORS, Params.serializer(), Output.serializer())
}

/**
 * The windows a segment's leaderboard and Mayors board both offer (segments/segment-leaderboards, segments/segment-mayors), in the order
 * clients offer them, shortest first: by the effort's local date, against the AppView's UTC date. [LAST_90_DAYS] is today and the 89 days
 * before it, and weeks start on Monday.
 */
object BoardPeriod {
    const val TODAY = "today"
    const val THIS_WEEK = "thisWeek"
    const val LAST_WEEK = "lastWeek"
    const val THIS_MONTH = "thisMonth"
    const val LAST_MONTH = "lastMonth"
    const val LAST_90_DAYS = "last90Days"
    const val THIS_YEAR = "thisYear"
    const val LAST_YEAR = "lastYear"
    const val ALL_TIME = "allTime"

    val all = listOf(TODAY, THIS_WEEK, LAST_WEEK, THIS_MONTH, LAST_MONTH, LAST_90_DAYS, THIS_YEAR, LAST_YEAR, ALL_TIME)
}

/** Known values of [GetSegmentMayors.Params.period]: the [BoardPeriod]s, [LAST_90_DAYS] by default. */
object MayorPeriod {
    const val TODAY = BoardPeriod.TODAY
    const val THIS_WEEK = BoardPeriod.THIS_WEEK
    const val LAST_WEEK = BoardPeriod.LAST_WEEK
    const val THIS_MONTH = BoardPeriod.THIS_MONTH
    const val LAST_MONTH = BoardPeriod.LAST_MONTH
    const val LAST_90_DAYS = BoardPeriod.LAST_90_DAYS
    const val THIS_YEAR = BoardPeriod.THIS_YEAR
    const val LAST_YEAR = BoardPeriod.LAST_YEAR
    const val ALL_TIME = BoardPeriod.ALL_TIME

    val all = BoardPeriod.all
}

/** Known values of [GetSegmentLeaderboard.Params.period]: the [BoardPeriod]s, [ALL_TIME] by default. */
object LeaderboardPeriod {
    const val TODAY = BoardPeriod.TODAY
    const val THIS_WEEK = BoardPeriod.THIS_WEEK
    const val LAST_WEEK = BoardPeriod.LAST_WEEK
    const val THIS_MONTH = BoardPeriod.THIS_MONTH
    const val LAST_MONTH = BoardPeriod.LAST_MONTH
    const val LAST_90_DAYS = BoardPeriod.LAST_90_DAYS
    const val THIS_YEAR = BoardPeriod.THIS_YEAR
    const val LAST_YEAR = BoardPeriod.LAST_YEAR
    const val ALL_TIME = BoardPeriod.ALL_TIME

    /** Deprecated: what older clients send for [THIS_YEAR]. */
    const val YEAR = "year"

    /** Deprecated: what older clients send for [THIS_MONTH]. */
    const val MONTH = "month"

    /** What clients offer. */
    val all = BoardPeriod.all

    /** [period] as a [BoardPeriod], reading an older client's [YEAR] or [MONTH]; unchanged otherwise. */
    fun current(period: String): String =
        when (period) {
            YEAR -> THIS_YEAR
            MONTH -> THIS_MONTH
            else -> period
        }
}

/** Known values of [GetSegmentLeaderboard.Params.scope] and [GetSegmentMayors.Params.scope]. */
object LeaderboardScope {
    const val EVERYONE = "everyone"
    /** The viewer and the athletes they effectively follow. */
    const val FOLLOWING = "following"

    val all = listOf(EVERYONE, FOLLOWING)
}

/**
 * Known values of [GetSegmentLeaderboard.Params.ageGroup], [GetSegmentMayors.Params.ageGroup] and [LeaderboardBracketsRecord.ageGroup]: the
 * usual leaderboard age groups, by whole years of age.
 */
object LeaderboardAgeGroup {
    const val UNDER_20 = "0-19"
    const val FROM_20 = "20-24"
    const val FROM_25 = "25-34"
    const val FROM_35 = "35-44"
    const val FROM_45 = "45-54"
    const val FROM_55 = "55-64"
    const val FROM_65 = "65-69"
    const val FROM_70 = "70-74"
    const val FROM_75 = "75+"

    val all = listOf(UNDER_20, FROM_20, FROM_25, FROM_35, FROM_45, FROM_55, FROM_65, FROM_70, FROM_75)
}

/**
 * Known values of [GetSegmentLeaderboard.Params.weightClass], [GetSegmentMayors.Params.weightClass] and
 * [LeaderboardBracketsRecord.weightClass]: by whole kilograms rounded down.
 */
object LeaderboardWeightClass {
    const val UNDER_55 = "0-54"
    const val FROM_55 = "55-64"
    const val FROM_65 = "65-74"
    const val FROM_75 = "75-84"
    const val FROM_85 = "85-94"
    const val FROM_95 = "95-104"
    const val FROM_105 = "105-114"
    const val FROM_115 = "115+"

    val all = listOf(UNDER_55, FROM_55, FROM_65, FROM_75, FROM_85, FROM_95, FROM_105, FROM_115)
}

/**
 * Known values of [GetSegmentLeaderboard.Params.gender], [GetSegmentMayors.Params.gender] and [LeaderboardBracketsRecord.gender]: the
 * profile's known genders.
 */
object LeaderboardGender {
    const val FEMALE = "female"
    const val MALE = "male"
    const val NON_BINARY = "nonBinary"

    val all = listOf(FEMALE, MALE, NON_BINARY)
}

/**
 * Checks a line before the caller publishes it as a segment (segments/segment-records): the proposed or active segments of [Input.sport] it
 * would duplicate, earliest indexed first, and how many more new segments the caller may create today. `InvalidRequest` for a malformed
 * line, one outside its group's length bounds, or an unknown group.
 */
object CheckSegment {
    @Serializable
    data class Input(
        /** A [SegmentSportGroup] value. */
        val sport: String,
        /** The line as an encoded polyline at precision 6, as [SegmentRecord.line]. */
        val line: String,
    )

    @Serializable data class Output(val duplicates: List<SegmentView>, val remaining: Int)

    val method = XrpcProcedure(Nsid.FEED_CHECK_SEGMENT, Input.serializer(), Output.serializer())
}

/** Page size bounds shared by every paginated query. */
object Paging {
    const val DEFAULT_LIMIT = 30
    const val MAX_LIMIT = 100

    fun clamp(limit: Int?): Int = (limit ?: DEFAULT_LIMIT).coerceIn(1, MAX_LIMIT)
}

/**
 * `app.activitytracker.space.notifySpace`: the caller's [AthleteSpace] tier or interactions space at [Input.space] exists, so the AppView
 * syncs it.
 */
object NotifySpace {
    @Serializable data class Input(val space: SpaceUri)

    /** Errors the AppView answers with. */
    const val NOT_SPACE_AUTHORITY = "NotSpaceAuthority"
    const val UNSUPPORTED_SPACE = "UnsupportedSpace"

    val method = XrpcProcedure(Nsid.SPACE_NOTIFY_SPACE, Input.serializer(), JsonObject.serializer())
}

// The segment importer's calls (`app.activitytracker.importer.*`), which only the AppView's configured importer account may make.

/**
 * `app.activitytracker.importer.defs#candidate`: a candidate segment staged in the AppView before it's published, validated as a
 * [SegmentRecord] is. Never served by any feed query.
 */
@Serializable
data class SegmentCandidate(
    /** The importer's stable id: [SegmentCandidates.ID_PATTERN]. */
    val id: String,
    /** A [SegmentSportGroup] value. */
    val sport: String,
    val name: String,
    /** The line as an encoded polyline at precision 6, as [SegmentRecord.line]. */
    val line: String,
    /** A [SegmentSource] value. */
    val source: String,
    /** An SPDX identifier, as [SegmentRecord.license]. */
    val license: String,
    /** Who to credit for the line's data, as [SegmentRecord.attribution]. */
    val attribution: String? = null,
    /** A [SegmentKind] value, as [SegmentRecord.kind]; null means [SegmentKind.RUN]. A lift must be [SegmentSportGroup.ALPINE]. */
    val kind: String? = null,
    /** As [SegmentRecord.oneWay]: its sport group may travel the line only this way; null means false. */
    val oneWay: Boolean? = null,
    /** As [SegmentRecord.climb]: a [SegmentClimbs] value, or null for none. */
    val climb: String? = null,
    /** As [SegmentRecord.trail]: what the line's source data says about its trail, or null for nothing. */
    val trail: TrailAttributes? = null,
    /** As [SegmentRecord.features]: the mapped features the line lies along, or null for none. */
    val features: List<String>? = null,
    /**
     * The dataset the line came from (segments/trail-data-quality): `osm`, `usfs`, `nps`, `blm` or a mapped dataset's id, matching
     * [SegmentCandidates.ID_PATTERN]; null from older importers.
     */
    val dataset: String? = null,
)

/**
 * `app.activitytracker.importer.defs#qualityReport`: an import run's quality report (segments/trail-data-quality), aggregates of public
 * source data for operators, never served to athletes.
 */
@Serializable
data class SegmentQualityReport(val datasets: List<DatasetQuality>, val agreement: List<DatasetAgreement>? = null) {
    companion object {
        /** The largest report, encoded, the AppView stores. */
        const val MAX_BYTES = 256 * 1024
    }
}

/** `app.activitytracker.importer.defs#datasetQuality`: one dataset's measures in an import run. */
@Serializable
data class DatasetQuality(
    /** As [SegmentCandidate.dataset]. */
    val dataset: String,
    /** How many trail features (OSM ways, or the dataset's features) the run read. */
    val features: Int,
    /** For each trail detail the dataset gives, how many of its features gave a value. */
    val completeness: List<DetailCount>? = null,
    /** The source layer's last edit, when its service gives one. */
    val lastEdited: Instant? = null,
    /** The median last edit of its features: OSM ways' timestamps, or a mapping's edit date field. */
    val medianEdited: Instant? = null,
    /** Lines over 500 m with fewer than 10 points per km. */
    val sparseLines: Int,
    /** Lines turning back by more than 150 degrees between points under 20 m apart. */
    val spikes: Int,
    /** Line ends within 10 m of another line of the run that they don't join. */
    val missedJunctions: Int,
)

/** `app.activitytracker.importer.defs#detailCount`: how many of a dataset's features gave a [TrailDetail]. */
@Serializable data class DetailCount(val detail: String, val given: Int)

/**
 * `app.activitytracker.importer.defs#agreement`: where [dataset]'s lines share tread with [other]'s and both give [detail], the metres of
 * that ([sharedMeters]) and of those where their values are equal ([agreedMeters]).
 */
@Serializable
data class DatasetAgreement(val dataset: String, val other: String, val detail: String, val sharedMeters: Long, val agreedMeters: Long)

/** `app.activitytracker.importer.defs#rejection`: a staged candidate the AppView refused, and why. */
@Serializable data class SegmentCandidateRejection(val id: String, val reason: String)

/** Limits shared by the candidate calls. */
object SegmentCandidates {
    /** Most candidates in one [PutSegmentCandidates] batch or one [GetRiddenSegmentCandidates] page. */
    const val MAX_BATCH = 500

    /** Longest revision. */
    const val MAX_REVISION_LENGTH = 64

    /** Longest candidate id or region id. */
    const val MAX_ID_LENGTH = 64

    /** What a candidate id and a region id must match. */
    val ID_PATTERN = Regex("[a-z0-9-]{1,$MAX_ID_LENGTH}")

    /** The error a caller other than the configured importer gets. */
    const val NOT_IMPORTER = "NotImporter"
}

/**
 * `app.activitytracker.importer.putSegmentCandidates`: stages up to [SegmentCandidates.MAX_BATCH] of a region's candidates for one import
 * run, storing or replacing each by its id; returns those that failed validation.
 */
object PutSegmentCandidates {
    @Serializable data class Input(val region: String, val revision: String, val candidates: List<SegmentCandidate>)

    @Serializable data class Output(val rejected: List<SegmentCandidateRejection>)

    val method = XrpcProcedure(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES, Input.serializer(), Output.serializer())
}

/**
 * `app.activitytracker.importer.finishSegmentCandidates`: removes the region's candidates not staged in [Input.revision], and stores the
 * run's quality report when given.
 */
object FinishSegmentCandidates {
    /** [quality] replaces the region's earlier report; null leaves it in place. */
    @Serializable data class Input(val region: String, val revision: String, val quality: SegmentQualityReport? = null)

    /**
     * [qualityStored] says whether a given report was stored (one over [SegmentQualityReport.MAX_BYTES] isn't); null when none was given.
     */
    @Serializable data class Output(val removed: Int, val qualityStored: Boolean? = null)

    val method = XrpcProcedure(Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES, Input.serializer(), Output.serializer())
}

/** `app.activitytracker.importer.getRiddenSegmentCandidates`: a region's ridden candidates by id, with no counts, athletes or dates. */
object GetRiddenSegmentCandidates {
    @Serializable data class Params(val region: String, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val candidates: List<SegmentCandidate>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.IMPORTER_GET_RIDDEN_SEGMENT_CANDIDATES, Params.serializer(), Output.serializer())
}

/**
 * The live run segments crossing a box of at most [SearchSegments.MAX_SPAN_E7], each with its line and sport group, for the segment
 * importer only (segments/segment-paths).
 */
object GetSegmentLines {
    @Serializable
    data class Params(
        val minLat: Int,
        val minLng: Int,
        val maxLat: Int,
        val maxLng: Int,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    /** `#segmentLine`: a [SegmentSportGroup] value as [sport]. */
    @Serializable data class SegmentLine(val uri: AtUri, val sport: String, val line: String)

    @Serializable data class Output(val segments: List<SegmentLine>, val cursor: String? = null)

    /** The lexicon's `maximum` for [Params.limit]. */
    const val MAX_LIMIT = 500

    val method = XrpcQuery(Nsid.IMPORTER_GET_SEGMENT_LINES, Params.serializer(), Output.serializer())
}

/**
 * `app.activitytracker.importer.defs#duplicateCheck`: a staged candidate, the live segments it duplicates (none when it's new), and the
 * [candidate] as staged, which the importer publishes rather than any copy of its own.
 */
@Serializable data class SegmentCandidateCheck(val id: String, val duplicates: List<AtUri>, val candidate: SegmentCandidate? = null)

/**
 * `app.activitytracker.importer.checkSegmentCandidates`: checks up to [SegmentCandidates.MAX_BATCH] of a region's staged candidates, by id,
 * for duplicates of live segments, writing nothing. An id not staged in the region is left out of [Output.candidates].
 */
object CheckSegmentCandidates {
    @Serializable data class Input(val region: String, val ids: List<String>)

    @Serializable data class Output(val candidates: List<SegmentCandidateCheck>)

    val method = XrpcProcedure(Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES, Input.serializer(), Output.serializer())
}

/**
 * `app.activitytracker.importer.defs#handoff`: a removed active segment or dive site to republish under [id] (segments/segment-handoffs): a
 * segment's [sport], [segmentKind] and [line], or a site's centre ([lat], [lng], in 1e-7 degrees) and [radius] (metres), and its original
 * [name].
 */
@Serializable
data class SubjectHandoff(
    val id: String,
    /** [SEGMENT] or [SITE]. */
    val kind: String,
    val name: String,
    val sport: String? = null,
    val segmentKind: String? = null,
    val line: String? = null,
    val lat: Int? = null,
    val lng: Int? = null,
    val radius: Int? = null,
) {
    companion object {
        const val SEGMENT = "segment"
        const val SITE = "site"
    }
}

/** `app.activitytracker.importer.getHandoffs`: pending handoffs by id, with nothing about riders, divers or the old creator. */
object GetHandoffs {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val handoffs: List<SubjectHandoff>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.IMPORTER_GET_HANDOFFS, Params.serializer(), Output.serializer())
}

/** A dive site, whatever its status (dive-sites/site-records). `NotFound` when it isn't indexed or served. */
object GetDiveSite {
    @Serializable data class Params(val uri: AtUri)

    @Serializable data class Output(val site: DiveSiteView)

    val method = XrpcQuery(Nsid.FEED_GET_DIVE_SITE, Params.serializer(), Output.serializer())
}

/**
 * Dive sites whose centre lies in a box (1e-7 degrees), at most [SearchSegments.MAX_SPAN_E7] on either side, else `InvalidRequest`: active
 * ones to everyone, proposed ones only to their creator and divers. Keep paging while there is a cursor.
 */
object SearchDiveSites {
    @Serializable
    data class Params(
        val minLat: Int,
        val minLng: Int,
        val maxLat: Int,
        val maxLng: Int,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val sites: List<DiveSiteView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_SEARCH_DIVE_SITES, Params.serializer(), Output.serializer())
}

/**
 * Dive sites whose current name contains `q`, best match first and then nearest `near` (dive-sites/site-records), serving the sites
 * [SearchDiveSites] would. The box (1e-7 degrees, holding the site's centre) and the centre are each optional but whole, else
 * `InvalidRequest`.
 */
object SearchDiveSiteNames {
    @Serializable
    data class Params(
        val q: String,
        val minLat: Int? = null,
        val minLng: Int? = null,
        val maxLat: Int? = null,
        val maxLng: Int? = null,
        val nearLat: Int? = null,
        val nearLng: Int? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val sites: List<DiveSiteView>, val cursor: String? = null)

    /** The lexicon's `maxLength` for [Params.q]. */
    const val MAX_QUERY_LENGTH = 100

    val method = XrpcQuery(Nsid.FEED_SEARCH_DIVE_SITE_NAMES, Params.serializer(), Output.serializer())
}

/**
 * Checks a centre before the caller publishes it as a dive site: the proposed or active sites it would duplicate, earliest indexed first,
 * and how many more new sites the caller may create today. Needs a signed-in caller.
 */
object CheckDiveSite {
    /** 1e-7 degrees. */
    @Serializable data class Input(val lat: Int, val lng: Int)

    @Serializable data class Output(val duplicates: List<DiveSiteView>, val remaining: Int)

    /** A centre within this many meters of a live site's duplicates it. */
    const val DUPLICATE_METERS = 50

    val method = XrpcProcedure(Nsid.FEED_CHECK_DIVE_SITE, Input.serializer(), Output.serializer())
}

/** A site's visits the viewer may see, newest first, as their dives. `NotFound` when the site isn't served. */
object GetDiveSiteDives {
    @Serializable data class Params(val site: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val dives: List<ActivityView>, val cursor: String? = null)

    /** At most this many dives a page. */
    const val MAX_LIMIT = 50

    /** [limit] within 1 to [MAX_LIMIT], [Paging.DEFAULT_LIMIT] when absent. */
    fun clamp(limit: Int?): Int = Paging.clamp(limit).coerceAtMost(MAX_LIMIT)

    val method = XrpcQuery(Nsid.FEED_GET_DIVE_SITE_DIVES, Params.serializer(), Output.serializer())
}

/** A site's conditions over the dives the viewer may see, with their Dive category; null when there are none. */
object GetDiveSiteConditions {
    @Serializable data class Params(val site: AtUri)

    @Serializable data class Output(val conditions: DiveSiteConditions? = null)

    /** At most this many of the newest visible visits are aggregated. */
    const val MAX_DIVES = 2_000

    val method = XrpcQuery(Nsid.FEED_GET_DIVE_SITE_CONDITIONS, Params.serializer(), Output.serializer())
}

/**
 * A site's Regulars board (dive-sites/site-regulars). Only an active site has entries. `NotFound` when the site isn't served;
 * `InvalidRequest` for an unknown [Params.period] or [Params.scope], or [LeaderboardScope.FOLLOWING] without a viewer.
 */
object GetDiveSiteRegulars {
    @Serializable
    data class Params(
        val site: AtUri,
        /** A [RegularsPeriod] value; null means [RegularsPeriod.ALL_TIME]. */
        val period: String? = null,
        /** A [LeaderboardScope] value; null means [LeaderboardScope.EVERYONE]. */
        val scope: String? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable
    data class Output(val entries: List<DiveSiteRegularEntry>, val viewer: DiveSiteRegularEntry? = null, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_DIVE_SITE_REGULARS, Params.serializer(), Output.serializer())
}

/** Known values of [GetDiveSiteRegulars.Params.period]: by the dive's local date, against the AppView's UTC date. */
object RegularsPeriod {
    const val ALL_TIME = MayorPeriod.ALL_TIME
    const val THIS_YEAR = MayorPeriod.THIS_YEAR
    const val LAST_YEAR = MayorPeriod.LAST_YEAR

    val all = listOf(ALL_TIME, THIS_YEAR, LAST_YEAR)
}

/** `app.activitytracker.importer.defs#sitePosition`: an extracted dive site's id (its rkey) and centre, in 1e-7 degrees. */
@Serializable data class DiveSitePosition(val id: String, val lat: Int, val lng: Int)

/**
 * `app.activitytracker.importer.checkDiveSites`: checks up to [SegmentCandidates.MAX_BATCH] extracted sites for duplicates of live ones,
 * writing nothing, in the order given. Only the segment importer may call it.
 */
object CheckDiveSites {
    @Serializable data class Input(val sites: List<DiveSitePosition>)

    @Serializable data class Output(val sites: List<SegmentCandidateCheck>)

    val method = XrpcProcedure(Nsid.IMPORTER_CHECK_DIVE_SITES, Input.serializer(), Output.serializer())
}

/**
 * A club's discussion threads (clubs/club-discussions): pinned ones first, newest pin first, then the rest by last activity, each with only
 * the start of its text. `NotAllowed` to a viewer who may not read the club's feed, as [GetClubFeed].
 */
object GetThreads {
    @Serializable data class Params(val club: Did, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val threads: List<ClubThreadView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_GET_THREADS, Params.serializer(), Output.serializer())
}

/**
 * One club discussion thread with its whole text, to a viewer who may read its club's feed; `NotFound` otherwise. Its comments come from
 * [GetComments] naming the thread.
 */
object GetThread {
    @Serializable
    data class Params(
        /** The `club.thread`. */
        val uri: AtUri,
    )

    @Serializable data class Output(val thread: ClubThreadView)

    val method = XrpcQuery(Nsid.CLUB_GET_THREAD, Params.serializer(), Output.serializer())
}
