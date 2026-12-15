package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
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

    @Test
    fun aPausedVouchSaysItAlsoWaitsOnTheKindItWasGivenFor() {
        val outside =
            PausedVerification(
                Did("did:plc:bsky"),
                name = "Bluesky",
                createdAt = Instant.fromEpochSeconds(0),
                verifiedHandle = Handle("maya.test"),
                verifiedName = "Maya",
            )
        assertEquals(
            AppText.named("verification_paused_body", AppText.written("Bluesky"), AppText.written("Maya"), AppText.written("maya.test")),
            VerificationTexts.pausedBody(outside),
        )
        val vouch =
            outside.copy(
                name = "NICA",
                verifiedName = "Park City Composite",
                verifiedHandle = Handle("pcmtb.org"),
                source = VerificationSource.VOUCH,
                verifiedKind = OrganizationKind.TEAM,
            )
        assertEquals(
            AppText.named(
                "verification_paused_body_vouch",
                AppText.written("NICA"),
                AppText.written("Park City Composite"),
                AppText.written("pcmtb.org"),
                OrganizationTexts.kind(OrganizationKind.TEAM),
            ),
            VerificationTexts.pausedBody(vouch),
        )
    }

    private fun dateOf(row: AppText): AppText = (row as AppText.Named).args[2]
}
