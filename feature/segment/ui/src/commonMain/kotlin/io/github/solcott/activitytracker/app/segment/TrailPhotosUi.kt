package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.report.BlockConfirmDialog
import io.github.solcott.activitytracker.app.report.ReportTexts
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.BlurCover
import io.github.solcott.activitytracker.app.ui.BlurredMedia
import io.github.solcott.activitytracker.app.ui.PhotoViewer
import io.github.solcott.activitytracker.app.ui.ZoomablePhoto
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.trail_photo_remove
import io.github.solcott.activitytracker.composeApp.resources.trail_photo_see_report
import io.github.solcott.activitytracker.composeApp.resources.trail_photo_see_segment
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Trail photos full screen (segments/trail-reports) in a [PhotoViewer], swiped through one at a time on black: "1 of 16" over each, who
 * took it, when and with which report, its alt text, and links to its report and segment; a photo behind a label is blurred until tapped,
 * and tapping a shown photo zooms it. The menu offers Report and Block on someone else's photo and Remove from trail on the viewer's own.
 */
@CircuitInject(TrailPhotosScreen::class, SessionScope::class)
@Composable
fun TrailPhotosUi(state: TrailPhotosState, modifier: Modifier = Modifier) {
    val pages = state.pages
    val shown = pages.getOrNull(state.index)
    // Zoom is the UI's alone: it holds the pager still, so the photo it's on stays the one shown.
    var zoomed by remember(shown?.url) { mutableStateOf(false) }
    var confirmingBlock by remember { mutableStateOf(false) }
    PhotoViewer(
        state.content,
        UiError.Kind.LoadTrailReports,
        onRetry = { state.eventSink(TrailPhotosEvent.Retry) },
        onClose = { state.eventSink(TrailPhotosEvent.Back) },
        pageCount = pages.size,
        page = state.index,
        onPageChange = { state.eventSink(TrailPhotosEvent.Show(it)) },
        modifier = modifier,
        zoomed = zoomed,
        counter = state.position?.string(),
        error = state.error,
        menuItems =
            shown?.takeIf { it.offersMenu }?.let { photoMenu(it, state, onBlock = { confirmingBlock = true }) } ?: persistentListOf(),
        pageKey = { "${pages[it].report} ${pages[it].position}" },
        caption = { shown?.let { Caption(it, state) } },
    ) { index ->
        Photo(pages[index], zoomed = zoomed && index == state.index, onTap = { zoomed = !zoomed })
    }
    if (confirmingBlock && shown != null) {
        BlockConfirmDialog(
            shown.blockTitle,
            onBlock = {
                confirmingBlock = false
                state.eventSink(TrailPhotosEvent.Block)
            },
            onDismiss = { confirmingBlock = false },
        )
    }
    ReportingHost(state.reporting)
}

/** One photo, fitted, zoomed while [zoomed]; behind its label's reason, blurred, until tapped. */
@Composable
private fun Photo(page: TrailPhotoPage, zoomed: Boolean, onTap: () -> Unit) {
    var revealed by remember(page.url) { mutableStateOf(false) }
    BlurredMedia(page.blur, revealed, onReveal = { revealed = true }, Modifier.fillMaxSize(), cover = BlurCover.OnBlack) {
        ZoomablePhoto(page.url, PhotoLabels.of(page.alt).string(), zoomed, onTap)
    }
}

/**
 * The shown photo's caption on a dark scrim at the bottom, as the media gallery's: the person row (avatar, name, age), the report's tags,
 * the alt text, and See report and See segment as text buttons, wrapping when they don't fit. The land manager's photo shows its alt text
 * and credit instead.
 */
@Composable
private fun Caption(page: TrailPhotoPage, state: TrailPhotosState) {
    val muted = Color.White.copy(alpha = MUTED_ALPHA)
    Column(
        // The viewer pads its caption 16dp in; the scrim reaches past that to the screen's sides, its text kept where it was.
        Modifier.outdent(CAPTION_INSET)
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = SCRIM_ALPHA))))
            .padding(start = CAPTION_INSET, end = CAPTION_INSET, top = 32.dp, bottom = 4.dp)
            .testTag(TRAIL_PHOTO_CAPTION_TAG),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val credit = page.credit
        if (page.official && credit != null) {
            // The land manager's photo (segments/path-media): its credit where a rider's names its author, and no report or segment.
            page.alt?.let { Text(it, color = Color.White, style = MaterialTheme.typography.titleSmall) }
            CreditLineText(credit, color = muted, link = Color.White)
            return@Column
        }
        val author = LabelText.name(page.author).string()
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(page.avatar, author, AVATAR_SIZE, blur = page.avatarBlur)
            Column {
                Text(author, color = Color.White, style = MaterialTheme.typography.titleSmall)
                Text(page.age.string(), color = muted, style = MaterialTheme.typography.bodySmall)
            }
        }
        page.tags?.let { Text(it.string(), color = Color.White, style = MaterialTheme.typography.bodyMedium) }
        page.alt?.let { Text(it, color = muted, style = MaterialTheme.typography.bodyMedium) }
        FlexBox(
            config = { wrap(FlexWrap.Wrap) },
        ) {
            AppTextButton(onClick = { state.eventSink(TrailPhotosEvent.OpenReport) }) {
                Text(stringResource(Res.string.trail_photo_see_report), color = Color.White)
            }
            if (page.offersSegment) {
                AppTextButton(onClick = { state.eventSink(TrailPhotosEvent.OpenSegment) }) {
                    Text(stringResource(Res.string.trail_photo_see_segment), color = Color.White)
                }
            }
        }
    }
}

/**
 * The "…" menu: Remove from trail on the viewer's own photo, Report (when a labeler is set up) and Block, asked first ([onBlock]), on
 * anyone else's.
 */
@Composable
private fun photoMenu(page: TrailPhotoPage, state: TrailPhotosState, onBlock: () -> Unit): ImmutableList<AppMenuItem> {
    val send = state.eventSink
    val remove = stringResource(Res.string.trail_photo_remove)
    val report = ReportTexts.menuEntry.string()
    val block = ReportTexts.block.string()
    return remember(page.own, state.reporting.available, remove, report, block, send) {
        buildList {
            if (page.own) {
                add(AppMenuItem(remove, AppIcon.Delete, destructive = true) { send(TrailPhotosEvent.Remove) })
            } else {
                if (state.reporting.available) add(AppMenuItem(report) { send(TrailPhotosEvent.Report) })
                add(AppMenuItem(block, destructive = true, onClick = onBlock))
            }
        }
            .toImmutableList()
    }
}

/** Where a test finds the caption. */
internal const val TRAIL_PHOTO_CAPTION_TAG = "trail-photo-caption"

private const val SCRIM_ALPHA = 0.7f
private val CAPTION_INSET = 16.dp
private val AVATAR_SIZE = 32.dp
private const val MUTED_ALPHA = 0.8f
