package io.github.solcott.activitytracker.app.ui

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.size.Dimension
import coil3.size.Size
import io.github.solcott.activitytracker.app.media.PhotoSizes

/**
 * Asks the AppView for photos and avatars at the size they're drawn (feed/photo-thumbnails): a request Coil has sized gets its AppView
 * image URL's `size` from the longer drawn edge, in pixels. A request at the original size, or one whose size isn't known, keeps the full
 * image, and other data (held photos, other hosts) passes through untouched.
 */
class ThumbnailInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String
        val pixels = drawnPixels(chain.size)
        val sized = if (url != null && pixels != null) PhotoSizes.sized(url, pixels) else url
        return if (sized == url) chain.proceed() else chain.withRequest(chain.request.newBuilder().data(sized).build()).proceed()
    }

    internal companion object {
        /** The longer of [size]'s edges in pixels, or null when either isn't a pixel count. */
        fun drawnPixels(size: Size): Int? {
            val width = (size.width as? Dimension.Pixels)?.px
            val height = (size.height as? Dimension.Pixels)?.px
            return if (width != null && height != null) maxOf(width, height).takeIf { it > 0 } else null
        }
    }
}
