package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate

/**
 * Edit event's Race card with its Course closures row (segments/trail-updates, design 4A): not asked, waiting with the sheet open,
 * approved, declined, revoked, changed after a decision, an organization that isn't verified, and a resort's 21-day uphill challenge.
 */
object CourseGrantSamples {
    /** Who Corner Canyon Classic's course crosses: Draper City's land and two trails Draper Trail Alliance stewards. */
    val crossings =
        persistentListOf(
            CourseCrossingRow(
                name = "Draper City",
                role = AppText.named("course_grant_role_land_manager"),
                segments = AppText.written("Ghost Falls, Clark's, Rush and Canyon Hollow"),
                domain = "draper.utah.gov",
                avatar = null,
            ),
            CourseCrossingRow(
                name = "Draper Trail Alliance",
                role = AppText.named("course_grant_role_steward"),
                segments = AppText.written("Clark's and Rush"),
                domain = "drapertrails.org",
                avatar = null,
            ),
        )

    private fun asked(state: String, form: ClubEventEditState, changed: Boolean? = null) =
        form.copy(
            courseGrant = CourseGrantView(state, windowEnd = form.grantEnd, changed = changed),
            grantAsked = true,
            grantContact = textFieldStateOf("Sam Ortiz, race director · 801-555-0142"),
            grantAbout = textFieldStateOf("Draper City special event permit 26-114; Draper Trail Alliance agreed on May 2."),
        )

    val all: Map<String, ClubEventEditState>
        get() {
            val form = RaceSamples.edit.getValue("race")
            val waiting = asked("waiting", form)
            val challenge =
                form.copy(
                    title = textFieldStateOf("Snowbird Uphill Challenge"),
                    windowStartDate = LocalDate(2026, 2, 1),
                    windowStartMinute = 6 * 60,
                    windowEndDate = LocalDate(2026, 2, 22),
                    windowEndMinute = 9 * 60,
                )
            return mapOf(
                "grantNotAsked" to form,
                "grantWaiting" to waiting.copy(grantSheetOpen = true, crossings = crossings),
                "grantApproved" to asked("approved", form),
                "grantDeclined" to asked("rejected", form),
                "grantRevoked" to asked("revoked", form),
                "grantChanged" to asked("approved", form).copy(grantChanged = true),
                "grantNotVerified" to form.copy(organizerVerified = false, grantSheetOpen = true, crossings = crossings),
                "grantAsking" to form.copy(grantAsked = true, grantSheetOpen = true, crossings = crossings),
                "grantChallenge" to asked("approved", challenge).copy(grantSheetOpen = true, crossings = persistentListOf()),
            )
        }
}
