package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `app.activitytracker.actor.defs#profileViewBasic` */
@Immutable
@Serializable
data class ProfileViewBasic(
    val did: Did,
    val handle: Handle,
    val displayName: String? = null,
    /** URL of the athlete's profile picture. */
    val avatar: String? = null,
    /** Labels on the athlete's account; null when there are none. */
    val labels: List<LabelView>? = null,
    /** The sports the athlete lists, as `Sport` tokens; null when none. Public. */
    val sports: List<String>? = null,
    /** The signed-in caller's relationship to the athlete; null signed out, and in views that don't list people. */
    val viewer: ProfileViewerState? = null,
    /** The athlete's newest activity the caller may see; served only in lists of people, never on block or mute lists. */
    val latestActivity: LatestActivity? = null,
)

/** `app.activitytracker.actor.defs#latestActivity`: a listed athlete's newest activity the caller may see, in brief. */
@Immutable
@Serializable
data class LatestActivity(
    val uri: AtUri,
    /** A `Sport` token. */
    val sport: String,
    /** Meters; null when the activity has none. */
    val distance: Long? = null,
    /** When it started, only when the caller may see the activity's Start time category. */
    val startedAt: Instant? = null,
)

/** `app.activitytracker.actor.defs#profileView` */
@Immutable
@Serializable
data class ProfileView(
    val did: Did,
    val handle: Handle,
    val displayName: String? = null,
    val description: String? = null,
    /** URL of the athlete's profile picture. */
    val avatar: String? = null,
    /** Only the details this viewer may see. */
    val details: ProfileDetails? = null,
    val units: String? = null,
    /** A [FollowPolicy] value. */
    val followPolicy: String? = null,
    /** The sports the athlete lists, as `Sport` tokens; null when none. Public. */
    val sports: List<String>? = null,
    /** When the athlete's profile record says it was created. */
    val createdAt: Instant? = null,
    val activitiesCount: Long? = null,
    val followersCount: Long? = null,
    val followsCount: Long? = null,
    val viewer: ProfileViewerState? = null,
    /** Labels on the athlete's account and their profile record; null when there are none. */
    val labels: List<LabelView>? = null,
)

@Immutable
@Serializable
data class ProfileViewerState(
    /** The viewer's follow record, whether it counts yet or not. */
    val following: AtUri? = null,
    /** True while [following] waits for the athlete's approval. */
    val followRequested: Boolean? = null,
    /** The athlete's follow of the viewer, only once it counts (not while it waits for the viewer's approval). */
    val followedBy: AtUri? = null,
    /** The viewer's own block of the athlete. Never set for the athlete's block of the viewer. */
    val blocking: AtUri? = null,
    /** The viewer's own mute of the athlete. */
    val muting: AtUri? = null,
)

/** `app.activitytracker.feed.defs#activityView` */
@Immutable
@Serializable
data class ActivityView(
    val uri: AtUri,
    val cid: Cid,
    val author: ProfileViewBasic,
    val record: ActivityRecord,
    /** Likes from athletes who, like the viewer, may see the activity at its current [visibility]. */
    val likeCount: Long,
    /** Comments from athletes who may see the activity at its current [visibility], written for an audience that admits the viewer. */
    val commentCount: Long,
    val indexedAt: Instant,
    /** A [Visibility] value, from where the record is stored; null means [Visibility.PUBLIC]. Read it through [visibilityOrPublic]. */
    val visibility: String? = null,
    val viewer: ActivityViewerState? = null,
    /** Other recordings of this activity ([ActivityRecord.recordingOf]), oldest first; null when it has none. */
    val recordings: List<RecordingView>? = null,
    /**
     * A combined activity's members ([ActivityRecord.combined]) the AppView admits, oldest first; null on an activity that combines
     * nothing. [likeCount] and [commentCount] include the likes and comments on them.
     */
    val members: List<MemberView>? = null,
    /** On a member, the combined activity it's part of; null otherwise. */
    val combinedInto: AtUri? = null,
    /** [record]'s media, with URLs to load them from; null when it has none. */
    val media: List<ActivityMediaView>? = null,
    /**
     * The activity's [ActivityDetailsRecord]s from the tiers the viewer is admitted to, widest first; null when there are none. Read the
     * activity through [effectiveRecord], which lays them over [record].
     */
    val details: List<DetailsView>? = null,
    /** Labels on the activity, which cover its photos too; its author's are on [author]. Null when there are none. */
    val labels: List<LabelView>? = null,
    /**
     * The gear the activity lists that the viewer may see (in a tier of its gear category they're admitted to, and an item they may see
     * that still exists), in the athlete's order; null when there is none. [record] and [details] carry only these items' URIs.
     */
    val gear: List<GearView>? = null,
    /**
     * Other athletes' activities this one was done together with (feed/group-activities) that the viewer may see, most recently paired
     * first; null when there are none.
     */
    val group: List<GroupPartner>? = null,
    /**
     * The dive site this dive visited (dive-sites/site-visits), when the viewer may see the visit; null otherwise, when the record's own
     * [ActivityDive.site] text is all there is.
     */
    val diveSite: DiveSiteViewBasic? = null,
    /**
     * The club event this activity is linked to (clubs/club-events), when the viewer is a confirmed member of its club who may see the link
     * in its Who went; null otherwise.
     */
    val clubEvent: ActivityClubEvent? = null,
) {
    /** [visibility] as a known value: [Visibility.PUBLIC] when absent, [Visibility.SELF] when unknown. */
    val visibilityOrPublic: String
        get() = Visibility.known(visibility)
}

@Immutable @Serializable data class ActivityViewerState(val like: AtUri? = null)

/** `app.activitytracker.feed.defs#commentViewerState`: the viewer's [like] on a comment. */
@Immutable @Serializable data class CommentViewerState(val like: AtUri? = null)

/**
 * `app.activitytracker.moderation.defs#label`: a label from a labeler the AppView trusts, already checked, newest, neither negated nor
 * expired. [value] is an open set: clients ignore values they don't know. [reason] is why a club labeled it, on a club's own label when the
 * club said (clubs/club-moderation).
 */
@Immutable @Serializable data class LabelView(val src: Did, @SerialName("val") val value: String, val reason: ClubLabelReason? = null)

/** `app.activitytracker.feed.defs#detailsView`: a details record and the tier ([Visibility] value) it's stored in. */
@Immutable @Serializable data class DetailsView(val visibility: String, val record: ActivityDetailsRecord)

/** `app.activitytracker.feed.defs#groupPartner`: another athlete's activity done together with this one. */
@Immutable @Serializable data class GroupPartner(val author: ProfileViewBasic, val uri: AtUri)

/**
 * `app.activitytracker.feed.defs#inviteView`: an [ActivityInviteRecord] naming the viewer (feed/activity-invites). [record] holds only the
 * activity's core fields and its [DetailCategory.START_TIME], [DetailCategory.MAP] and [DetailCategory.SPEED] fields, merged from every
 * tier: what the invite lets the viewer copy.
 */
@Immutable
@Serializable
data class InviteView(
    val uri: AtUri,
    val activity: AtUri,
    val inviter: ProfileViewBasic,
    val record: ActivityRecord,
    val createdAt: Instant,
)

/** `app.activitytracker.feed.defs#inviteeView`: one follower the athlete added to their own activity, as they see it. */
@Immutable
@Serializable
data class InviteeView(
    val uri: AtUri,
    val invitee: ProfileViewBasic,
    /** An [InviteStatus] value. */
    val status: String,
    val createdAt: Instant,
    /** The invitee's copy, once [InviteStatus.JOINED]. */
    val copy: AtUri? = null,
)

/** Known values of [InviteeView.status]. An open string: an unknown one reads as [PENDING]. */
object InviteStatus {
    /** Not accepted yet, including declined, which the AppView never learns. */
    const val PENDING = "pending"
    /** The invitee's copy is paired with the activity. */
    const val JOINED = "joined"
}

/** `app.activitytracker.feed.defs#memberView`: one recording a combined activity is built from. */
@Immutable
@Serializable
data class MemberView(
    val uri: AtUri,
    val startedAt: Instant,
    /** Seconds. */
    val elapsedTime: Long,
    /** A [Sport] value. */
    val sport: String? = null,
    val device: String? = null,
)

/** `app.activitytracker.feed.defs#recordingView`: another device's recording of an activity. */
@Immutable @Serializable data class RecordingView(val uri: AtUri, val startedAt: Instant, val device: String? = null)

/** `app.activitytracker.feed.defs#commentView` */
@Immutable
@Serializable
data class CommentView(
    val uri: AtUri,
    val cid: Cid,
    val author: ProfileViewBasic,
    val text: String,
    val createdAt: Instant,
    /** The activity's athlete hid it. Set only for the athlete and the commenter, the only viewers a hidden comment is listed for. */
    val hidden: Boolean? = null,
    /** The [Visibility] it was written for, which caps a reply to it. Null means [Visibility.PUBLIC]. */
    val audience: String? = null,
    /** On a reply, its thread's top-level comment ([ReplyRef.root]). */
    val root: StrongRef? = null,
    /** On a reply, the comment it answers ([ReplyRef.parent]). */
    val parent: StrongRef? = null,
    /** Labels on the comment; its commenter's are on [author]. Null when there are none. */
    val labels: List<LabelView>? = null,
    /** Distinct athletes whose like the viewer is shown, while they may still see the comment. Null from an AppView that doesn't count. */
    val likeCount: Long? = null,
    val viewer: CommentViewerState? = null,
) {
    /** This comment as a strong ref, for a reply to it. */
    val ref: StrongRef
        get() = StrongRef(uri, cid)
}

/**
 * `app.activitytracker.feed.defs#threadView`: a top-level comment and its oldest replies listed for the viewer. A null [root] is the
 * placeholder for a top-level comment not listed for the viewer while some of its replies are; nothing says why.
 */
@Immutable
@Serializable
data class ThreadView(
    /** The top-level comment's URI. */
    val uri: AtUri,
    val root: CommentView? = null,
    /** At most three, oldest first. */
    val replies: List<CommentView>,
    /** Replies listed for the viewer, of which [replies] are the first. */
    val replyCount: Int,
    /** For [GetComments.Params.root], when [replyCount] is more than [replies] holds. */
    val repliesCursor: String? = null,
)

/**
 * `app.activitytracker.feed.defs#elevationProfile`: a segment's smoothed terrain heights in decimeters, evenly spaced along its line from
 * its start to its end, so each is [SegmentView.distanceMeters] / ([heights] size - 1) apart.
 */
@Immutable
@Serializable
data class ElevationProfile(
    val heights: List<Int>,
    /**
     * The steepest absolute grade along the line, in tenths of a percent, each measured over about 50 m of the smoothed terrain [heights]
     * come from, at full sample resolution. Null on a profile derived before it was.
     */
    val maxGrade: Int? = null,
)

/** `app.activitytracker.feed.defs#segmentView` */
@Immutable
@Serializable
data class SegmentView(
    val uri: AtUri,
    val cid: Cid,
    val creator: ProfileViewBasic,
    val record: SegmentRecord,
    /** The line's length in meters, computed by the AppView. */
    val distanceMeters: Long,
    /** A [SegmentStatus] value, derived by the AppView; null or unknown means [SegmentStatus.ACTIVE]. */
    val status: String? = null,
    /** The earlier segment this one duplicates, when [status] is [SegmentStatus.DUPLICATE]. */
    val duplicateOf: AtUri? = null,
    /**
     * The segment naming this one's segment group (segments/segment-groups): segments of one kind following the same path, in any sport
     * group and either direction, share it. Null from older AppViews; use [groupKey].
     */
    val group: AtUri? = null,
    /** The trails and roads it lies on (segments/segment-paths), derived by the AppView; empty when none, and for a lift. */
    val paths: List<AtUri> = emptyList(),
    /**
     * Meters climbed from start to end, derived by the AppView: from smoothed terrain wherever it covers the whole line, else from enough
     * distinct athletes' efforts; null when it has none.
     */
    val elevationGain: Long? = null,
    /** Meters descended from start to end, derived by the AppView; null when it has none. */
    val elevationLoss: Long? = null,
    /** A [SegmentElevationSource] value: where [elevationGain] and [elevationLoss] came from; null when they're null. */
    val elevationSource: String? = null,
    /**
     * Whether its sport group may travel its line only this way (segments/segment-direction): true only for the segment importer's segment
     * whose record says so; null otherwise.
     */
    val oneWay: Boolean? = null,
    /**
     * A [SegmentClimbs] value: as [SegmentRecord.climb], served only for the segment importer's segment (segments/segment-direction); null
     * otherwise, when the apps judge from [elevationGain] and [elevationLoss].
     */
    val climb: String? = null,
    /**
     * The effective trail details (segments/trail-detail-suggestions): each adopted community value over the importer's, the importer's
     * from [SegmentRecord.trail] only for the segment importer's segment, cleaned; null when nothing is known.
     */
    val trail: TrailAttributes? = null,
    /** One entry per detail [trail] holds: where it came from and, from `getSegment`, how riders confirmed it. */
    val trailDetails: List<TrailDetailInfo> = emptyList(),
    /** Open trail detail suggestions the viewer may see; only from `getSegment`. */
    val trailSuggestions: List<TrailDetailSuggestionView> = emptyList(),
    /** What riders reported (segments/trail-reports), as the viewer may see it; its photos only from `getSegment`. Null with no reports. */
    val conditions: TrailConditions? = null,
    /**
     * The current name: the latest adopted community name in effect, or [record]'s name (the original) when there's none. Null from older
     * AppViews; use [currentName].
     */
    val name: String? = null,
    /** Adopted names still in effect, newest first; only from `getSegment`. */
    val nameHistory: List<SegmentNameAdoption> = emptyList(),
    /** Open name proposals the viewer may see; only from `getSegment`. */
    val nameProposals: List<SegmentNameProposalView> = emptyList(),
    val viewer: SegmentViewerState? = null,
    /** What its land manager says right now (segments/official-trail-status); null when nothing current is known. */
    val officialStatus: OfficialStatus? = null,
) {
    /** [name], or the original name when the AppView didn't send one. */
    val currentName: String
        get() = name ?: record.name

    /** [group], or the segment itself when the AppView didn't send one. */
    val groupKey: AtUri
        get() = group ?: uri
}

/** `app.activitytracker.feed.defs#pathView`: a trail or road (segments/segment-paths) as the viewer sees it. */
@Immutable
@Serializable
data class PathView(
    val uri: AtUri,
    val cid: Cid,
    /** A [PathKind] value. */
    val kind: String,
    val name: String,
    /** As [PathRecord.lines]. */
    val lines: List<String>,
    /** The pieces' length together, in meters, computed by the AppView. */
    val lengthMeters: Long,
    /** A [SegmentSource] value. */
    val source: String,
    val license: String,
    val attribution: String? = null,
    /** The [SegmentSportGroup]s of the segments on it the viewer could find, in app order. */
    val sports: List<String> = emptyList(),
    /** How many segment groups those segments form. */
    val groupCount: Int = 0,
    /**
     * The sport groups among [sports] that go it one way only, other than alpine, each with its way, in app order (segments/segment-paths).
     */
    val oneWays: List<PathOneWay> = emptyList(),
    /** As [PathRecord.trail], cleaned (segments/trail-attributes); null when nothing is known. */
    val trail: TrailAttributes? = null,
    /** What its land manager says right now (segments/official-trail-status); null when nothing current is known. */
    val officialStatus: OfficialStatus? = null,
    /** As [PathRecord.description] (segments/path-media); null for none. */
    val description: OfficialTextView? = null,
    /** As [PathRecord.photo], linked through the AppView (segments/path-media); null for none. */
    val photo: OfficialPhotoView? = null,
)

/** `app.activitytracker.feed.defs#officialTextView`: a land manager's text about a trail (segments/path-media). */
@Immutable @Serializable data class OfficialTextView(val text: String, val attribution: String, val license: String)

/**
 * `app.activitytracker.feed.defs#officialPhotoView`: a land manager's photo of a trail (segments/path-media), linked through the AppView.
 */
@Immutable @Serializable data class OfficialPhotoView(val image: ActivityMediaView.Image, val attribution: String, val license: String)

/**
 * `app.activitytracker.feed.defs#officialStatus`: whether a trail's land manager says it is open or closed right now
 * (segments/official-trail-status), read live from their published layer. The same for every viewer.
 */
@Immutable
@Serializable
data class OfficialStatus(
    /** An [OfficialTrailState] value. */
    val state: String,
    /** When a poll first saw this state; null when it was so before the first poll. */
    val since: Instant? = null,
    /** When the land manager's layer was last read successfully. */
    val checkedAt: Instant,
    /** Who sets it, such as "Draper City": at most 100 graphemes. */
    val source: String,
) {
    val closed: Boolean
        get() = state == OfficialTrailState.CLOSED
}

/** Known values of [OfficialStatus.state]; an open string. */
object OfficialTrailState {
    const val OPEN = "open"
    const val CLOSED = "closed"
}

/**
 * `app.activitytracker.feed.defs#pathOneWay`: a [sport] group that goes a path one way only, in [direction], a segment direction's word
 * (`uphill`, `downhill`, a compass word or a turn; segments/segment-direction).
 */
@Immutable @Serializable data class PathOneWay(val sport: String, val direction: String)

/** `app.activitytracker.feed.defs#segmentNameAdoption`: a community name the segment adopted. */
@Immutable
@Serializable
data class SegmentNameAdoption(
    val name: String,
    val adoptedAt: Instant,
    /** Votes counted when it was adopted. */
    val up: Int,
    val down: Int,
    /** Null when the viewer and the proposer block each other, or the proposal record was deleted. */
    val proposer: ProfileViewBasic? = null,
)

/** `app.activitytracker.feed.defs#segmentNameProposalView`: an open name proposal with its totals. */
@Immutable
@Serializable
data class SegmentNameProposalView(
    val uri: AtUri,
    /** The version votes count for. */
    val cid: Cid,
    val name: String,
    val proposer: ProfileViewBasic,
    /** When it was accepted, or last edited. */
    val openedAt: Instant,
    val up: Int,
    val down: Int,
    val viewerVote: SegmentNameViewerVote? = null,
)

/** `app.activitytracker.feed.defs#segmentNameViewerVote`: the viewer's own counted vote. */
@Immutable
@Serializable
data class SegmentNameViewerVote(
    /** The vote record, in the viewer's `interactions` space. */
    val uri: AtUri,
    /** A [SegmentNameVoteDirection] value. */
    val direction: String,
)

/** `app.activitytracker.feed.defs#segmentViewerState` */
@Immutable
@Serializable
data class SegmentViewerState(
    /** The viewer's own fastest effort on the segment; null when they have none. */
    val best: EffortView? = null,
    /** The viewer may propose a name now; only from `getSegment`. */
    val canProposeName: Boolean = false,
    /** The viewer has an effort on the segment, so may vote on its name proposals; only from `getSegment`. */
    val canVoteOnNames: Boolean = false,
    /** The viewer may suggest trail detail values (segments/trail-detail-suggestions); only from `getSegment`. */
    val canSuggestTrailDetails: Boolean = false,
    /** [TrailDetail] names the viewer may not suggest now: in a cooldown, or holding their own open suggestion; only from `getSegment`. */
    val closedTrailDetails: List<String> = emptyList(),
    /** The viewer has an effort on the segment, so may confirm its trail details and vote on suggestions; only from `getSegment`. */
    val canVoteOnTrailDetails: Boolean = false,
    /** The viewer has an effort on the segment dated in the last 14 days; only from `getSegment`. */
    val recentEffort: Boolean = false,
    /** The viewer may post a trail report on the segment now (segments/trail-reports); only from `getSegment`. */
    val canReportConditions: Boolean = false,
    /** When the viewer's newest effort on the segment began, only when in the last 30 days; only from `getSegment`. */
    val lastEffortAt: Instant? = null,
)

/**
 * `app.activitytracker.feed.defs#trailDetailInfo`: where one served trail [detail] came from and how riders see it
 * (segments/trail-detail-suggestions). Never says who confirmed it.
 */
@Immutable
@Serializable
data class TrailDetailInfo(
    /** A [TrailDetail] name. */
    val detail: String,
    /** A [TrailSource] value. */
    val source: String,
    /** For a [TrailSource.COMMUNITY] value: the distinct riders whose up votes adopted it. */
    val riders: Int? = null,
    /** Distinct riders who said it's still right in the last 365 days; only from `getSegment`. */
    val confirmations: Int? = null,
    /** The month of the latest confirmation, `YYYY-MM`, once at least 2 riders confirmed; only from `getSegment`. */
    val confirmedMonth: String? = null,
    /** Riders recently say it changed; only from `getSegment`. */
    val mayHaveChanged: Boolean = false,
    /** The viewer's own counted confirmation; only from `getSegment`. */
    val viewerConfirmation: TrailDetailViewerVote? = null,
)

/** `app.activitytracker.feed.defs#trailDetailSuggestionView`: an open trail detail suggestion with its totals. */
@Immutable
@Serializable
data class TrailDetailSuggestionView(
    val uri: AtUri,
    /** The version votes count for. */
    val cid: Cid,
    /** A [TrailDetail] name. */
    val detail: String,
    /** Only [detail]'s fields. */
    val value: TrailAttributes,
    val author: ProfileViewBasic,
    /** When it was accepted, or last edited. */
    val openedAt: Instant,
    val up: Int,
    val down: Int,
    val viewerVote: TrailDetailViewerVote? = null,
)

/** `app.activitytracker.feed.defs#trailDetailViewerVote`: the viewer's own counted vote or confirmation. */
@Immutable
@Serializable
data class TrailDetailViewerVote(
    /** The vote record, in the viewer's `interactions` space. */
    val uri: AtUri,
    /** A [TrailDetailVoteDirection] value. */
    val direction: String,
)

/** `app.activitytracker.feed.defs#segmentViewBasic` */
@Immutable
@Serializable
data class SegmentViewBasic(
    val uri: AtUri,
    /** The segment's current name, as [SegmentView.name]. */
    val name: String,
    /** A [SegmentSportGroup] value. */
    val sport: String,
    /** The line's length in meters, computed by the AppView. */
    val distanceMeters: Long,
    /** A [SegmentStatus] value; null or unknown means [SegmentStatus.ACTIVE]. */
    val status: String? = null,
    /** A [SegmentKind] value; null means [SegmentKind.RUN]. */
    val kind: String? = null,
)

/**
 * `app.activitytracker.feed.defs#effortView`: one pass of an activity over a segment from start to end. Served only to viewers admitted to
 * the narrowest of the activity's visibility and its Map and Pace/Speed categories.
 */
@Immutable
@Serializable
data class EffortView(
    val segment: SegmentViewBasic,
    val activity: AtUri,
    /** Seconds from the activity's start to the effort's. */
    val startOffset: Long,
    /** Seconds from the segment's start to its end. */
    val elapsed: Long,
    /** The activity's local date, as `YYYY-MM-DD`. */
    val startedOn: String,
    /** The activity is an e-bike ride; null means false. */
    val eBike: Boolean? = null,
    /** The athlete's fastest effort on the segment among those the viewer may see; null means false. */
    val best: Boolean? = null,
    /** 1–10: this best effort's rank on the segment's all-time, everyone board as the viewer sees it; null when not in the top 10. */
    val rank: Int? = null,
    /** A [NotRanked] value saying why leaderboards don't rank this effort; served only to its own athlete, on an active segment. */
    val notRanked: String? = null,
)

/** Known values of [EffortView.notRanked], in order of precedence; an open string. */
object NotRanked {
    /** The athlete hides from leaderboards. */
    const val HIDDEN = "hidden"
    /** The activity is excluded from leaderboards. */
    const val EXCLUDED = "excluded"
    /** Faster than its sport group's cap ([SegmentSportGroup.maxSpeedMmPerS]). */
    const val IMPLAUSIBLE = "implausible"
}

/** `app.activitytracker.feed.defs#leaderboardEntry`: one athlete's place on a segment leaderboard, with their fastest ranked effort. */
@Immutable
@Serializable
data class LeaderboardEntry(
    /** 1 for the fastest; equal times share a rank, and the next rank skips. */
    val rank: Int,
    val athlete: ProfileViewBasic,
    val effort: EffortView,
)

/** `app.activitytracker.feed.defs#mayorEntry`: one athlete's place on a segment's Mayors board, by how many efforts it counts. */
@Immutable
@Serializable
data class MayorEntry(
    /** 1 for the most efforts, the segment's Mayor; equal counts reached on the same date share a rank, and the next rank skips. */
    val rank: Int,
    val athlete: ProfileViewBasic,
    /** How many of the athlete's efforts the board counts. */
    val efforts: Int,
    /** The local date of their latest counted effort, which reached the count, `YYYY-MM-DD`. */
    val reachedOn: String,
)

/** `app.activitytracker.feed.defs#diveSiteView` */
@Immutable
@Serializable
data class DiveSiteView(
    val uri: AtUri,
    val cid: Cid,
    val creator: ProfileViewBasic,
    val record: DiveSiteRecord,
    /** A [SegmentStatus] value, derived by the AppView; null or unknown means [SegmentStatus.ACTIVE]. */
    val status: String? = null,
    /** The earlier site this one duplicates, when [status] is [SegmentStatus.DUPLICATE]. */
    val duplicateOf: AtUri? = null,
    /** The current name: the latest adopted community name in effect, or [record]'s name (the original); use [currentName]. */
    val name: String? = null,
    /** Adopted names still in effect, newest first; only from `getDiveSite`. */
    val nameHistory: List<SegmentNameAdoption> = emptyList(),
    /** Open name proposals the viewer may see; only from `getDiveSite`. */
    val nameProposals: List<SegmentNameProposalView> = emptyList(),
    val viewer: DiveSiteViewerState? = null,
) {
    /** [name], or the original name when the AppView didn't send one. */
    val currentName: String
        get() = name ?: record.name
}

/** `app.activitytracker.feed.defs#diveSiteViewerState` */
@Immutable
@Serializable
data class DiveSiteViewerState(
    /** The viewer may propose a name now; only from `getDiveSite`. */
    val canProposeName: Boolean = false,
    /** The viewer has a visit to the site, so may vote on its name proposals; only from `getDiveSite`. */
    val canVoteOnNames: Boolean = false,
)

/** `app.activitytracker.feed.defs#diveSiteViewBasic` */
@Immutable
@Serializable
data class DiveSiteViewBasic(
    val uri: AtUri,
    /** The site's current name, as [DiveSiteView.name]. */
    val name: String,
    /** A [SegmentStatus] value; null or unknown means [SegmentStatus.ACTIVE]. */
    val status: String? = null,
)

/**
 * `app.activitytracker.feed.defs#diveSiteConditions`: a site's conditions over the [dives] used. Each value comes only from the dives that
 * record it, and is null when none does.
 */
@Immutable
@Serializable
data class DiveSiteConditions(
    val dives: Int,
    /** Tenths of a degree Celsius: the lowest, median and highest of the dives' coldest water temperatures. */
    val minTemperature: Long? = null,
    val medianTemperature: Long? = null,
    val maxTemperature: Long? = null,
    /** Centimeters. */
    val medianVisibility: Long? = null,
    /** Centimeters: the median and greatest of the dives' maximum depths. */
    val medianMaxDepth: Long? = null,
    val maxDepth: Long? = null,
    /** One per calendar month with dives, January first. */
    val months: List<DiveSiteMonth> = emptyList(),
)

/** `app.activitytracker.feed.defs#diveSiteMonth`: one calendar month's dives at a site. */
@Immutable
@Serializable
data class DiveSiteMonth(
    /** 1 to 12. */
    val month: Int,
    val dives: Int,
    /** Tenths of a degree Celsius. */
    val medianTemperature: Long? = null,
    /** Centimeters. */
    val medianVisibility: Long? = null,
)

/** `app.activitytracker.feed.defs#diveSiteRegularEntry`: one athlete's place on a site's Regulars board. */
@Immutable
@Serializable
data class DiveSiteRegularEntry(
    /** 1 for the most visits; equal counts reached on the same date share a rank, and the next rank skips. */
    val rank: Int,
    val athlete: ProfileViewBasic,
    /** How many of the athlete's visits the board counts. */
    val visits: Int,
    /** The local date of their latest counted visit, which reached the count, `YYYY-MM-DD`. */
    val reachedOn: String,
)
