package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentSetOf

/** A trail's official photo and description on the Trail page (segments/path-media, segments/path-page). */
@OptIn(ExperimentalTestApi::class)
class PathMediaUiTest {
    @Test
    fun thePhotoAndFoldedDescriptionShareOneCredit() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview { PathUi(PathSamples.media.copy(eventSink = { events += it })) } }
        onNodeWithTag(OFFICIAL_PHOTO_TAG).assertContentDescriptionEquals("Photo of Ann's. Opens the trail's photos.")
        onNodeWithText("Photo and text: Draper City GIS Division · CC BY 4.0").assertExists()
        onNodeWithText("Photo:", substring = true).assertDoesNotExist()
        // By their click actions: on a phone the sheet's lower part sits off its visible height.
        onNodeWithTag(OFFICIAL_PHOTO_TAG).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag(DESCRIPTION_TOGGLE_TAG).assertTextEquals("More").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(PathEvent.OpenOfficialPhoto, PathEvent.ToggleDescription), events)
    }

    @Test
    fun aWholeDescriptionFoldsAgain() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.mediaExpanded) } }
        onNodeWithText("Less").assertExists()
        onNodeWithText("Bring water", substring = true).assertExists()
    }

    @Test
    fun aShortDescriptionHasNoControl() = runComposeUiTest {
        val short =
            PathSamples.media.let { state ->
                val path = state.path!!.copy(description = state.path!!.description!!.copy(text = "A short loop."))
                state.copy(content = state.content.copy(data = state.content.data.copy(path = path)))
            }
        setContent { AppPreview { PathUi(short) } }
        onNodeWithText("A short loop.").assertExists()
        onNodeWithText("More").assertDoesNotExist()
    }

    @Test
    fun aPlainTrailLaysOutAsBefore() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithTag(OFFICIAL_PHOTO_TAG).assertDoesNotExist()
        onNodeWithTag(OFFICIAL_DESCRIPTION_TAG).assertDoesNotExist()
    }

    @Test
    fun anExpandedSectionShowsItsMediaOverItsRows() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview { PathUi(PathSamples.sectionMedia.copy(eventSink = { events += it })) } }
        onNodeWithTag(SECTION_MEDIA_TAG).assertExists()
        onNodeWithTag(OFFICIAL_PHOTO_TAG).assertContentDescriptionEquals("Photo of Limelight. Opens the trail's photos.")
        onNodeWithTag(OFFICIAL_PHOTO_TAG).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithTag(DESCRIPTION_TOGGLE_TAG).assertTextEquals("More").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf(PathEvent.OpenSectionPhoto("Limelight"), PathEvent.ToggleSectionDescription("Limelight")), events)
    }

    @Test
    fun aCollapsedSectionHidesItsMedia() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.sectionMedia.copy(collapsed = persistentSetOf("Limelight"))) } }
        onNodeWithTag(SECTION_MEDIA_TAG).assertDoesNotExist()
    }

    @Test
    fun aSectionsWholeDescriptionFoldsAgain() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.sectionMediaExpanded) } }
        onNodeWithText("Less").assertExists()
        onNodeWithText("Dogs, hikers, and horses are not allowed.").assertExists()
    }
}
