package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** One file's publish bar (adopt-save-bar): what it saves, or why Save waits. */
class ImportPublishTest {
    private val read =
        ImportActivityState(
            reading = false,
            preview = ImportPreview(fileName = "morning-ride.fit", polyline = null, clock = null),
            type = ActivityTypeField(ActivityType(Sport.RIDE), persistentListOf()),
            title = textFieldStateOf(),
            defaultTitle = null,
            saving = false,
            error = null,
            visibility = VisibilityFields(activity = Visibility.FOLLOWERS),
            eventSink = {},
        )

    @Test
    fun aReadFileSaysWhatItSaves() {
        assertEquals(ActivityFormTexts.publishTitle, read.publishTitle)
        assertEquals(ActivityFormTexts.publishLine(ActivityType(Sport.RIDE), Visibility.FOLLOWERS, 0), read.publishLine)
        assertEquals(LabelText.save(false), read.publishLabel)
        assertTrue(read.canPublish)
    }

    @Test
    fun checkingTheLogHoldsSaveAndSaysSo() {
        val state = read.copy(duplicateCheck = DuplicateCheck.Checking)
        assertEquals(ImportActivityTexts.publishChecking, state.publishLine)
        assertFalse(state.canPublish)
    }

    @Test
    fun aRecordingNamesTheActivityItJoinsOrWhyItCant() {
        val lunch =
            ExistingActivityPreview(
                title = "Lunch loop",
                start = ImportStart(epochSeconds = 1_715_688_060, utcOffsetMinutes = 0),
                device = null,
            )
        val adding = read.copy(addsRecording = true, addingTo = lunch)
        assertEquals(ImportActivityTexts.addsRecording, adding.publishTitle)
        assertEquals(AppText.written("Lunch loop"), adding.publishLine)
        val tooFar = adding.copy(tooFarFromTarget = true)
        assertEquals(ImportActivityTexts.publishTooFar, tooFar.publishLine)
        assertFalse(tooFar.canPublish)
    }

    @Test
    fun savingShowsProgressAndHoldsSave() {
        val saving = read.copy(saving = true)
        assertTrue(saving.publishing)
        assertEquals(LabelText.save(true), saving.publishLabel)
        assertFalse(saving.canPublish)
    }
}
