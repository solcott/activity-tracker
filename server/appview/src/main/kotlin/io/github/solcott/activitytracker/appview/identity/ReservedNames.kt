package io.github.solcott.activitytracker.appview.identity

import io.github.solcott.activitytracker.appview.db.NameReservationOwners
import io.github.solcott.activitytracker.appview.db.NameReservationVariants
import io.github.solcott.activitytracker.appview.db.NameReservations
import io.github.solcott.activitytracker.lexicon.Handle
import java.util.Collections
import java.util.WeakHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

/** A name reservation (identity/reserved-names): its name and variants as written, and its owners. */
data class Reservation(
    val id: Long,
    val name: String,
    val notes: String?,
    val variants: List<String>,
    val ownerDids: Set<String>,
    val ownerDomains: Set<String>,
    /** Trusted verifiers whose counted vouches make their subjects owners (clubs/delegated-verification). */
    val ownerVerifiers: Set<String> = emptySet(),
)

/**
 * Who a name is checked for: an account or club's [did], its verified [handle] (`handle.invalid` when it doesn't verify both ways), for a
 * club, the organization account it counts as staff of ([staffOf], with that account's verified handle), and the trusted verifiers whose
 * vouches would count for it by its name as written ([vouchedBy], clubs/delegated-verification).
 */
data class NameHolder(val did: String, val handle: String, val staffOf: NameHolder? = null, val vouchedBy: Set<String> = emptySet())

/** The reservations as loaded, matching by [NameKey]. */
class ReservedNames(val reservations: List<Reservation>) {
    private val byKey: Map<String, Reservation> = buildMap {
        // The first reservation holding a key keeps it: an operator's later duplicate never steals another's owners.
        for (reservation in reservations.sortedBy { it.id }) {
            for (name in listOf(reservation.name) + reservation.variants) NameKey.of(name)?.let { putIfAbsent(it, reservation) }
        }
    }

    /** The reservation [name] matches as a whole, or null. */
    fun match(name: String?): Reservation? = name?.let(NameKey::of)?.let(byKey::get)

    /** The reservation [name] matches that [holder] doesn't own, or null. */
    fun withheld(name: String?, holder: NameHolder): Reservation? = match(name)?.takeUnless { owns(it, holder) }

    /** The reservation [holder]'s handle's first label matches that it doesn't own, or null. A handle is never withheld, only marked. */
    fun brandLikeHandle(holder: NameHolder): Reservation? {
        if (holder.handle == Handle.INVALID.value) return null
        return withheld(holder.handle.substringBefore('.'), holder)
    }

    /**
     * Whether [holder] owns [reservation]: its DID is listed, its verified handle is a listed domain or a subdomain of one, or it is a club
     * counted as staff of an owner, or a listed verifier vouches for it (directly or through its delegate) under its name as written. An
     * outside verification alone never makes an owner.
     */
    fun owns(reservation: Reservation, holder: NameHolder): Boolean {
        val handle = holder.handle.lowercase()
        val ownsHandle = handle != Handle.INVALID.value && reservation.ownerDomains.any { handle == it || handle.endsWith(".$it") }
        return holder.did in reservation.ownerDids ||
            ownsHandle ||
            holder.vouchedBy.any { it in reservation.ownerVerifiers } ||
            holder.staffOf?.let { owns(reservation, it) } == true
    }

    companion object {
        val NONE = ReservedNames(emptyList())

        /** How long a process keeps its copy before reading the reservations again, so an API process sees an operator's change. */
        val REFRESH: Duration = 30.seconds

        private class Loaded(val names: ReservedNames, val at: Instant)

        private val cache: MutableMap<Database, Loaded> = Collections.synchronizedMap(WeakHashMap())

        /** Reads every reservation with its variants and owners, computing their keys afresh. */
        fun JdbcTransaction.loadReservedNames(): ReservedNames {
            val variants =
                NameReservationVariants.selectAll().groupBy({ it[NameReservationVariants.reservationId] }) {
                    it[NameReservationVariants.name]
                }
            val owners = NameReservationOwners.selectAll().groupBy { it[NameReservationOwners.reservationId] }
            return ReservedNames(
                NameReservations.selectAll().map { row ->
                    val id = row[NameReservations.id]
                    val own = owners[id].orEmpty()
                    Reservation(
                        id = id,
                        name = row[NameReservations.name],
                        notes = row[NameReservations.notes],
                        variants = variants[id].orEmpty().sorted(),
                        ownerDids =
                            own.filter { it[NameReservationOwners.kind] == NameReservationOwners.KIND_DID }
                                .map {
                                    it[NameReservationOwners.owner]
                                }
                                .toSet(),
                        ownerDomains =
                            own.filter { it[NameReservationOwners.kind] == NameReservationOwners.KIND_DOMAIN }
                                .map {
                                    it[NameReservationOwners.owner].lowercase()
                                }
                                .toSet(),
                        ownerVerifiers =
                            own.filter { it[NameReservationOwners.kind] == NameReservationOwners.KIND_VERIFIER }
                                .map { it[NameReservationOwners.owner] }
                                .toSet(),
                    )
                },
            )
        }

        /**
         * This database's reservations: loaded at first use, again after [invalidate] (each admin change) and at most [REFRESH] after the
         * last load, so every process follows an operator's change.
         */
        fun JdbcTransaction.reservedNames(clock: Clock = Clock.System): ReservedNames {
            val now = clock.now()
            cache[db]
                ?.takeIf { now - it.at < REFRESH }
                ?.let {
                    return it.names
                }
            return loadReservedNames().also { cache[db] = Loaded(it, now) }
        }

        /** Drops [db]'s copy, so the next read loads the reservations again. */
        fun invalidate(db: Database) {
            cache.remove(db)
        }
    }
}
