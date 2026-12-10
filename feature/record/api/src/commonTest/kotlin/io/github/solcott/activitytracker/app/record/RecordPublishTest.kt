package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf

/** The Save step's publish bar (adopt-save-bar): what it saves, its label, and when Save can be used. */
class RecordPublishTest {
    private fun state(saving: Boolean = false, textsFit: Boolean = true) =
        RecordState(
            status = RecordingState.Status.Paused,
            elapsed = 42.minutes,
            distanceMeters = 12_000.0,
            movingSeconds = 2_400,
            elevationGainMeters = 180.0,
            type = ActivityTypeField(ActivityType(Sport.RUN), persistentListOf()),
            title = textFieldStateOf("Lunch run"),
            hasPermission = true,
            saving = saving,
            error = null,
            visibility = VisibilityFields(activity = Visibility.FOLLOWERS),
            textsFit = textsFit,
            saveStep = true,
            eventSink = {},
        )

    @Test
    fun saysWhatItSavesWithNoPhotos() {
        val state = state()
        assertEquals(ActivityFormTexts.publishTitle, state.publishTitle)
        assertEquals(ActivityFormTexts.publishLine(ActivityType(Sport.RUN), Visibility.FOLLOWERS, 0), state.publishLine)
        assertEquals(LabelText.save(false), state.publishLabel)
        assertTrue(state.canPublish)
    }

    @Test
    fun savingOrOverLongTextsHoldSave() {
        val saving = state(saving = true)
        assertTrue(saving.publishing)
        assertEquals(LabelText.save(true), saving.publishLabel)
        assertFalse(saving.canPublish)
        assertFalse(state(textsFit = false).canPublish)
    }
}
