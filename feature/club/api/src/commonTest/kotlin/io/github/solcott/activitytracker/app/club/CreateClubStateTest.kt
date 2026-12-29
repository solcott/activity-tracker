package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A club's name is held to the lexicon's limits as the lexicon counts them. */
class CreateClubStateTest {
    private fun named(name: String) =
        CreateClubState(
            name = textFieldStateOf(name),
            handle = textFieldStateOf(""),
            domain = null,
            about = textFieldStateOf(""),
            pinName = textFieldStateOf(""),
        )

    @Test
    fun aNameCountsGraphemesNotUtf16Units() {
        // 40 emoji: 80 UTF-16 units, 40 graphemes.
        assertTrue(named("🏃".repeat(40)).nameValid)
        assertFalse(named("🏃".repeat(65)).nameValid)
        assertTrue(named("a".repeat(64)).nameValid)
        assertFalse(named("a".repeat(65)).nameValid)
        assertFalse(named("   ").nameValid)
    }

    @Test
    fun theHandleLineSaysTakenThenInvalidThenWhatItWillBe() {
        fun state(handle: String, taken: Boolean = false, domain: String? = ".clubs.test") =
            named("Lone Peak").copy(handle = textFieldStateOf(handle), domain = domain, handleTaken = taken)
        fun line(key: String, full: String) = AppText.named(key, AppText.written(full))

        assertEquals(line("create_club_handle_help", "lonepeak.clubs.test"), state("lonepeak").handleLine)
        assertEquals(line("create_club_handle_taken", "lonepeak.clubs.test"), state("lonepeak", taken = true).handleLine)
        assertEquals(AppText.named("create_club_handle_invalid"), state("-x").handleLine)
        assertNull(state("lonepeak", domain = null).handleLine)
    }
}
