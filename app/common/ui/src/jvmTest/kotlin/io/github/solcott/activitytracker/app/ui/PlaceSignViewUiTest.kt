package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.RiverTexts
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import kotlin.test.Test
import kotlinx.collections.immutable.toImmutableList

/** A whitewater section's water sign (segments/path-page): its kicker, class tile and figures, and its swatch in place lists. */
@OptIn(ExperimentalTestApi::class)
class PlaceSignViewUiTest {
    private fun section(trail: TrailAttributes, rapids: Int = 11, gradient: Boolean = true) =
        PlaceSign(
            PlaceSignLook.River,
            RiverTexts.kicker,
            "Westwater Canyon",
            figures =
                RiverTexts.signFigures(27_520, 46.94.takeIf { gradient }, 0.0.takeIf { gradient }, rapids, UnitSystem.Imperial)
                    .toImmutableList(),
            riverClass = RiverTexts.signClass(trail),
        )

    private fun hasDescription(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(text))

    @Test
    fun harderRapid() = runComposeUiTest {
        setContent { AppPreview { PlaceSignView(section(TrailAttributes(whitewaterClass = 3, whitewaterHardest = 4))) } }
        onNodeWithText("Whitewater · Paddle").assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_TILE).assert(hasDescription("Class III, hardest rapid IV"))
        onNodeWithText("III", useUnmergedTree = true).assertExists()
        onNodeWithText("(IV)", useUnmergedTree = true).assertExists()
        onNodeWithText("17.1 mi").assertExists()
        onNodeWithText("9 ft/mi").assertExists()
        onNodeWithText("Gradient").assertExists()
        onNodeWithText("11").assertExists()
        onNodeWithText("Rapids").assertExists()
    }

    @Test
    fun noClass() = runComposeUiTest {
        setContent { AppPreview { PlaceSignView(section(TrailAttributes(), rapids = 0, gradient = false)) } }
        // The tile holds the river glyph alone and reads nothing.
        onNodeWithTag(TestTags.PLACE_SIGN_TILE, useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_TILE).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        onNodeWithText("III", useUnmergedTree = true).assertDoesNotExist()
        // No profile and no rapids: its Length alone.
        onNodeWithText("Length").assertExists()
        onNodeWithText("Gradient").assertDoesNotExist()
        onNodeWithText("Rapids").assertDoesNotExist()
    }

    @Test
    fun aSectionsRowLeadsWithTheWaterSwatch() = runComposeUiTest {
        setContent {
            AppPreview { PlaceRow(AppText.written("Westwater Canyon"), RiverTexts.section, mark = BrowseMark.Water(SpotGlyph.River)) }
        }
        onNodeWithTag(TestTags.PLACE_MARK_WATER, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aGradedRapidsRowLeadsWithItsNumeral() = runComposeUiTest {
        setContent { AppPreview { PlaceRow(AppText.written("Skull"), AppText.named("amenity_kind_rapid"), mark = BrowseMark.Rapid(4)) } }
        onNodeWithTag(TestTags.PLACE_MARK_RAPID, useUnmergedTree = true).assertExists()
        onNodeWithText("IV", useUnmergedTree = true).assertExists()
    }
}
