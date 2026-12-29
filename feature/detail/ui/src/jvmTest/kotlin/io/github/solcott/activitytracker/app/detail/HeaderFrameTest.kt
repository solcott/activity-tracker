package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.media.MediaMosaic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The framed picture beside the header's words (feed/activity-page-layout). */
class HeaderFrameTest {
    private val room = 368.dp
    private val height = 270.dp

    private fun frame(route: Boolean, photos: Int, ratio: Float?, effort: Boolean = false) =
        HeaderFrame.of(checkNotNull(MediaMosaic.of(route, photos, effort)), ratio, room, height)

    @Test fun aRouteAloneFillsTheFrame() = assertEquals(HeaderFrame(room, null), frame(route = true, photos = 0, ratio = null))

    @Test
    fun anUprightPhotoBesideTheMapKeepsItsShape() {
        val frame = frame(route = true, photos = 1, ratio = 0.75f)
        assertEquals(room, frame.width)
        assertEquals(202.5f, checkNotNull(frame.photo).value, 0.01f)
    }

    @Test
    fun aTallFrameLeavesTheMapItsShare() {
        val frame = HeaderFrame.of(checkNotNull(MediaMosaic.of(true, 1)), 0.75f, room, 360.dp)
        assertEquals(room.value * 0.6f, checkNotNull(frame.photo).value, 0.01f)
    }

    @Test
    fun anUprightPhotoAloneIsAsWideAsItsShape() {
        val frame = frame(route = false, photos = 1, ratio = 0.75f)
        assertEquals(202.5f, frame.width.value, 0.01f)
        assertNull(frame.photo)
    }

    @Test fun aWidePhotoAloneFillsTheFrame() = assertEquals(HeaderFrame(room, null), frame(route = false, photos = 1, ratio = 1.5f))

    @Test
    fun aWidePhotoBesideTheMapTakesHalf() {
        assertEquals(room / 2, frame(route = true, photos = 1, ratio = 1.5f).photo)
    }

    @Test
    fun severalPhotosOrAnUnknownShapeLayOutAsUsual() {
        assertEquals(HeaderFrame(room, null), frame(route = true, photos = 2, ratio = 0.75f))
        assertEquals(HeaderFrame(room, null), frame(route = true, photos = 1, ratio = null))
    }
}
