package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSignWarning
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.theme.PlaceSignColors

/**
 * The overhead band at the foot of a cave's or cavern's dive sign (sites/site-records, DESIGN.md "Place sign"): full width on the darker
 * navy under a white hairline, the warning triangle in the sign's ink, and the semibold title over the type's line, read as one phrase.
 */
@Composable
internal fun OverheadBand(warning: PlaceSignWarning, colors: PlaceSignColors) {
    val spoken = warning.spoken.string()
    Row(
        Modifier.fillMaxWidth()
            .testTag(TestTags.PLACE_SIGN_WARNING)
            .background(PlaceSignColors.OverheadBand)
            .drawBehind { drawLine(PlaceSignColors.OverheadRule, Offset(0f, 0f), Offset(size.width, 0f), BAND_HAIRLINE.toPx()) }
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(horizontal = BAND_SIDE, vertical = BAND_PADDING),
        horizontalArrangement = Arrangement.spacedBy(BAND_GAP),
    ) {
        PlatformIcon(AppIcon.Warning, contentDescription = null, Modifier.padding(top = BAND_ICON_TOP), tint = colors.ink, size = BAND_ICON)
        Column {
            Text(warning.title.string(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.ink)
            Text(warning.line.string(), style = MaterialTheme.typography.bodySmall, color = PlaceSignColors.OverheadLine)
        }
    }
}

/** As the sign's sides, so the band's triangle lines up with the sign's marks. */
private val BAND_SIDE: Dp = 16.dp
private val BAND_HAIRLINE: Dp = 1.dp
private val BAND_PADDING: Dp = 12.dp
private val BAND_GAP: Dp = 12.dp
private val BAND_ICON: Dp = 20.dp
private val BAND_ICON_TOP: Dp = 1.dp
