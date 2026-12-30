package io.github.solcott.activitytracker.app.club

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.layout.ClubRidge
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlinx.coroutines.delay

// What a club's header is drawn with (clubs/club-page): its ridge and sun, or its cover photo.

/**
 * The club's own skyline at the foot of a header with no cover photo: three ranges of straight, broken slopes placed by [ClubRidge], a
 * wider window showing more of them. On a day with a club event ([sunUp]) the sun stands over the far range, behind it, and rises once a
 * visit. Decoration, so unread.
 */
@Composable
internal fun ClubRidgeArt(look: ClubLook, sunUp: Boolean, modifier: Modifier = Modifier) {
    var risen by rememberSaveable { mutableStateOf(false) }
    val still = reducesMotion() || LocalInspectionMode.current
    val below = remember { Animatable(if (risen || still) 0f else 1f) }
    LaunchedEffect(sunUp, still) {
        if (!sunUp) return@LaunchedEffect
        if (still) {
            below.snapTo(0f)
        } else if (!risen) {
            // Once the header has drawn.
            delay(RISE_AFTER_MS)
            below.animateTo(0f, tween(RISE_MS, easing = LinearOutSlowInEasing))
        }
        risen = true
    }
    Spacer(
        modifier.clipToBounds().testTag(if (sunUp) ClubHeaderTags.RIDGE_WITH_SUN else ClubHeaderTags.RIDGE).drawWithCache {
            val width = size.width.toDp().value
            val height = size.height.toDp().value
            val far = range(look.ridge.far(width), size.height)
            val middle = range(look.ridge.middle(width), size.height)
            val front = range(look.ridge.front(width), size.height)
            val sun = Offset(look.ridge.sunX(width).dp.toPx(), look.ridge.sunY(width, height).dp.toPx())
            onDrawBehind {
                if (sunUp) drawCircle(look.sun, ClubRidge.SUN_SIZE.dp.toPx() / 2, sun + Offset(0f, below.value * SUN_CLIMB.toPx()))
                drawPath(far, look.far)
                drawPath(middle, look.middle)
                drawPath(front, look.front)
            }
        },
    )
}

/** One range filled down to the foot: [points] are `x, y` pairs, `x` in dp and `y` a share of [height] from the top. */
private fun Density.range(points: List<Float>, height: Float): Path =
    Path().apply {
        moveTo(0f, height)
        for (i in 0 until points.lastIndex step 2) lineTo(points[i].dp.toPx(), points[i + 1] * height)
        lineTo(points[points.lastIndex - 1].dp.toPx(), height)
        close()
    }

/**
 * The club's cover photo, cropped to fill its place, which is the far range's colour while it loads and the plain ground once it can't be.
 * With a [shade] its top is darkened, so the status bar's icons read over a bright photo.
 */
@Composable
internal fun ClubCover(url: String, club: ClubViewBasic, look: ClubLook, modifier: Modifier = Modifier, shade: Boolean = false) {
    var failed by remember(url) { mutableStateOf(false) }
    Box(modifier.background(if (failed) look.ground else look.far).testTag(if (failed) ClubHeaderTags.NO_COVER else ClubHeaderTags.COVER)) {
        AsyncImage(
            url,
            contentDescription = ClubPageTexts.coverDescription(club.displayName).string(),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            onError = { failed = true },
        )
        if (shade && !failed) Spacer(Modifier.fillMaxWidth().height(SHADE_HEIGHT).background(SHADE))
    }
}

private val SHADE_HEIGHT = 110.dp
private val SHADE =
    Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.6f), 0.4f to Color.Black.copy(alpha = 0.5f), 1f to Color.Transparent)

/** How far the sun climbs, from behind the range. */
private val SUN_CLIMB = 40.dp
private const val RISE_AFTER_MS = 250L
private const val RISE_MS = 600
