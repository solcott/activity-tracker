package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat

/**
 * What the card of a map browse selection holds (DESIGN.md "Map browse"), on Explore's sheet or its card over the map (places/explore): the
 * place's mark and name with a clear button ([onClear]), the muted line of what it is, its figures in thirds, and the one filled action
 * ([onOpen]). In its amenity form (places/amenities) it shows the amenity's open lines, source and outlined Directions in place of the
 * figures and Open.
 */
@Composable
fun BrowseSelectionContent(selection: BrowseSelection, onClear: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.testTag(TestTags.BROWSE_SELECTION).padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlaceMark(selection.mark)
            Text(selection.name.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AppIconButton(AppIcon.Close, MapBrowseTexts.clearSelection.string(), onClear)
        }
        Column(Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                selection.line.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selection.figures.isNotEmpty()) {
                Row(Modifier.fillMaxWidth()) {
                    for (figure in selection.figures) {
                        AppStat(figure.value.string(), figure.label.string(), Modifier.weight(1f))
                    }
                    // Thirds even with fewer figures, so a name result's two line up with an area row's three.
                    repeat(MAX_FIGURES - selection.figures.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            val amenity = selection.amenity
            if (amenity != null) {
                // An amenity has no page (places/amenities): its open lines and Directions, and no Open.
                AmenityOpenLines(amenity)
            } else {
                AppButton(onOpen, Modifier.fillMaxWidth()) { Text(selection.openLabel.string()) }
            }
        }
    }
}

private const val MAX_FIGURES = 3
