package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * A tonal banner over the work it is about (DESIGN.md "Banners"): a time zone to choose, duplicates found, a save that stopped, a lost fix.
 * It fills the width in the [tone]'s container colour with the theme's medium corners, its [content] in body text in the matching ink.
 * [leading] (a glyph) sits before the content, and [action] (one text button: Review, Retry, Dismiss) at the trailing edge.
 */
@Composable
fun AppBanner(
    tone: AppBannerTone,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val (container: Color, ink: Color) =
        when (tone) {
            AppBannerTone.Info -> colors.secondaryContainer to colors.onSecondaryContainer
            AppBannerTone.Error -> colors.errorContainer to colors.onErrorContainer
        }
    Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = container, contentColor = ink) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            // An action's text button brings its own 48dp touch height, so the banner pads less around it to stay as tall as one line
            // needs.
            val vertical = if (action != null) 4.dp else 12.dp
            Row(
                Modifier.padding(start = 16.dp, end = if (action != null) 8.dp else 16.dp, top = vertical, bottom = vertical),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                // Read out when it appears or changes, as the save bar's status is: a failure at once, news when the reader is free.
                val live = if (tone == AppBannerTone.Error) LiveRegionMode.Assertive else LiveRegionMode.Polite
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) { liveRegion = live },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
                action?.invoke()
            }
        }
    }
}
