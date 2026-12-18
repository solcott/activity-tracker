package io.github.solcott.activitytracker.lexicon

/**
 * The `size` an image route of the AppView takes (`/img/media`, `/img/avatar`; feed/photo-thumbnails): the shorter edge, in pixels, a
 * client needs. The AppView snaps it up to one of [BUCKETS], so each image has a few variants at most, and clients ask with the same
 * buckets so their caches match.
 */
object ImageSizes {
    /** The query parameter. */
    const val PARAM = "size"

    /** The shorter edges the AppView resizes to, smallest first. */
    val BUCKETS: List<Int> = listOf(160, 320, 480, 720, 1080)

    /** The bucket for [pixels]: the smallest that is at least it, the largest above them all, null for no positive size. */
    fun bucket(pixels: Int): Int? = if (pixels <= 0) null else BUCKETS.firstOrNull { it >= pixels } ?: BUCKETS.last()

    /** The bucket a request's `size` names, null when absent or not a positive integer. */
    fun parse(param: String?): Int? = param?.trim()?.toIntOrNull()?.let(::bucket)
}
