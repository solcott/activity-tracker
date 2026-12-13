package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.api.IdentityOf
import io.github.solcott.activitytracker.appview.api.ShownIdentity
import io.github.solcott.activitytracker.appview.api.describes
import io.github.solcott.activitytracker.appview.api.shownIdentities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.NameHolder
import io.github.solcott.activitytracker.appview.identity.Reservation
import io.github.solcott.activitytracker.appview.identity.ReservedNames
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// What the admin site reads about outside verifications and reserved names (admin/account-tools): public names and handles, operator data,
// identifiers and counts. Nothing here is private: verifications are public repo records, names are public profiles' and clubs' own.

/** A trusted verifier as its page lists it: [counted] of its [stored] verifications count for their subjects now. */
internal data class VerifierRow(
    val did: String,
    val handle: String?,
    val name: String,
    val stored: Int,
    val counted: Int,
    val addedBy: String,
    val addedAt: Long,
)

/** An account or club a reservation withholds a name from, or marks the handle of ([nameReserved]). */
internal data class WithheldRow(val did: String, val handle: String, val name: String?, val club: Boolean, val nameReserved: String)

/** An account or club a trusted verifier verified under a reservation's name, which doesn't own it: a suggested owner. */
internal data class SuggestedOwner(val did: String, val handle: String, val verifier: String, val createdAt: Long)

/** What an account's admin page shows of its name: counted and paused verifications, and the reservation withholding it, if any. */
internal data class AccountIdentity(val shown: ShownIdentity, val name: String?)

/** Organization evidence on the Stewards page: its name as written, and its counted verifications. */
data class OrgEvidence(val name: String?, val verifiedBy: List<OrgVerification>)

/**
 * One counted verification of an organization: its verifier's name and when it verified, in epoch milliseconds, and for a vouch
 * (clubs/delegated-verification) its relation and the delegate that wrote it, by handle, if any.
 */
data class OrgVerification(
    val verifier: String,
    val createdAt: Long,
    val vouch: Boolean = false,
    val relation: String? = null,
    val via: String? = null,
)

internal object IdentityAdminQueries {
    /** How many accounts and clubs a reservation's page lists as withheld, and suggests as owners, at most. */
    const val LISTED = 200

    /** The trusted verifiers in the operator's order, each with its stored and counted verifications. */
    suspend fun verifiers(db: Database): List<VerifierRow> = db.tx {
        val rows =
            TrustedVerifiers.join(Actors, JoinType.LEFT, TrustedVerifiers.did, Actors.did)
                .select(TrustedVerifiers.did, TrustedVerifiers.shownName, TrustedVerifiers.addedBy, TrustedVerifiers.addedAt, Actors.handle)
                .orderBy(TrustedVerifiers.position to SortOrder.ASC)
                .toList()
        val stored =
            OutsideVerifications.select(OutsideVerifications.verifierDid, OutsideVerifications.subjectDid).map {
                it[OutsideVerifications.verifierDid] to it[OutsideVerifications.subjectDid]
            }
        val shown = shownIdentities(identitiesOf(stored.map { it.second }.distinct()))
        val counted =
            shown.values
                .flatMap { identity ->
                    identity.verifiedBy.orEmpty().filter { it.source != VerificationSource.VOUCH }.map { it.verifier.value }
                }
                .groupingBy { it }
                .eachCount()
        val storedBy = stored.groupingBy { it.first }.eachCount()
        rows.map {
            val did = it[TrustedVerifiers.did]
            VerifierRow(
                did = did,
                handle = it.getOrNull(Actors.handle)?.takeUnless { h -> h == Handle.INVALID.value },
                name = it[TrustedVerifiers.shownName],
                stored = storedBy[did] ?: 0,
                counted = counted[did] ?: 0,
                addedBy = it[TrustedVerifiers.addedBy],
                addedAt = it[TrustedVerifiers.addedAt],
            )
        }
    }

    /**
     * The accounts and clubs [reservation] withholds a name from or marks the handle of, at most [LISTED]. It reads every name and handle,
     * since a name's key can't be matched in SQL; an admin page opened one reservation at a time can afford that.
     */
    suspend fun withheld(db: Database, reservation: Reservation): List<WithheldRow> = db.tx {
        val one = ReservedNames(listOf(reservation))
        val candidates = buildList {
            Actors.select(Actors.did, Actors.handle, Actors.displayName).forEach {
                val identity = IdentityOf(it[Actors.did], it[Actors.handle], it[Actors.displayName])
                if (mayMatch(one, identity)) add(identity)
            }
            Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName).forEach {
                val identity = IdentityOf(it[Clubs.did], it[Clubs.handle], it[Clubs.displayName], club = true)
                if (mayMatch(one, identity)) add(identity)
            }
        }
        val shown = shownIdentities(candidates)
        candidates
            .mapNotNull { c ->
                val identity = shown.getValue(c.did)
                if (identity.reservation?.id != reservation.id) return@mapNotNull null
                WithheldRow(c.did, c.handle, c.name, c.club, checkNotNull(identity.nameReserved))
            }
            .sortedBy { it.handle }
            .take(LISTED)
    }

    /**
     * Accounts and clubs a trusted verifier verified under [reservation]'s name (or a variant), whose handle and name as written the
     * verification still describes, that don't own it: the reservation page's suggested owners.
     */
    suspend fun suggestedOwners(db: Database, reservation: Reservation): List<SuggestedOwner> = db.tx {
        val one = ReservedNames(listOf(reservation))
        val records =
            OutsideVerifications.join(TrustedVerifiers, JoinType.INNER, OutsideVerifications.verifierDid, TrustedVerifiers.did)
                .select(
                    OutsideVerifications.subjectDid,
                    OutsideVerifications.handle,
                    OutsideVerifications.displayName,
                    OutsideVerifications.createdAt,
                    TrustedVerifiers.shownName,
                )
                .filter { one.match(it[OutsideVerifications.displayName]) != null }
        val subjects = identitiesOf(records.map { it[OutsideVerifications.subjectDid] }.distinct()).associateBy { it.did }
        records
            .mapNotNull { row ->
                val subject = subjects[row[OutsideVerifications.subjectDid]] ?: return@mapNotNull null
                val describes =
                    describes(row[OutsideVerifications.handle], row[OutsideVerifications.displayName], subject.handle, subject.name)
                if (!describes || one.owns(reservation, NameHolder(subject.did, subject.handle))) return@mapNotNull null
                SuggestedOwner(subject.did, subject.handle, row[TrustedVerifiers.shownName], row[OutsideVerifications.createdAt])
            }
            .distinctBy { it.did }
            .take(LISTED)
    }

    /** What account [did]'s page shows of its name, or null when it was never indexed. */
    suspend fun account(db: Database, did: String): AccountIdentity? = db.tx {
        val subject = identitiesOf(listOf(did)).firstOrNull() ?: return@tx null
        AccountIdentity(shownIdentities(listOf(subject)).getValue(did), subject.name)
    }

    /** Organization [did]'s name as written and its counted verifications (verifier's shown name, when), for the Stewards page. */
    suspend fun organization(db: Database, did: String): OrgEvidence? = db.tx {
        val subject = identitiesOf(listOf(did)).firstOrNull() ?: return@tx null
        val shown = shownIdentities(listOf(subject)).getValue(did)
        OrgEvidence(
            subject.name,
            shown.verifiedBy.orEmpty().map {
                OrgVerification(
                    it.name,
                    it.createdAt.toEpochMilliseconds(),
                    vouch = it.source == VerificationSource.VOUCH,
                    relation = it.relation,
                    via = it.via?.handle?.value,
                )
            },
        )
    }

    /** Whether [identity]'s name or handle's first label matches [one] at all, before ownership is judged. */
    private fun mayMatch(one: ReservedNames, identity: IdentityOf): Boolean =
        one.match(identity.name) != null ||
            (identity.handle != Handle.INVALID.value && one.match(identity.handle.substringBefore('.')) != null)

    /** [dids] as accounts, else as clubs, with their names as written; DIDs indexed as neither are left out. */
    private fun JdbcTransaction.identitiesOf(dids: List<String>): List<IdentityOf> {
        val accounts = dids.inChunks { chunk ->
            Actors.select(Actors.did, Actors.handle, Actors.displayName)
                .where { Actors.did inList chunk }
                .map {
                    IdentityOf(it[Actors.did], it[Actors.handle], it[Actors.displayName])
                }
        }
        val found = accounts.map { it.did }.toSet()
        val clubs =
            dids
                .filterNot { it in found }
                .inChunks { chunk ->
                    Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName)
                        .where { Clubs.did inList chunk }
                        .map {
                            IdentityOf(it[Clubs.did], it[Clubs.handle], it[Clubs.displayName], club = true)
                        }
                }
        return accounts + clubs
    }
}
