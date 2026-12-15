package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.week.EnglishStrings
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** How vouches' sentences read in English from `strings.xml`, as a UI resolves them (clubs/delegated-verification). */
class VouchWordingTest {
    private fun AppText.read(): String = resolve(EnglishStrings)

    private val nica = VouchScope(Did("did:plc:nica"), rootName = "NICA", kinds = listOf(OrganizationKind.LEAGUE))

    @Test
    fun aScopesKindsReadAsAListInASentence() {
        assertEquals("You verify leagues.", VouchTexts.scope(nica, own = true).read())
        assertEquals(
            "You verify leagues and teams in Utah.",
            VouchTexts.scope(nica.copy(kinds = listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM), regionName = "Utah"), own = true)
                .read(),
        )
        assertEquals(
            "NICA lets you verify leagues, teams and race organizers.",
            VouchTexts.scope(
                    nica.copy(kinds = listOf(OrganizationKind.LEAGUE, OrganizationKind.TEAM, OrganizationKind.RACE_ORGANIZER)),
                    own = false,
                )
                .read(),
        )
    }

    @Test
    fun aPausedVouchNamesTheKindItWasGivenFor() {
        val paused =
            PausedVerification(
                Did("did:plc:nica"),
                name = "NICA",
                createdAt = Instant.fromEpochSeconds(0),
                verifiedHandle = Handle("pcmtb.org"),
                verifiedName = "Park City Composite",
                source = VerificationSource.VOUCH,
                verifiedKind = OrganizationKind.TEAM,
            )
        assertEquals(
            "NICA verified you as “Park City Composite” (@pcmtb.org · Team). It shows again when your name, handle and kind match, " +
                "or when NICA verifies you again.",
            VerificationTexts.pausedBody(paused).read(),
        )
    }
}
