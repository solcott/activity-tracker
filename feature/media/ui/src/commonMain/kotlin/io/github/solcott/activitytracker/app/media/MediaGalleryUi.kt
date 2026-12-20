package io.github.solcott.activitytracker.app.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.BlurredMedia
import io.github.solcott.activitytracker.app.ui.PhotoViewer
import io.github.solcott.activitytracker.app.ui.TestTags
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
        caption = { if (!state.zoomed && !state.takenDown) AltCaption(state, Modifier.align(Alignment.Start)) },
    ) { page ->
        when (val item = state.items[page]) {
            is MediaItem.Photo -> GalleryPhoto(state, page, item, zoomed = state.zoomed && page == state.page)
        }
    }
    ReportingHost(state.reporting)
}

/** One photo: its taken-down placeholder, or the photo behind its label's cover until revealed, zoomed while [zoomed]. */
@Composable
private fun GalleryPhoto(state: MediaGalleryState, page: Int, photo: MediaItem.Photo, zoomed: Boolean) {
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
            MediaGalleryTexts.photoLabel(state, page).string(),
            zoomed,
            onTap = { state.eventSink(MediaGalleryEvent.ToggleZoom) },
        )
    }
}

/**
 * The showing photo's ALT badge in its lower-leading corner, when it has a description (feed/photo-descriptions): tapping it opens the
 * description over the photo on a scrim, up to half the screen and scrolling past that, and tapping again closes it.
 */
@Composable
private fun AltCaption(state: MediaGalleryState, modifier: Modifier = Modifier) {
    if (state.shownAlt == null) return
    val toggle = MediaGalleryTexts.altToggle(state).string()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MediaGalleryTexts.alt(state)?.let { alt ->
            Text(
                alt.string(),
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium,
                modifier =
                    Modifier.fillMaxWidth()
                        .heightIn(max = ALT_PANEL_MAX)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ALT_SCRIM)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
            )
        }
        Text(
            MediaGalleryTexts.altBadge.string(),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier =
                Modifier.clip(RoundedCornerShape(6.dp))
                    .background(ALT_SCRIM)
                    .clickable(role = Role.Button, onClickLabel = toggle) { state.eventSink(MediaGalleryEvent.ToggleAlt) }
                    .semantics { contentDescription = toggle }
                    .testTag(TestTags.MEDIA_ALT_BADGE)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

private val ALT_SCRIM = Color.Black.copy(alpha = 0.7f)
private val ALT_PANEL_MAX = 280.dp
