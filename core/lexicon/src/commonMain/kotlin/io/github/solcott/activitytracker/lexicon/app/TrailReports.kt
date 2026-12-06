package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import kotlin.time.Instant
import kotlinx.serialization.Serializable

/** `app.activitytracker.feed.defs#trailConditions`: a segment's conditions from trail reports, as the viewer may see them. */
@Immutable
@Serializable
data class TrailConditions(
    /** The [TrailCondition] the summary leads with; null when no current report names a lead. */
    val lead: String? = null,
    /** How many riders' counted reports name [lead]. */
    val leadRiders: Int? = null,
    /** How many riders' reports count now. */
    val riders: Int,
    /** When the newest counted report was indexed. */
    val latestAt: Instant? = null,
    /** Every current tag but [lead], most riders first. */
    val tags: List<TrailConditionTag>,
    /** The newest current report with a note. */
    val latestNote: TrailReportView? = null,
    /** With no current conditions: when the newest older report with tags was indexed. */
    val lastReportAt: Instant? = null,
    /** The tags of the report [lastReportAt] dates. */
    val lastReportTags: List<String> = emptyList(),
    val photoCount: Int,
    /** The 4 newest photos; only from `getSegment`. */
    val photos: List<TrailPhotoView> = emptyList(),
)

/** `app.activitytracker.feed.defs#trailConditionTag` */
@Immutable @Serializable data class TrailConditionTag(val value: String, val riders: Int)

/** `app.activitytracker.feed.defs#trailReportView` */
@Immutable
@Serializable
data class TrailReportView(
    val uri: AtUri,
    val cid: Cid,
    val segment: AtUri,
    val author: ProfileViewBasic,
    /** Its known [TrailCondition] tags, in order. */
    val conditions: List<String>,
    val note: String? = null,
    val images: List<ActivityMediaView.Image>,
    /** When the AppView first indexed it, which dates it. */
    val indexedAt: Instant,
    /** Indexed in the last 14 days. */
    val current: Boolean,
    /** Labels on the report, which apply to its photos; its author's are on [author]. Null when there are none. */
    val labels: List<LabelView>? = null,
)

/** `app.activitytracker.feed.defs#trailPhotoView`: one photo of a trail report. */
@Immutable
@Serializable
data class TrailPhotoView(
    val image: ActivityMediaView.Image,
    /** The report holding it. */
    val report: AtUri,
    /** The report's CID, for a report on the photo. */
    val cid: Cid,
    /** Its place among the report's photos, from 1. */
    val position: Int,
    val segment: AtUri,
    val author: ProfileViewBasic,
    val conditions: List<String> = emptyList(),
    val indexedAt: Instant,
    val labels: List<LabelView>? = null,
)

object GetTrailReports {
    @Serializable data class Params(val segment: AtUri, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val reports: List<TrailReportView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.FEED_GET_TRAIL_REPORTS, Params.serializer(), Output.serializer())
}

object GetTrailPhotos {
    /** Exactly one of [segment] and [path]: one segment's photos, or those on every segment of a trail or road. */
    @Serializable data class Params(val segment: AtUri? = null, val path: AtUri? = null, val limit: Int? = null, val cursor: String? = null)

    /** [official]: a path's land manager's photo (segments/path-media), on the first page only; listed before [photos]. */
    @Serializable data class Output(val photos: List<TrailPhotoView>, val cursor: String? = null, val official: OfficialPhotoView? = null)

    val method = XrpcQuery(Nsid.FEED_GET_TRAIL_PHOTOS, Params.serializer(), Output.serializer())
}

object GetPathConditions {
    @Serializable data class Params(val path: AtUri)

    /**
     * Each listed segment with current conditions or an official closure, officially closed ones first, then those riders say are closed,
     * then newest; [segmentCount] the segments the path lists for the viewer; and the path's [photoCount] and 5 newest [photos].
     */
    @Serializable
    data class Output(
        val segments: List<SegmentConditions>,
        val segmentCount: Int,
        val photoCount: Int,
        val photos: List<TrailPhotoView> = emptyList(),
    )

    /** `app.activitytracker.feed.getPathConditions#segmentConditions` */
    @Immutable
    @Serializable
    data class SegmentConditions(
        val segment: AtUri,
        val name: String,
        /** Empty (no riders) for a segment listed only because it's officially closed. */
        val conditions: TrailConditions,
        /** What its land manager says right now (segments/official-trail-status). */
        val officialStatus: OfficialStatus? = null,
    )

    val method = XrpcQuery(Nsid.FEED_GET_PATH_CONDITIONS, Params.serializer(), Output.serializer())
}

/** Tags describing the trail's surface, which may lead a summary by riders. */
val TrailCondition.surface: List<String>
    get() = SURFACE

/** Tags for what is on the trail. */
val TrailCondition.onTrail: List<String>
    get() = ON_TRAIL

/** [tags]' known values, each once, in [TrailCondition.all]'s order. */
fun TrailCondition.known(tags: Collection<String>): List<String> = all.filter { it in tags }

private val SURFACE = with(TrailCondition) { listOf(DRY, TACKY, WET, MUDDY, SNOW, ICE) }
private val ON_TRAIL = with(TrailCondition) { listOf(DOWNED_TREE, OVERGROWN, WASHED_OUT, CLOSED) }
