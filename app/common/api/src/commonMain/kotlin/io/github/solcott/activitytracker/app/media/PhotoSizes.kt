package io.github.solcott.activitytracker.app.media

import io.github.solcott.activitytracker.lexicon.ImageSizes

/**
 * Asks the AppView for a photo or avatar no larger than it's drawn (feed/photo-thumbnails): its image routes resize to the bucket a `size`
 * snaps to. Shared by the Compose image loader and the iOS app, so both ask the same way.
 */
object PhotoSizes {
    /** The AppView's image routes, the only URLs a size is added to. */
    private const val MEDIA_PATH = "/img/media/"
    private const val AVATAR_PATH = "/img/avatar/"

    /**
     * [url] asking for an image whose longer edge is drawn at [pixels] device pixels: with `size` set to its bucket when [url] is one of
     * the AppView's image routes and [pixels] is known, otherwise [url] unchanged (a held photo, a PDS link, a full-size view).
     */
    fun sized(url: String, pixels: Int): String {
        val bucket = ImageSizes.bucket(pixels)
        val path = url.substringBefore('?').substringBefore('#')
        val resized = MEDIA_PATH in path || AVATAR_PATH in path
        val asked = "${ImageSizes.PARAM}=" in url.substringAfter('?', "")
        return if (bucket == null || !resized || asked) {
            url
        } else {
            val fragment = url.substringAfter('#', "").takeIf { it.isNotEmpty() }?.let { "#$it" }.orEmpty()
            val base = url.substringBefore('#')
            val separator = if ('?' in base) "&" else "?"
            "$base$separator${ImageSizes.PARAM}=$bucket$fragment"
        }
    }
}
