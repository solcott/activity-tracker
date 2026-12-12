package io.github.solcott.activitytracker.appview.identity

import io.github.solcott.activitytracker.appview.db.NameReservationOwners
import io.github.solcott.activitytracker.appview.db.NameReservationVariants
import io.github.solcott.activitytracker.appview.db.NameReservations
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Operators' changes to trusted outside verifiers and name reservations (admin/account-tools). It checks no roles: the admin site's
 * operator actions call it and audit each call. Every reservation change drops this process's copy of the reservations, so views follow at
 * once here and within [ReservedNames.REFRESH] in other processes.
 */
@Suppress("TooManyFunctions") // One per operator action on verifiers and reservations, each audited by the admin site.
class IdentityOperations(
    private val db: Database,
    /** Queues a reindex of a verifier's `app.bsky.graph.verification` records, so its earlier ones count once it's trusted. */
    private val reindexVerifications: suspend (verifier: Did, requestedBy: Did) -> Unit = { _, _ -> },
    private val clock: Clock = Clock.System,
) {
    /** Trusts [did] as an outside verifier shown as [name], last in the order; false when it already is. */
    suspend fun trustVerifier(did: Did, name: String, by: Did): Boolean {
        val added = db.tx {
            if (!TrustedVerifiers.select(TrustedVerifiers.did).where { TrustedVerifiers.did eq did.value }.empty()) return@tx false
            val last = TrustedVerifiers.select(TrustedVerifiers.position.max()).singleOrNull()?.get(TrustedVerifiers.position.max())
            TrustedVerifiers.insert {
                it[TrustedVerifiers.did] = did.value
                it[shownName] = name.trim().take(MAX_NAME)
                it[position] = (last ?: -1) + 1
                it[addedBy] = by.value
                it[addedAt] = clock.now().toEpochMilliseconds()
            }
            true
        }
        if (added) reindexVerifications(did, by)
        return added
    }

    /** Sets the name shown for trusted verifier [did]; false when it isn't trusted. */
    suspend fun renameVerifier(did: Did, name: String): Boolean = db.tx {
        TrustedVerifiers.update({ TrustedVerifiers.did eq did.value }) { it[shownName] = name.trim().take(MAX_NAME) } > 0
    }

    /** Moves trusted verifier [did] one place earlier ([up]) or later in the order; false when it can't move. */
    suspend fun moveVerifier(did: Did, up: Boolean): Boolean = db.tx {
        val order =
            TrustedVerifiers.select(TrustedVerifiers.did).orderBy(TrustedVerifiers.position to SortOrder.ASC).map {
                it[TrustedVerifiers.did]
            }
        val at = order.indexOf(did.value)
        val to = if (up) at - 1 else at + 1
        if (at < 0 || to !in order.indices) return@tx false
        val moved = order.toMutableList().apply { add(to, removeAt(at)) }
        moved.forEachIndexed { index, verifier -> TrustedVerifiers.update({ TrustedVerifiers.did eq verifier }) { it[position] = index } }
        true
    }

    /** Stops trusting [did] and drops every verification of its; returns how many were dropped, or null when it wasn't trusted. */
    suspend fun untrustVerifier(did: Did): Int? = db.tx {
        if (TrustedVerifiers.deleteWhere { TrustedVerifiers.did eq did.value } == 0) return@tx null
        OutsideVerifications.deleteWhere { verifierDid eq did.value }
    }

    /** Reserves [name] with [variants], [owners] and [notes]; returns its id. */
    suspend fun reserve(name: String, variants: List<String>, owners: List<ReservationOwner>, notes: String?, by: Did): Long = changing {
        val now = clock.now().toEpochMilliseconds()
        val id =
            NameReservations.insert {
                    it[NameReservations.name] = name.trim().take(MAX_NAME)
                    it[NameReservations.notes] = notes?.trim()?.takeIf(String::isNotEmpty)?.take(MAX_NOTES)
                    it[createdBy] = by.value
                    it[createdAt] = now
                    it[updatedBy] = by.value
                    it[updatedAt] = now
                }[NameReservations.id]
        variants.forEach { addVariantIn(id, it) }
        owners.forEach { addOwnerIn(id, it) }
        id
    }

    /** Renames reservation [id] and replaces its notes; false when there is none. */
    suspend fun edit(id: Long, name: String, notes: String?, by: Did): Boolean = changing {
        NameReservations.update({ NameReservations.id eq id }) {
            it[NameReservations.name] = name.trim().take(MAX_NAME)
            it[NameReservations.notes] = notes?.trim()?.takeIf(String::isNotEmpty)?.take(MAX_NOTES)
            stamp(it, by)
        } > 0
    }

    /** Removes reservation [id] with its variants and owners; false when there is none. */
    suspend fun unreserve(id: Long): Boolean = changing {
        NameReservationVariants.deleteWhere { reservationId eq id }
        NameReservationOwners.deleteWhere { reservationId eq id }
        NameReservations.deleteWhere { NameReservations.id eq id } > 0
    }

    suspend fun addVariant(id: Long, name: String, by: Did): Boolean = changing {
        exists(id) && addVariantIn(id, name).also { touch(id, by) }
    }

    suspend fun removeVariant(id: Long, name: String, by: Did): Boolean = changing {
        (NameReservationVariants.deleteWhere { (reservationId eq id) and (NameReservationVariants.name eq name) } > 0).also {
            if (it) touch(id, by)
        }
    }

    suspend fun addOwner(id: Long, owner: ReservationOwner, by: Did): Boolean = changing {
        exists(id) && addOwnerIn(id, owner).also { touch(id, by) }
    }

    suspend fun removeOwner(id: Long, owner: ReservationOwner, by: Did): Boolean = changing {
        (NameReservationOwners.deleteWhere {
                (reservationId eq id) and (kind eq owner.kind) and (NameReservationOwners.owner eq owner.value)
            } > 0)
            .also { if (it) touch(id, by) }
    }

    private suspend fun <T> changing(body: JdbcTransaction.() -> T): T = db.tx { body() }.also { ReservedNames.invalidate(db) }

    private fun JdbcTransaction.exists(id: Long) = !NameReservations.select(NameReservations.id).where { NameReservations.id eq id }.empty()

    private fun JdbcTransaction.addVariantIn(id: Long, name: String): Boolean {
        val written = name.trim().take(MAX_NAME).takeIf(String::isNotEmpty) ?: return false
        return NameReservationVariants.insertIgnore {
                it[reservationId] = id
                it[NameReservationVariants.name] = written
            }
            .insertedCount > 0
    }

    private fun JdbcTransaction.addOwnerIn(id: Long, owner: ReservationOwner): Boolean =
        NameReservationOwners.insertIgnore {
                it[reservationId] = id
                it[kind] = owner.kind
                it[NameReservationOwners.owner] = owner.value
            }
            .insertedCount > 0

    private fun JdbcTransaction.touch(id: Long, by: Did) {
        NameReservations.update({ NameReservations.id eq id }) { stamp(it, by) }
    }

    private fun stamp(row: org.jetbrains.exposed.v1.core.statements.UpdateBuilder<*>, by: Did) {
        row[NameReservations.updatedBy] = by.value
        row[NameReservations.updatedAt] = clock.now().toEpochMilliseconds()
    }

    /** Every reservation, by name. */
    suspend fun reservations(): List<Reservation> = db.tx {
        ReservedNames.run { loadReservedNames() }.reservations.sortedBy { it.name.lowercase() }
    }

    /** Trusted verifiers in the operator's order. */
    suspend fun verifiers(): List<TrustedVerifier> = db.tx {
        TrustedVerifiers.selectAll().orderBy(TrustedVerifiers.position to SortOrder.ASC).map {
            TrustedVerifier(
                Did(it[TrustedVerifiers.did]),
                it[TrustedVerifiers.shownName],
                it[TrustedVerifiers.addedBy],
                it[TrustedVerifiers.addedAt],
            )
        }
    }

    companion object {
        const val MAX_NAME = 640
        const val MAX_NOTES = 2000

        /** The one collection a trusted verifier's reindex reads. */
        val VERIFICATION_COLLECTIONS = setOf(Nsid.BSKY_GRAPH_VERIFICATION)
    }
}

/** A trusted outside verifier as operators list it. */
data class TrustedVerifier(val did: Did, val name: String, val addedBy: String, val addedAt: Long)

/** A reservation's owner: a DID, or a domain whose subdomains count too. */
data class ReservationOwner(val kind: String, val value: String) {
    companion object {
        /** [text] as an owner: a DID as is, else a domain, lower case with no leading `@` or dot; null when it's neither. */
        fun parse(text: String): ReservationOwner? {
            val trimmed = text.trim().removePrefix("@").removePrefix(".").lowercase()
            return when {
                trimmed.startsWith("did:") -> ReservationOwner(NameReservationOwners.KIND_DID, text.trim())
                DOMAIN.matches(trimmed) -> ReservationOwner(NameReservationOwners.KIND_DOMAIN, trimmed)
                else -> null
            }
        }

        private val DOMAIN = Regex("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)+$")
    }
}
