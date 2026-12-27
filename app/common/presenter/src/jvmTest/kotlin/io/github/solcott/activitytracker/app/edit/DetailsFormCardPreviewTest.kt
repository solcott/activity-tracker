package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant

/** feed/feed-cards: the form's feed card choice follows the activity as an import's type or trim changes it, before it's saved. */
class DetailsFormCardPreviewTest {
    private val start = Instant.parse("2026-01-02T09:00:00Z")
    private val run =
        ActivityRecord(sport = Sport.RUN, startedAt = start, elapsedTime = 3_000, createdAt = start, lapSpeeds = listOf(3_000, 3_100))
    private val ski = run.copy(sport = Sport.SKI, skiRuns = listOf(SkiRun(120, descent = 400)))

    @Test
    fun aNewTypeOffersWhatItSavesWithAndIsNoChange() {
        val form = DetailsForm()
        form.seed(description = null, diveSite = null)
        form.previewFrom(run)
        assertEquals(
            listOf(null, CardPreview.SPLITS, CardPreview.NONE),
            form.fields(isDive = false).cardPreview?.options?.map { it.choice },
        )
        form.previewFrom(ski)
        assertEquals(
            listOf(null, CardPreview.RUNS, CardPreview.SPLITS, CardPreview.NONE),
            form.fields(isDive = false).cardPreview?.options?.map { it.choice },
        )
        assertFalse(form.isChanged)
    }

    @Test
    fun aChoiceTheActivityNoLongerHasSavesAsAutomatic() {
        val form = DetailsForm()
        form.seed(description = null, diveSite = null)
        form.previewFrom(ski)
        form.fields(isDive = false).eventSink(DetailsEvent.ChooseCardPreview(CardPreview.RUNS))
        assertEquals(CardPreview.RUNS, form.savedCardPreview())
        // The athlete switches the type back to a run: no runs to show, so the choice saves as automatic.
        form.previewFrom(run)
        assertNull(form.savedCardPreview())
        // Nothing to offer at all hides the choice.
        form.previewFrom(null)
        assertNull(form.fields(isDive = false).cardPreview)
    }

    @Test
    fun eachPictureTheActivityHasIsOfferedARoutesClimbToo() {
        val form = DetailsForm()
        val session =
            run.copy(
                sport = Sport.CLIMB,
                lapSpeeds = null,
                setPreview = listOf(CardSet(category = "squat", reps = 10)),
                heartRateProfile = List(60) { 120 },
            )
        val climbs = TickSummary(1, sends = 1, firstSends = 0, climbs = listOf(ClimbResult("5.9", gradeSystem = "yds", sent = true)))
        form.seedPreview(session, chosen = CardPreview.ROUTES, climbs)
        assertEquals(
            listOf(null, CardPreview.SETS, CardPreview.ROUTES, CardPreview.HEART_RATE, CardPreview.NONE),
            form.fields(isDive = false).cardPreview?.options?.map { it.choice },
        )
        assertEquals(CardPreview.ROUTES, form.savedCardPreview())
        assertFalse(form.isChanged)
    }
}
