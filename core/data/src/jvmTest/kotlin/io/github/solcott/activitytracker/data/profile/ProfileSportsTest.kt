package io.github.solcott.activitytracker.data.profile

import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileSportsTest {
    @Test
    fun cleanKeepsTokensTheLexiconAllowsCountingBytes() {
        // 40 characters but 80 UTF-8 bytes: over the lexicon's 64, which counts bytes, as the AppView does.
        val tooManyBytes = "é".repeat(40)
        assertEquals(listOf("run", "ride"), ProfileSports.clean(listOf("run", " ride ", "", "run", "x".repeat(65), tooManyBytes)))
        assertEquals(ProfileSports.MAX, ProfileSports.clean((1..20).map { "s$it" }).size)
    }
}
