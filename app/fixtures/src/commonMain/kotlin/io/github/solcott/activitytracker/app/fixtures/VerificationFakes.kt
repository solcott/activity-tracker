package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchVia
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf

/** Outside verifications for samples (identity/outside-verifications): Bluesky's, on a fixed date. */
object VerificationFakes {
    val BLUESKY = Did("did:plc:z72i7hdynmk6r22z27h6tvur")

    /** Bluesky's counted verification, made Apr 21, 2026. */
    val bluesky: OutsideVerification = OutsideVerification(BLUESKY, name = "Bluesky", createdAt = Instant.parse("2026-04-21T15:00:00Z"))

    /** NICA's vouch for a team its delegate, the Utah League (a club), wrote (clubs/delegated-verification). */
    val delegatedVouch: OutsideVerification =
        OutsideVerification(
            Did("did:plc:nica"),
            name = "NICA",
            createdAt = Instant.parse("2026-05-02T15:00:00Z"),
            source = VerificationSource.VOUCH,
            relation = VouchRelation.TEAM,
            via = VouchVia(Did("did:plc:utahleague"), handle = Handle("utahmtb.org"), displayName = "Utah League"),
            writerIsClub = true,
        )

    /** The Utah League's vouch for Park City Composite, paused since the team was renamed from "Park City MTB". */
    val pausedVouch: PausedVerification =
        PausedVerification(
            Did("did:plc:utahleague"),
            name = "Utah League",
            createdAt = Instant.parse("2026-05-02T15:00:00Z"),
            verifiedHandle = Handle("pcmtb.org"),
            verifiedName = "Park City MTB",
            source = VerificationSource.VOUCH,
        )

    /** Bluesky's verification of [name] under [handle], paused since the account changed one of them. */
    fun paused(name: String, handle: String): PausedVerification =
        PausedVerification(
            BLUESKY,
            name = "Bluesky",
            createdAt = Instant.parse("2026-04-21T15:00:00Z"),
            verifiedHandle = Handle(handle),
            verifiedName = name,
        )

    /**
     * The marks each identity sheet draws, by sheet: Bluesky's verification, a delegated vouch, the owner's paused one (given as "Maya
     * Lindqvist", maya.bsky.social), a withheld name and a marked handle. The screenshot and snapshot suites draw the sheets from these.
     */
    val sheets: Map<String, IdentityMarks>
        get() =
            mapOf(
                "verified" to IdentityMarks(verifiedBy = persistentListOf(bluesky)),
                "vouched" to IdentityMarks(verifiedBy = persistentListOf(delegatedVouch)),
                "paused" to IdentityMarks(paused = persistentListOf(paused("Maya Lindqvist", "maya.bsky.social"))),
                "reservedName" to IdentityMarks(nameReserved = NameReservedKind.Name),
                "reservedHandle" to IdentityMarks(nameReserved = NameReservedKind.Handle),
            )
}
