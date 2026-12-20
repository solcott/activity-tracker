package io.github.solcott.activitytracker.app.media

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** feed/photo-descriptions: the gallery's ALT badge shows on a described photo and opens its description. */
@OptIn(ExperimentalTestApi::class)
class MediaGalleryAltUiTest {
    @Test
    fun aDescribedPhotoShowsTheBadgeWhichAsksToShowItsDescription() = runComposeUiTest {
        val sent = mutableListOf<MediaGalleryEvent>()
        setContent {
            AppPreview {
                MediaGalleryUi(MediaGalleryState(ContentStates.loaded(MediaGallerySamples.items), eventSink = { sent += it }))
            }
        }
        onNodeWithTag(TestTags.MEDIA_ALT_BADGE, useUnmergedTree = true).assertIsDisplayed()
        onNodeWithText("The view from the ridge").assertDoesNotExist()
        onNodeWithContentDescription("Show description").performClick()
        assertEquals(listOf(MediaGalleryEvent.ToggleAlt), sent.filterIsInstance<MediaGalleryEvent.ToggleAlt>())
    }

    @Test
    fun theOpenDescriptionShowsOverThePhoto() = runComposeUiTest {
        setContent { AppPreview { MediaGalleryUi(MediaGallerySamples.variants.getValue("altShown")) } }
        onNodeWithText("The view from the ridge").assertIsDisplayed()
        onNodeWithContentDescription("Hide description").assertIsDisplayed()
    }

    @Test
    fun aPhotoWithNoDescriptionShowsNoBadge() = runComposeUiTest {
        setContent { AppPreview { MediaGalleryUi(MediaGalleryState(ContentStates.loaded(MediaGallerySamples.items), page = 1)) } }
        onNodeWithTag(TestTags.MEDIA_ALT_BADGE, useUnmergedTree = true).assertDoesNotExist()
    }
}
