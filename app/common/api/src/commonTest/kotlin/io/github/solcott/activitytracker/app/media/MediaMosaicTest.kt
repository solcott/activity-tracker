package io.github.solcott.activitytracker.app.media

import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which tiles an activity page's mosaic shows (feed/activity-page-layout), the rule both UIs lay out. */
class MediaMosaicTest {
    @Test
    fun aRideWithFourPhotosShowsTheMapAndTwoPhotosTheLastSayingPlusTwo() {
        val mosaic = MediaMosaic.of(hasRoute = true, photoCount = 4)
        assertEquals(MediaMosaic(map = true, photos = 2, more = 2), mosaic)
        assertEquals(2, mosaic?.beside)
        assertEquals(AppText.count("media_more", 2), mosaic?.moreText)
    }

    @Test
    fun aRouteAloneFillsTheMosaicWithItsMap() {
        val mosaic = MediaMosaic.of(hasRoute = true, photoCount = 0)
        assertEquals(MediaMosaic(map = true, photos = 0, more = 0), mosaic)
        assertNull(mosaic?.moreText)
    }

    @Test
    fun aRouteWithTwoPhotosShowsThemAllWithNoCount() {
        assertEquals(MediaMosaic(map = true, photos = 2, more = 0), MediaMosaic.of(hasRoute = true, photoCount = 2))
    }

    @Test
    fun onePhotoWithoutARouteFillsTheMosaicAlone() {
        val mosaic = MediaMosaic.of(hasRoute = false, photoCount = 1)
        assertEquals(MediaMosaic(map = false, photos = 1, more = 0), mosaic)
        assertEquals(0, mosaic?.beside)
    }

    @Test
    fun photosWithoutARouteFillTheMosaicTheFirstLarge() {
        val mosaic = MediaMosaic.of(hasRoute = false, photoCount = 5)
        assertEquals(MediaMosaic(map = false, photos = 3, more = 2), mosaic)
        assertEquals(2, mosaic?.beside)
        assertEquals(AppText.count("media_more", 2), mosaic?.moreText)
    }

    @Test
    fun neitherARouteNorPhotosShowsNoMosaic() {
        assertNull(MediaMosaic.of(hasRoute = false, photoCount = 0))
    }

    @Test
    fun onePhotoStandsBesideTheEffortPicture() {
        val mosaic = MediaMosaic.of(hasRoute = false, photoCount = 1, hasEffort = true)
        assertEquals(MediaMosaic(map = false, photos = 1, more = 0, effort = true), mosaic)
        assertEquals(1, mosaic?.beside)
    }

    @Test
    fun withMorePhotosTheSecondStacksAboveTheEffortPicture() {
        assertEquals(MediaMosaic(map = false, photos = 2, more = 0, effort = true), MediaMosaic.of(false, 2, hasEffort = true))
        val four = MediaMosaic.of(hasRoute = false, photoCount = 4, hasEffort = true)
        assertEquals(MediaMosaic(map = false, photos = 2, more = 2, effort = true), four)
        assertEquals(2, four?.beside)
    }

    @Test
    fun aRouteLeavesTheEffortPictureOut() {
        assertEquals(MediaMosaic.of(hasRoute = true, photoCount = 2), MediaMosaic.of(hasRoute = true, photoCount = 2, hasEffort = true))
        assertNull(MediaMosaic.of(hasRoute = false, photoCount = 0, hasEffort = true), "it stands alone")
    }
}
