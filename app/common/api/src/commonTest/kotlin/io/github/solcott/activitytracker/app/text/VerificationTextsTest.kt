package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

class VerificationTextsTest {
    // 10:18 PM on Dec 12 in Denver, already Dec 13 in UTC.
    private val evening =
        OutsideVerification(Did("did:plc:verifier"), name = "Local Verifier", createdAt = Instant.parse("2026-12-13T05:18:00Z"))

    @Test
    fun aRowIsDatedByTheDayItWasVerifiedInTheViewersZone() {
        assertEquals(dateOf(VerificationTexts.row(evening, "alice", TimeZone.of("America/Denver"))), DateText.date(2026, 12, 12))
        assertEquals(dateOf(VerificationTexts.row(evening, "alice", TimeZone.UTC)), DateText.date(2026, 12, 13))
    }

    private fun dateOf(row: AppText): AppText = (row as AppText.Named).args[2]
}
