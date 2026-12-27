package io.github.solcott.activitytracker.app.media

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText

/**
 * Which tiles an activity's media mosaic shows (feed/activity-page-layout): the route's map as the large tile with up to [MAX_BESIDE_MAP]
 * photos stacked beside it, or without a route the first photo as the large tile and up to [MAX_BESIDE_MAP] more beside it, the last of
 * them the effort picture when there is one (feed/feed-cards). The last photo names how many it leaves out ([more]). Both UIs lay the tiles
 * out; this decides what they hold.
 *
 * @property map the large tile is the route's map; otherwise it's the first photo.
 * @property photos how many photos show, counting the large one when it's a photo.
 * @property effort the last tile beside the large photo is the activity's effort picture.
 * @property more how many photos don't fit, said on the last tile; 0 when they all show.
 */
@Immutable
data class MediaMosaic(val map: Boolean, val photos: Int, val more: Int, val effort: Boolean = false) {
    /** How many tiles stack beside the large one: photos, then the effort picture. */
    val beside: Int
        get() = (if (map) photos else photos - 1) + (if (effort) 1 else 0)

    /** What the last tile says over its photo, "+2"; null when every photo shows. */
    val moreText: AppText?
        get() = AppText.countOrNull("media_more", more)

    companion object {
        const val MAX_BESIDE_MAP = 2

        /**
         * The mosaic of a route ([hasRoute]) and [photoCount] photos, with a tile for the effort picture beside photos that have no route
         * ([hasEffort]); null with neither a route nor photos, when an effort picture stands alone.
         */
        fun of(hasRoute: Boolean, photoCount: Int, hasEffort: Boolean = false): MediaMosaic? {
            if (!hasRoute && photoCount == 0) return null
            val effort = hasEffort && !hasRoute
            val shown = photoCount.coerceAtMost(if (hasRoute || effort) MAX_BESIDE_MAP else MAX_BESIDE_MAP + 1)
            return MediaMosaic(map = hasRoute, photos = shown, more = photoCount - shown, effort = effort)
        }
    }
}
