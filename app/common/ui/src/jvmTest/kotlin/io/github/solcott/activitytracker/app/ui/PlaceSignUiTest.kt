package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.segment.PlaceSignLook
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** The place sign (ui/card-pages): the paved sign's centre line keeps clear of a long name at large text. */
@OptIn(ExperimentalTestApi::class)
class PlaceSignUiTest {
    private val paved =
        PlaceSign(
            PlaceSignLook.Paved,
            AppText.named("path_kind_trail"),
            "Jordan River Parkway: Legacy Nature Preserve to Center Street",
            figures = persistentListOf(SignFigure(AppText.written("5.00 km"), AppText.named("path_figure_length"))),
        )

    @Test
    fun theCentreLineRunsBelowALongNameAtTwiceTheTextSize() = runComposeUiTest {
        setContent {
            AppPreview {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 2f)) {
                    PlaceSignView(paved, Modifier.width(360.dp))
                }
            }
        }
        val name = onNodeWithTag(TestTags.PLACE_SIGN_NAME, useUnmergedTree = true).getBoundsInRoot()
        val line = onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).getBoundsInRoot()
        assertTrue(line.top >= name.bottom, "centre line at ${line.top} over the name, which ends at ${name.bottom}")
    }

    @Test
    fun onlyThePavedSignDrawsACentreLine() = runComposeUiTest {
        setContent { AppPreview { PlaceSignView(paved.copy(look = PlaceSignLook.Trail)) } }
        onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).assertDoesNotExist()
    }
}
