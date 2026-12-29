package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.gear.GearItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility

/**
 * The shared gear row (DESIGN.md, Gear item row): the type's tile, the kind and audience mark, the total as value over unit, and Retired.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun GearItemRows() {
    ComponentPreview {
        AppGroup(top = 0.dp, inset = 0.dp) {
            GearItemRow(
                "Gravel bike",
                GearType.BIKE,
                "Gravel",
                onClick = {},
                visibility = Visibility.PUBLIC,
                totalValue = "3,200",
                totalUnit = "km",
            )
            AppStripDivider()
            GearItemRow(
                "Powder skis",
                GearType.SKI,
                "Freeride",
                onClick = {},
                visibility = Visibility.FOLLOWERS,
                totalValue = "41,000",
                totalUnit = "m",
            )
            AppStripDivider()
            GearItemRow(
                "Race flats",
                GearType.SHOES,
                "Road",
                onClick = {},
                retired = true,
                totalValue = "612",
                totalUnit = "km",
            )
            AppStripDivider()
            GearItemRow("New helmet", GearType.HELMET, "Helmet", onClick = null)
        }
    }
}
