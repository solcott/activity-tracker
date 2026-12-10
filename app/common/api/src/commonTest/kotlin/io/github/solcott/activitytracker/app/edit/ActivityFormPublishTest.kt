package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertEquals

/** The activity form's bar (ui/card-pages "The activity form says what it saves"). */
class ActivityFormPublishTest {
    @Test
    fun aRideWithPhotosNamesThem() {
        val ride = ActivityType(Sport.RIDE)
        assertEquals(
            AppText.dotted(
                LabelText.activityType(ride),
                LabelText.visibility(Visibility.FOLLOWERS),
                AppText.count("activity_form_publish_photos", 2),
            ),
            ActivityFormTexts.publishLine(ride, Visibility.FOLLOWERS, 2),
        )
    }

    @Test
    fun noPhotosLeaveThemOut() {
        val run = ActivityType(Sport.RUN)
        assertEquals(
            AppText.dotted(LabelText.activityType(run), LabelText.visibility(Visibility.PUBLIC)),
            ActivityFormTexts.publishLine(run, Visibility.PUBLIC, 0),
        )
    }
}
