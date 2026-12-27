package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlin.test.Test
import kotlin.test.assertTrue

/** An activity card's highlight line (feed/feed-cards). */
@OptIn(ExperimentalTestApi::class)
class HighlightLineUiTest {
    @Composable
    private fun Card(activity: ActivityView, fontScale: Float = 1f) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
            AppPreview { ActivityCard(activity, onClick = {}, onAuthorClick = null, onLike = null, onOpenMedia = {}) }
        }
    }

    @Test
    fun itSitsBetweenTheFiguresAndTheGoalsAndReadsAsOnePhrase() = runComposeUiTest {
        setContent { Card(ActivityCardSamples.distancePr) }
        val line = onNodeWithTag(TestTags.CARD_HIGHLIGHTS, useUnmergedTree = true)
        line.assertContentDescriptionEquals("5 km PR in 21:40, 3 more")
        val at = line.getUnclippedBoundsInRoot()
        val figure = onNodeWithText("Distance", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val goals = onNodeWithTag(TestTags.CARD_GOALS_MET, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(figure.bottom <= at.top && at.bottom <= goals.top, "figures $figure, highlights $at, goals $goals")
    }

    @Test
    fun aLongNameWrapsUnderItsBadgeAtLargeText() = runComposeUiTest {
        setContent { Card(ActivityCardSamples.segmentPr, fontScale = 2f) }
        val line = onNodeWithTag(TestTags.CARD_HIGHLIGHTS, useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(line.bottom - line.top > 60.dp, "the badge stands over the whole name: $line")
    }

    @Test
    fun noHighlightNoLine() = runComposeUiTest {
        setContent { Card(ActivityCardSamples.ride) }
        onNodeWithTag(TestTags.CARD_HIGHLIGHTS, useUnmergedTree = true).assertDoesNotExist()
    }
}
