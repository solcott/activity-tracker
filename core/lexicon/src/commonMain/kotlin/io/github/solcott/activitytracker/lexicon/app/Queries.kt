package io.github.solcott.activitytracker.lexicon.app

// The feed's queries and procedures, and their types, are generated from their lexicons (dev/lexicon-mirror). What their lexicons
// don't state, and helpers on what they generate, are here.

/** The optional feed filters shared by [GetTimeline] and [GetAuthorActivities]. */
object FeedFilterParams {
    /** Most `type` values one request may carry. */
    const val MAX_TYPES = 20

    /** Longest `type` value: a sport and a sub-sport (each up to 64 chars) joined by [TYPE_SEPARATOR]. */
    const val MAX_TYPE_LENGTH = 129

    const val TYPE_SEPARATOR = ':'
}

/** [GetTimeline.Output.feed]'s activities, without its import cards. */
val GetTimeline.Output.activities: List<ActivityView>
    get() = feed.filterIsInstance<ActivityView>()

/** [GetTimeline.Output.feed]'s import cards. */
val GetTimeline.Output.importCards: List<ImportCardView>
    get() = feed.filterIsInstance<ImportCardView>()

/** [GetTimeline.Output.feed]'s posts, without those it holds through a repost. */
val GetTimeline.Output.posts: List<PostView>
    get() = feed.filterIsInstance<PostView>()

/** [GetTimeline.Output.feed]'s posts held through a repost (feed/reposts), with why. */
val GetTimeline.Output.reposted: List<RepostedPostView>
    get() = feed.filterIsInstance<RepostedPostView>()

/** A timeline of [activities] alone. */
fun GetTimeline.Output.Companion.ofActivities(activities: List<ActivityView>, cursor: String? = null): GetTimeline.Output =
    GetTimeline.Output(feed = activities, cursor = cursor)

/** One degree, in 1e-7 degrees: the most a [SearchSegments] box may span on either side. */
val SearchSegments.MAX_SPAN_E7: Int
    get() = 10_000_000

/**
 * The windows a segment's leaderboard and Mayors board both offer (segments/segment-leaderboards, segments/segment-mayors), in the order
 * clients offer them, shortest first: by the effort's local date, against the AppView's UTC date. [LAST_90_DAYS] is today and the 89 days
 * before it, and weeks start on Monday. [LeaderboardPeriod] also lists two values only older clients send, which clients don't offer.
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

/** [period] as a [BoardPeriod], reading an older client's [LeaderboardPeriod.YEAR] or [LeaderboardPeriod.MONTH]; unchanged otherwise. */
fun LeaderboardPeriod.current(period: String): String =
    when (period) {
        LeaderboardPeriod.YEAR -> LeaderboardPeriod.THIS_YEAR
        LeaderboardPeriod.MONTH -> LeaderboardPeriod.THIS_MONTH
        else -> period
    }

/** The roles that may open subjects ([GetSubject]). */
val GetModerationRole.MODERATOR_ROLES: Set<String>
    get() = MODERATOR_ROLE_NAMES

private val MODERATOR_ROLE_NAMES = setOf("admin", "moderator")

/** Page size bounds shared by every paginated query. */
object Paging {
    const val DEFAULT_LIMIT = 30
    const val MAX_LIMIT = 100

    fun clamp(limit: Int?): Int = clamp(limit, max = MAX_LIMIT, default = DEFAULT_LIMIT)

    /** [limit] held between 1 and [max], or [default] when the caller gave none, for a query with limits of its own. */
    fun clamp(limit: Int?, max: Int, default: Int = max): Int = (limit ?: default).coerceIn(1, max)
}

// The segment importer's calls (`app.activitytracker.importer.*`), which only the AppView's configured importer account may make.
// They and their types are generated (dev/lexicon-mirror); the limits the lexicons don't state are here.

/** The largest report, encoded, the AppView stores. */
val SegmentQualityReport.Companion.MAX_BYTES: Int
    get() = 256 * 1024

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

/** A centre within this many meters of a live site's duplicates it. */
val CheckDiveSite.DUPLICATE_METERS: Int
    get() = 50

/** [limit] within 1 to [GetDiveSiteDives.MAX_LIMIT], [Paging.DEFAULT_LIMIT] when absent. */
fun GetDiveSiteDives.clamp(limit: Int?): Int = Paging.clamp(limit).coerceAtMost(GetDiveSiteDives.MAX_LIMIT)

/** At most this many of the newest visible visits are aggregated. */
val GetDiveSiteConditions.MAX_DIVES: Int
    get() = 2_000
