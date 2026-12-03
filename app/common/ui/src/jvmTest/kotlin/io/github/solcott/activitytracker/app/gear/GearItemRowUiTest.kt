package io.github.solcott.activitytracker.app.gear

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals

/** The shared gear row (DESIGN.md, Gear item row): its name, kind, audience and total, Retired, and opening the item. */
@OptIn(ExperimentalTestApi::class)
class GearItemRowUiTest {
    @Test
    fun theRowReadsItsNameKindAudienceAndTotal() = runComposeUiTest {
        var opened = 0
        setContent {
            AppPreview {
                GearItemRow(
                    "Gravel bike",
                    GearType.BIKE,
                    "Gravel",
                    onClick = { opened++ },
                    visibility = Visibility.PUBLIC,
                    totalValue = "3,200",
                    totalUnit = "km",
                )
            }
        }
        onNodeWithText("Gravel").assertExists()
        onAllNodesWithText("Public", useUnmergedTree = true)[0].assertExists()
        onNode(hasText("3,200") and hasText("km")).assertExists()
        onNodeWithText("Gravel bike").performClick()
        assertEquals(1, opened)
    }

    @Test
    fun aRetiredItemCarriesTheBadge() = runComposeUiTest {
        setContent {
            AppPreview { GearItemRow("Race flats", GearType.SHOES, "Road", onClick = null, retired = true, retiredLabel = "Retired") }
        }
        onNodeWithText("Retired").assertExists()
        onNodeWithText("Race flats").assertExists()
    }
}
