package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import kotlinx.serialization.Serializable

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
