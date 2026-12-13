package io.github.solcott.activitytracker.app.identity

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * What a profile, organization or club header shows of who vouches for its name (identity/outside-verifications, identity/reserved-names),
 * from its view: the counted outside verifications, in the operator's order; those paused, which the AppView sends only to the subject (the
 * athlete, or a club's managers); and whether its name is withheld, or its handle marked, by a reservation it doesn't own.
 */
@Immutable
data class IdentityMarks(
    val verifiedBy: ImmutableList<OutsideVerification> = persistentListOf(),
    val paused: ImmutableList<PausedVerification> = persistentListOf(),
    /** Its name is withheld, so it shows as its handle ([NameReservedKind.Name]), or its handle is marked ([NameReservedKind.Handle]). */
    val nameReserved: NameReservedKind? = null,
) {
    /** The "Verified by" chip's verifier: the first counted, in the operator's order; null shows no chip. */
    val verifier: OutsideVerification?
        get() = verifiedBy.firstOrNull()

    /** The paused chip's verification, shown in the verified chip's place only while nothing counts; null shows none. */
    val pausedVerification: PausedVerification?
        get() = paused.firstOrNull()?.takeIf { verifiedBy.isEmpty() }

    /** Whether the header shows any of the three chips. */
    val showsAny: Boolean
        get() = verifier != null || pausedVerification != null || nameReserved != null

    companion object {
        /** The marks of a view's [verifiedBy], [verificationPaused] and [nameReserved] (`name`, `handle`, or another value it ignores). */
        fun of(
            verifiedBy: List<OutsideVerification>?,
            verificationPaused: List<PausedVerification>?,
            nameReserved: String?,
        ): IdentityMarks =
            IdentityMarks(
                verifiedBy.orEmpty().toImmutableList(),
                verificationPaused.orEmpty().toImmutableList(),
                NameReservedKind.of(nameReserved),
            )
    }
}

/** Why a header shows the Name reserved chip: its name is withheld, or its handle looks like a reserved name. */
enum class NameReservedKind {
    Name,
    Handle;

    companion object {
        /** `nameReserved`'s value as a kind; null for none, and for a value this client doesn't know. */
        fun of(value: String?): NameReservedKind? =
            when (value) {
                "name" -> Name
                "handle" -> Handle
                else -> null
            }
    }
}
