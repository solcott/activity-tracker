package io.github.solcott.activitytracker.app.fixtures

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import kotlin.time.Instant

/** Outside verifications for samples (identity/outside-verifications): Bluesky's, on a fixed date. */
object VerificationFakes {
    val BLUESKY = Did("did:plc:z72i7hdynmk6r22z27h6tvur")

    /** Bluesky's counted verification, made Apr 21, 2026. */
    val bluesky: OutsideVerification = OutsideVerification(BLUESKY, name = "Bluesky", createdAt = Instant.parse("2026-04-21T15:00:00Z"))

    /** Bluesky's verification of [name] under [handle], paused since the account changed one of them. */
    fun paused(name: String, handle: String): PausedVerification =
        PausedVerification(
            BLUESKY,
            name = "Bluesky",
            createdAt = Instant.parse("2026-04-21T15:00:00Z"),
            verifiedHandle = Handle(handle),
            verifiedName = name,
        )
}
