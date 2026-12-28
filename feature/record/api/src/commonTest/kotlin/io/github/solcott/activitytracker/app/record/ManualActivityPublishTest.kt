package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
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

/** Add activity's publish bar (adopt-save-bar): what it saves once a duration is in, and why it can't before. */
class ManualActivityPublishTest {
    private fun state(seconds: Long, saving: Boolean = false) =
        ManualActivityState(
            type = ActivityTypeField(ActivityType(Sport.RIDE), persistentListOf()),
            title = textFieldStateOf("Evening Ride"),
            details = ActivityDetailsFields(textFieldStateOf(), diveSite = null, media = persistentListOf(), maxMedia = 10, eventSink = {}),
            entry = EntryFields(durationSeconds = seconds),
            saving = saving,
            error = null,
            visibility = VisibilityFields(activity = Visibility.PUBLIC),
            eventSink = {},
        )

    @Test
    fun withADurationItSaysWhatItSaves() {
        val state = state(3_300)
        assertEquals(ActivityFormTexts.publishTitle, state.publishTitle)
        assertEquals(ActivityFormTexts.publishLine(ActivityType(Sport.RIDE), Visibility.PUBLIC, 0), state.publishLine)
        assertEquals(LabelText.save(false), state.publishLabel)
        assertTrue(state.canPublish)
    }

    @Test
    fun withoutADurationItSaysOneIsNeeded() {
        val state = state(0)
        assertEquals(EntryTexts.needsDuration, state.publishLine)
        assertFalse(state.canPublish)
    }

    @Test
    fun aFigureItCantSaveIsNamed() {
        val state = state(3_300).let { it.copy(entry = it.entry.copy(startProblem = EntryTexts.startInFuture)) }
        assertEquals(EntryTexts.cantSave, state.publishTitle)
        assertEquals(state.entry.blocked, state.publishLine)
        assertFalse(state.canPublish)
    }

    @Test
    fun savingHoldsSaveAndShowsProgress() {
        val state = state(3_300, saving = true)
        assertTrue(state.publishing)
        assertFalse(state.canPublish)
    }
}
