package io.github.solcott.activitytracker.app.ui

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.size.Size
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class ThumbnailInterceptorTest {
    private val photo = "https://appview.test/img/media/did:plc:alice/bafyphoto"

    private fun requested(data: String, size: Size): Any? = runBlocking {
        val context = PlatformContext.INSTANCE
        var seen: Any? = null
        val loader =
            ImageLoader.Builder(context)
                .components {
                    add(ThumbnailInterceptor())
                    add(
                        Interceptor { chain ->
                            seen = chain.request.data
                            ErrorResult(null, chain.request, IllegalStateException("not loaded in tests"))
                        },
                    )
                }
                .build()
        loader.execute(ImageRequest.Builder(context).data(data).size(size).build())
        seen
    }

    @Test
    fun aCardPhotoAsksForTheSizeItsDrawn() {
        assertEquals("$photo?size=480", requested(photo, Size(400, 300)))
    }

    @Test
    fun theOriginalSizeKeepsTheFullPhoto() {
        assertEquals(photo, requested(photo, Size.ORIGINAL))
    }

    @Test
    fun heldPhotosAreLeftAlone() {
        assertEquals("heldphoto:bafyphoto", requested("heldphoto:bafyphoto", Size(400, 300)))
    }
}
