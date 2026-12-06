package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A club's name is held to the lexicon's limits as the lexicon counts them. */
class CreateClubStateTest {
    private fun named(name: String) =
        CreateClubState(
            name = textFieldStateOf(name),
            handle = textFieldStateOf(""),
            domain = null,
            about = textFieldStateOf(""),
            placeQuery = textFieldStateOf(""),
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
}
