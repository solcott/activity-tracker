package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosUi
import io.github.solcott.activitytracker.app.segment.SiteReportsUi
import io.github.solcott.activitytracker.app.segment.TrailReportSamples

/** A water spot's reports (sites/water-spots): its own tags with the water's temperature, and a place mentioned. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun SiteReportsLoaded() {
    ScreenPreview { SiteReportsUi(TrailReportSamples.reportsSpot) }
}

/** The viewer's own photo on a crag's report (sites/crags): no menu and no See segment. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun SiteReportPhotos() {
    ScreenPreview { SiteReportPhotosUi(TrailReportSamples.photosSite) }
}
