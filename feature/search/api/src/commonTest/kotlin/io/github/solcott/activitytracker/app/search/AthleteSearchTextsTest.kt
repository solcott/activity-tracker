package io.github.solcott.activitytracker.app.search

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.pagedStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What Find athletes says, which both UIs ask (dev/shared-display-text). */
class AthleteSearchTextsTest {
    private fun state(typed: String) = AthleteSearchState(textFieldStateOf(typed), pagedStateOf<ProfileViewBasic, Unit>(), eventSink = {})

    @Test
    fun thePageIsCalledFindAthletes() {
        assertEquals(AppText.named("search_title"), AthleteSearchTexts.title)
    }

    @Test
    fun aBlankQueryPromptsAndIsNeverEmpty() {
        assertEquals(AppText.named("search_prompt"), AthleteSearchTexts.prompt(state("  ")))
        assertNull(AthleteSearchTexts.empty(state("  ")))
    }

    @Test
    fun noMatchNamesTheTrimmedQuery() {
        assertNull(AthleteSearchTexts.prompt(state("  zzz ")))
        assertEquals(AppText.named("search_no_results", AppText.written("zzz")), AthleteSearchTexts.empty(state("  zzz ")))
    }
}
