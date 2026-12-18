package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import com.github.panpf.zoomimage.CoilZoomAsyncImage
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_more
import io.github.solcott.activitytracker.composeApp.resources.media_close
import io.github.solcott.activitytracker.composeApp.resources.media_next
import io.github.solcott.activitytracker.composeApp.resources.media_previous
import io.github.solcott.activitytracker.composeApp.resources.media_zoom_hint
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Photos full screen on black, swiped through one at a time (the media gallery, trail photos): Close, [counter] and a "…" menu of
 * [menuItems] (none when empty) along the top; [content]'s refresh status, [error] and [caption] along the bottom; and between them a pager
 * of [pageCount] pages opening at [page], drawn by [pageContent] and reporting each settled page to [onPageChange].
 *
 * A mouse doesn't drag a pager, so desktop and web get previous and next buttons too, and every platform's arrow keys page while the viewer
 * has focus; Escape closes it. While [zoomed], the pager holds still for the zoomed photo's own gestures.
 */
@Composable
@Suppress("LongParameterList") // The viewer's chrome and its pager's parts.
fun <T> PhotoViewer(
    content: ContentState<T>,
    errorKind: UiError.Kind,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    pageCount: Int,
    page: Int,
    onPageChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    zoomed: Boolean = false,
    counter: String? = null,
    error: UiError? = null,
    menuItems: ImmutableList<AppMenuItem> = persistentListOf(),
    pageKey: ((Int) -> Any)? = null,
    caption: @Composable ColumnScope.() -> Unit = {},
    pageContent: @Composable (page: Int) -> Unit,
) {
    Box(modifier.fillMaxSize().background(Color.Black)) {
        ContentStateLayout(content, errorKind, onRetry, Modifier.safeDrawingPadding()) {
            Box(Modifier.fillMaxSize()) {
                if (pageCount > 0) PhotoPager(pageCount, page, onPageChange, zoomed, onClose, pageKey, pageContent)
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().safeDrawingPadding().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RefreshStatus(content, errorKind, onRetry)
                    error?.let { Text(errorText(it), color = Color.White) }
                    caption()
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().safeDrawingPadding().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconButton(AppIcon.Close, contentDescription = stringResource(Res.string.media_close), onClick = onClose, tint = Color.White)
            Row(verticalAlignment = Alignment.CenterVertically) {
                counter?.let { Text(it, color = Color.White) }
                if (menuItems.isNotEmpty()) PhotoMenu(menuItems)
            }
        }
    }
}

/** The "…" menu of what can be done with the photo showing. */
@Composable
private fun PhotoMenu(items: ImmutableList<AppMenuItem>) {
    AppMoreMenu(stringResource(Res.string.detail_more), items, tint = Color.White)
}

@Composable
@Suppress("LongParameterList") // PhotoViewer's pager parts.
private fun PhotoPager(
    pageCount: Int,
    page: Int,
    onPageChange: (Int) -> Unit,
    zoomed: Boolean,
    onClose: () -> Unit,
    pageKey: ((Int) -> Any)?,
    pageContent: @Composable (page: Int) -> Unit,
) {
    val pager = rememberPagerState(initialPage = page.coerceIn(0, pageCount - 1)) { pageCount }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val pageChanged by rememberUpdatedState(onPageChange)
    fun go(target: Int) {
        if (!zoomed && target in 0 until pageCount) scope.launch { pager.animateScrollToPage(target) }
    }
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { pageChanged(it) } }
    LaunchedEffect(Unit) {
        // Once laid out: a requester only takes focus for a node that's attached.
        withFrameNanos {}
        focus.requestFocus()
    }
    Box(
        Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent { event ->
            event.type == KeyEventType.KeyDown && handlePageKey(event.key, onPage = { go(pager.currentPage + it) }, onBack = onClose)
        },
    ) {
        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed, beyondViewportPageCount = 1, key = pageKey) {
            pageContent(it)
        }
        if (!LocalUiPlatform.current.isMobile && !zoomed) {
            if (pager.currentPage > 0) {
                PageButton(
                    AppIcon.ChevronBack,
                    Res.string.media_previous,
                    { go(pager.currentPage - 1) },
                    Modifier.align(Alignment.CenterStart),
                )
            }
            if (pager.currentPage < pageCount - 1) {
                PageButton(AppIcon.Chevron, Res.string.media_next, { go(pager.currentPage + 1) }, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

@Composable
private fun PageButton(icon: AppIcon, label: StringResource, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppIconButton(
        icon,
        contentDescription = stringResource(label),
        onClick = onClick,
        tint = Color.White,
        modifier = modifier.padding(12.dp).clip(CircleShape).background(Color.Black.copy(alpha = PAGE_BUTTON_SCRIM_ALPHA)),
    )
}

private const val PAGE_BUTTON_SCRIM_ALPHA = 0.5f

/**
 * A [PhotoViewer] page's photo at [url], fitted; tapping it ([onTap]) zooms it. While [zoomed] it pinches, double taps, drags, and zooms
 * with the mouse wheel on desktop and web (through ZoomImage), and a tap lets the pager swipe once more.
 */
@Composable
fun ZoomablePhoto(url: String, contentDescription: String, zoomed: Boolean, onTap: () -> Unit, modifier: Modifier = Modifier) {
    if (zoomed) {
        // A fresh zoom state each time, so leaving zoom mode resets the scale.
        CoilZoomAsyncImage(url, contentDescription = contentDescription, modifier = modifier.fillMaxSize(), onTap = { onTap() })
    } else {
        // The original, never a thumbnail (feed/photo-thumbnails): this is where the photo is looked at, and zooming reuses it.
        val context = LocalPlatformContext.current
        val original = remember(url, context) { ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).build() }
        AsyncImage(
            original,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier =
                modifier
                    .fillMaxSize()
                    .clickable(
                        remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(Res.string.media_zoom_hint),
                        onClick = onTap,
                    ),
        )
    }
}

/** The arrow keys page ([onPage] by -1 or 1) and Escape leaves; true when [key] was one of them. */
private fun handlePageKey(key: Key, onPage: (Int) -> Unit, onBack: () -> Unit): Boolean =
    when (key) {
        Key.DirectionLeft -> true.also { onPage(-1) }
        Key.DirectionRight -> true.also { onPage(1) }
        Key.Escape -> true.also { onBack() }
        else -> false
    }
