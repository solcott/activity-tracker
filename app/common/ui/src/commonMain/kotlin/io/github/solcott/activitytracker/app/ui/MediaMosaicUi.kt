package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.EffortPicture
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.media.MediaMosaic
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureTile
import io.github.solcott.activitytracker.data.moderation.BlurReason
import kotlinx.collections.immutable.ImmutableList

/**
 * An activity's route and photos as one mosaic (feed/activity-page-layout): the large tile (the [map], or the first photo without a route)
 * two thirds wide, and the photos [mosaic] picks stacked beside it, the last saying how many more there are. Tapping a photo calls [onOpen]
 * with its index; the map opens itself. Beside photos with no route, the [effort] picture takes the last tile. Draws nothing for a null
 * [mosaic].
 */
@Composable
@Suppress("LongParameterList") // The tiles, and how a label and a takedown show on the photos.
fun MediaMosaicUi(
    mosaic: MediaMosaic?,
    media: ImmutableList<MediaItem>,
    onOpen: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = MOSAIC_HEIGHT,
    /** Draws the route at the size its modifier and height give. */
    map: (@Composable (Modifier, Dp) -> Unit)? = null,
    blur: BlurReason? = null,
    revealed: Boolean = false,
    onReveal: () -> Unit = {},
    takenDown: Boolean = false,
    /** Each tile's corners: rounded on a page, square on a card, whose own corner clips the mosaic flush to its top (feed/feed-cards). */
    tileShape: Shape = MOSAIC_TILE_SHAPE,
    gap: Dp = MOSAIC_GAP,
    /** What the photos belong to, which a photo with no description is named by: the activity's title (feed/photo-descriptions). */
    subject: String? = null,
    /** The effort picture [MediaMosaic.effort] gives the last tile to, and what tapping it opens, if anything (feed/effort-pictures). */
    effort: EffortPicture? = null,
    onEffort: (() -> Unit)? = null,
    /** How wide the only photo is beside a map or an effort picture, which takes the rest; null leaves the usual two thirds and one. */
    photoWidth: Dp? = null,
) {
    if (mosaic == null) return
    // The count shows over the last photo once it can be seen: a blurred one keeps its reveal.
    val more = mosaic.moreText.takeIf { blur == null || revealed }
    // Each photo the mosaic shows, by its index among the activity's media; the last carries the count.
    val tiles = (0 until mosaic.photos).mapNotNull { i -> media.getOrNull(i)?.let { i to it } }
    val last = tiles.lastOrNull()?.first
    fun label(item: MediaItem, i: Int) = PhotoLabels.of((item as? MediaItem.Photo)?.alt, i, media.size, subject)
    Box(modifier.fillMaxWidth().height(height)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            val own = photoWidth?.takeIf { mosaic.photos == 1 && mosaic.beside == 1 }
            val large = largeTile(mosaic, own)
            val stacked = if (mosaic.map) tiles else tiles.drop(1)
            if (mosaic.map) {
                map?.invoke(large.fillMaxSize().clip(tileShape).background(MaterialTheme.colorScheme.surfaceVariant), height)
            } else {
                tiles.firstOrNull()?.let { (i, item) ->
                    MosaicPhoto(
                        item,
                        label(item, i),
                        { onOpen(i) },
                        more.takeIf { i == last },
                        large.fillMaxSize().tile(i, tileShape),
                        blur,
                        revealed,
                        onReveal,
                        takenDown,
                    )
                }
            }
            val beside = effort?.takeIf { mosaic.effort }
            if (stacked.isNotEmpty() || beside != null) {
                Column(smallTiles(mosaic, own), verticalArrangement = Arrangement.spacedBy(gap)) {
                    stacked.forEach { (i, item) ->
                        val tile = Modifier.weight(1f).fillMaxWidth().tile(i, tileShape)
                        MosaicPhoto(
                            item,
                            label(item, i),
                            { onOpen(i) },
                            more.takeIf { i == last },
                            tile,
                            blur,
                            revealed,
                            onReveal,
                            takenDown,
                        )
                    }
                    if (beside != null) EffortPictureTile(beside, Modifier.weight(1f).fillMaxWidth(), tileShape, onEffort)
                }
            }
        }
    }
}

/** The large tile's width: a photo's [own] beside an effort picture, what a photo of its own width leaves the map, else its usual share. */
private fun RowScope.largeTile(mosaic: MediaMosaic, own: Dp?): Modifier =
    when {
        own != null && !mosaic.map -> Modifier.width(own)
        own == null && mosaic.beside > 0 -> Modifier.weight(LARGE_SHARE)
        else -> Modifier.weight(1f)
    }

/** The width of the tiles beside the large one: a photo's [own] beside a map, else the rest. */
private fun RowScope.smallTiles(mosaic: MediaMosaic, own: Dp?): Modifier =
    if (own != null && mosaic.map) Modifier.width(own).fillMaxHeight() else Modifier.weight(1f).fillMaxSize()

/** A photo tile at [index] among the activity's media, cropped to [shape] and tagged for tests. */
private fun Modifier.tile(index: Int, shape: Shape): Modifier = testTag(TestTags.cardMosaicPhoto(index)).clip(shape)

/** One photo tile of the mosaic, cropped to its shape, with [more] ("+2") over it on a neutral scrim. */
@Composable
@Suppress("LongParameterList") // The photo, its count, and how a label and a takedown show.
private fun MosaicPhoto(
    item: MediaItem,
    label: AppText,
    onClick: () -> Unit,
    more: AppText?,
    modifier: Modifier = Modifier,
    blur: BlurReason? = null,
    revealed: Boolean = false,
    onReveal: () -> Unit = {},
    takenDown: Boolean = false,
) {
    Box(modifier) {
        MediaPhoto(item, onClick, Modifier.fillMaxSize(), blur, revealed, onReveal, takenDown, label)
        if (more != null) {
            Box(Modifier.matchParentSize().background(MORE_SCRIM), contentAlignment = Alignment.Center) {
                Text(more.string(), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** A phone's mosaic height; a wide window's side pane uses the same. */
val MOSAIC_HEIGHT = 300.dp

internal val MOSAIC_GAP = 8.dp
val MOSAIC_TILE_SHAPE = RoundedCornerShape(16.dp)
internal const val LARGE_SHARE = 2f
private val MORE_SCRIM = Color.Black.copy(alpha = 0.45f)
