package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.EffortPicture
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.MediaMosaic
import io.github.solcott.activitytracker.app.media.mediaItems
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MediaMosaicUi
import io.github.solcott.activitytracker.app.ui.adaptive.PageColors
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureHead
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import kotlinx.collections.immutable.ImmutableList

/**
 * What the header pictures (feed/activity-page-layout): the [mosaic] of the route and photos, with the [effort] picture beside photos that
 * have no route, or with no mosaic the effort picture alone.
 */
@Immutable internal class HeaderPicture(val mosaic: MediaMosaic?, val media: ImmutableList<MediaItem>, val effort: EffortPicture?)

/** [state]'s picture, drawn before its charts load; null with nothing to picture. */
@Composable
internal fun rememberHeaderPicture(state: ActivityDetailPage): HeaderPicture? {
    val units = LocalUnitSystem.current
    return remember(state.activity, state.page.pictured, state.route, units) {
        val media = state.activity.mediaItems()
        val effort = state.picture(units)
        val mosaic = MediaMosaic.of(state.route != null, media.size, effort != null)
        if (mosaic == null && effort == null) null else HeaderPicture(mosaic, media, effort)
    }
}

/** The effort picture on the header itself; a tap runs [onPicture] once the page has the section it is drawn from. */
@Composable
internal fun HeaderEffort(state: ActivityDetailPage, picture: HeaderPicture, onPicture: (PageJump) -> Unit, modifier: Modifier = Modifier) {
    picture.effort?.let {
        EffortPictureHead(it, EFFORT_HEIGHT, modifier, state.pictureJump?.let { jump -> { onPicture(jump) } }, panel = false)
    }
}

/** The mosaic, [height] tall and square, its tiles split by the header showing between them. Its map is drawn in the [page]'s colours. */
@Composable
internal fun HeaderMosaic(
    state: ActivityDetailPage,
    picture: HeaderPicture,
    page: PageColors,
    height: Dp,
    onPicture: (PageJump) -> Unit,
    modifier: Modifier = Modifier,
    photoWidth: Dp? = null,
) {
    val activity = state.activity
    val decision = remember(activity, state.isOwn) { ModerationDecision.of(activity.labels, activity.author.labels, state.isOwn) }
    MediaMosaicUi(
        picture.mosaic,
        picture.media,
        onOpen = { state.eventSink(ActivityDetailEvent.OpenMedia(it)) },
        modifier,
        height = height,
        subject = activity.record.title,
        // The owner sees their whole route, marked where it starts and ends outside their privacy zones; everyone else the polyline
        // trimmed by them, marked at its own ends.
        map =
            state.route?.let { route ->
                { mapModifier, mapHeight ->
                    page.Provide {
                        ActivityMap(
                            route.polyline,
                            // Under the tiles until they load, the page's ground rather than the header's.
                            mapModifier.background(MaterialTheme.colorScheme.surfaceVariant),
                            mapHeight,
                            route.gaps,
                            route.ends,
                            onExpand = { state.eventSink(ActivityDetailEvent.OpenMap) },
                        )
                    }
                }
            },
        blur = remember(activity) { ModerationDecision.mediaOf(activity.labels, activity.author.labels) },
        revealed = activity.uri.value in state.revealed,
        onReveal = { state.revealed.eventSink(activity.uri.value) },
        takenDown = decision == ModerationDecision.Takedown,
        tileShape = RectangleShape,
        gap = TILE_GAP,
        effort = picture.effort,
        onEffort = state.pictureJump?.let { jump -> { onPicture(jump) } },
        photoWidth = photoWidth,
    )
}

/**
 * The mosaic framed beside the header's words (DESIGN.md "Activity header"): rounded, in the trailing column's width and [height] tall. Its
 * only photo keeps its own shape ([HeaderFrame]), so one standing alone upright leaves the violet beside it rather than a filler.
 */
@Composable
internal fun FramedMosaic(
    state: ActivityDetailPage,
    picture: HeaderPicture,
    page: PageColors,
    height: Dp,
    onPicture: (PageJump) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mosaic = picture.mosaic ?: return
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
        val frame = HeaderFrame.of(mosaic, picture.media.firstOrNull()?.aspectRatio, maxWidth, height)
        HeaderMosaic(
            state,
            picture,
            page,
            height,
            onPicture,
            Modifier.width(frame.width).clip(FRAME_SHAPE).testTag(HeaderTags.FRAME),
            frame.photo,
        )
    }
}

/** How wide the framed picture is, and its only [photo] in it when that has a width of its own. */
internal data class HeaderFrame(val width: Dp, val photo: Dp?) {
    companion object {
        /** The least of the frame a map or an effort picture keeps beside a photo. */
        private const val BESIDE_LEAST = 0.4f

        /** A photo wider than it is tall beside a map: half, since its own shape would leave the map a sliver. */
        private const val LANDSCAPE_SHARE = 0.5f

        /** The frame for [mosaic] in [room] by [height], its first photo [ratio] (width over height; null when unknown). */
        fun of(mosaic: MediaMosaic, ratio: Float?, room: Dp, height: Dp): HeaderFrame {
            if (mosaic.photos != 1 || ratio == null || ratio <= 0f) return HeaderFrame(room, null)
            val upright = ratio < 1f
            val own = height * ratio
            return when {
                mosaic.beside == 0 -> HeaderFrame(if (upright) own.coerceAtMost(room) else room, null)
                upright -> HeaderFrame(room, own.coerceAtMost(room * (1 - BESIDE_LEAST)))
                else -> HeaderFrame(room, room * LANDSCAPE_SHARE)
            }
        }
    }
}

/** An effort picture in the header: taller than a card's. */
private val EFFORT_HEIGHT = 200.dp
private val TILE_GAP = 2.dp
private val FRAME_SHAPE = RoundedCornerShape(12.dp)
