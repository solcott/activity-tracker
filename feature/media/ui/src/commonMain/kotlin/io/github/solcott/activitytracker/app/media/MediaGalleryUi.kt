package io.github.solcott.activitytracker.app.media

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.BlurredMedia
import io.github.solcott.activitytracker.app.ui.PhotoViewer
import io.github.solcott.activitytracker.app.ui.ZoomablePhoto
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf

/**
 * The activity's photos full screen in a [PhotoViewer], swiped through one at a time. Tapping a photo zooms it (pinch, double tap, drag,
 * and the mouse wheel on desktop and web); tapping again lets the pager swipe once more. The "…" menu offers Report on someone else's
 * photos.
 */
@CircuitInject(MediaGalleryScreen::class, SessionScope::class)
@Composable
fun MediaGalleryUi(state: MediaGalleryState, modifier: Modifier = Modifier) {
    val report = MediaGalleryTexts.reportPhoto.string()
    val offersReport = MediaGalleryTexts.offersReport(state)
    PhotoViewer(
        state.content,
        UiError.Kind.LoadActivity,
        onRetry = { state.eventSink(MediaGalleryEvent.Retry) },
        onClose = { state.eventSink(MediaGalleryEvent.Back) },
        pageCount = state.items.size,
        page = state.page,
        onPageChange = { state.eventSink(MediaGalleryEvent.PageChanged(it)) },
        modifier = modifier,
        zoomed = state.zoomed,
        counter = MediaGalleryTexts.counter(state)?.string(),
        error = state.error,
        menuItems =
            if (offersReport) persistentListOf(AppMenuItem(report) { state.eventSink(MediaGalleryEvent.ReportPhoto) })
            else persistentListOf(),
    ) { page ->
        when (val item = state.items[page]) {
            is MediaItem.Photo -> GalleryPhoto(state, item, zoomed = state.zoomed && page == state.page)
        }
    }
    ReportingHost(state.reporting)
}

/** One photo: its taken-down placeholder, or the photo behind its label's cover until revealed, zoomed while [zoomed]. */
@Composable
private fun GalleryPhoto(state: MediaGalleryState, photo: MediaItem.Photo, zoomed: Boolean) {
    if (state.takenDown) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(MediaGalleryTexts.takenDown.string(), color = Color.White) }
        return
    }
    BlurredMedia(
        state.blur,
        revealed = state.revealed.keys.isNotEmpty(),
        onReveal = { state.eventSink(MediaGalleryEvent.ToggleZoom) },
        Modifier.fillMaxSize(),
    ) {
        ZoomablePhoto(
            photo.url,
            MediaGalleryTexts.description(photo).string(),
            zoomed,
            onTap = { state.eventSink(MediaGalleryEvent.ToggleZoom) },
        )
    }
}
