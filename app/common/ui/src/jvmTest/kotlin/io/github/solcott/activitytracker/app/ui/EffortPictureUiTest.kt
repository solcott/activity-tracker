package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.runComposeUiTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import kotlin.test.Test

/** feed/effort-pictures on a feed card: each picture is one labelled image, shown once. */
@OptIn(ExperimentalTestApi::class)
class EffortPictureUiTest {
    private fun ComposeUiTest.show(activity: ActivityView) = setContent {
        AppPreview { ActivityCard(activity, {}, onAuthorClick = null, onLike = null, onOpenMedia = {}) }
    }

    private fun read(activity: ActivityView, label: String) = runComposeUiTest {
        show(activity)
        onAllNodesWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).assertCountEquals(1)
        onNodeWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true)
            .assertContentDescriptionEquals(label)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Image))
        // Its texts are the image's, not items of their own, and nothing under the figures repeats them.
        val title =
            SemanticsMatcher("shows only its title") { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.map { it.text } == listOf(label.substringBefore(","))
            }
        onAllNodes(title).assertCountEquals(0)
    }

    @Test fun setsAreOneImage() = read(ActivityCardSamples.sets, "Sets, 8 sets, 4,900 kg")

    @Test fun setsBesideAPhotoAreOneImage() = read(ActivityCardSamples.setsPhoto, "Sets, 8 sets, 4,900 kg")

    @Test fun lengthsAreOneImage() = read(ActivityCardSamples.lengths, "Lengths, 40 \u00D7 25 m")

    @Test fun routesAreOneImage() = read(ActivityCardSamples.routes, "Routes, 6 of 7 sent")

    @Test fun runsAreOneImage() = read(ActivityCardSamples.runsNoMap, "Runs, 6 runs, 2,757 m")

    @Test fun heartRateIsOneImage() = read(ActivityCardSamples.heartRate, "Heart rate, Max 124 bpm")

    @Test fun powerIsOneImage() = read(ActivityCardSamples.indoorRide, "Power, Max 291 W")

    @Test
    fun nothingToPictureIsNoTile() = runComposeUiTest {
        show(ActivityCardSamples.timeOnly)
        onAllNodesWithTag(TestTags.EFFORT_PICTURE, useUnmergedTree = true).assertCountEquals(0)
    }
}
