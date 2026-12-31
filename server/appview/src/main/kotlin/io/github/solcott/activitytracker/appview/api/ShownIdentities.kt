package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.OutsideVerifications
import io.github.solcott.activitytracker.appview.db.TrustedVerifiers
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.identity.NameHolder
import io.github.solcott.activitytracker.appview.identity.Reservation
import io.github.solcott.activitytracker.appview.identity.ReservedNames
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.segments.linksOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import java.text.Normalizer
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// How an account's or club's name shows (identity/reserved-names) and which outside verifications count for it
// (identity/outside-verifications). All of it is public or operator data, the same for every viewer but `paused`, which a view serves to
// the subject alone.

/** `nameReserved`'s values. */
internal object NameReserved {
    const val NAME = "name"
    const val HANDLE = "handle"
}

/** What a view shows of an account or club named [IdentityOf.name]. */
internal data class ShownIdentity(
    /** The name to show: null while a reserved name it doesn't own is withheld, and when it has none. */
    val name: String?,
    /** [NameReserved.NAME], [NameReserved.HANDLE], or null. */
    val nameReserved: String?,
    /** The reservation behind [nameReserved], for the admin site. */
    val reservation: Reservation?,
    /** Its counted outside verifications in the operator's order, or null when none counts. */
    val verifiedBy: List<OutsideVerification>?,
    /** Those that would count but for a changed name or handle; serve them only to the subject. Null when none is. */
    val paused: List<PausedVerification>?,
) {
    /** [paused] for [viewer] when they are the subject ([subject]), else null. */
    fun pausedFor(subject: String, viewer: Did?): List<PausedVerification>? = paused?.takeIf { viewer?.value == subject }
}

/** An account or club as a view names it: its DID, its verified handle and its name as written. */
internal data class IdentityOf(val did: String, val handle: String, val name: String?, val club: Boolean = false)

/** What each of [subjects] shows ([ShownIdentity]), keyed by DID, read in a few batched queries. */
internal fun JdbcTransaction.shownIdentities(subjects: Collection<IdentityOf>): Map<String, ShownIdentity> {
    if (subjects.isEmpty()) return emptyMap()
    val reserved = reservedNames()
    // Vouches (clubs/delegated-verification) first: a verifier's vouch can make its subject a reservation's owner.
    val judged = vouchGraphAbout(subjects.map { it.did })?.let { judgeVouches(it, reserved) }
    val holders = nameHolders(subjects, reserved, judged?.vouchedRoots.orEmpty())
    val verifications = verificationsOf(subjects.map { it.did })
    val vouches = judged?.verdicts.orEmpty().groupBy { it.vouch.subject }
    return subjects.associate { subject ->
        val holder = holders.getValue(subject.did)
        val withheld = reserved.withheld(subject.name, holder)
        val handleMark = if (withheld == null) reserved.brandLikeHandle(holder) else null
        val shownName = if (withheld == null) subject.name else null
        // Per verifier, in the operator's order: any of its records that still describes the subject counts, else its newest is paused.
        val byVerifier = verifications[subject.did].orEmpty().groupBy { it.verifier }.values
        val counted = byVerifier.mapNotNull { records -> records.firstOrNull { it.counts(subject.handle, shownName) } }
        val paused = byVerifier.filter { records -> records.none { it.counts(subject.handle, shownName) } }.map { it.first() }
        // A name hidden from the reader (a club's) shows no vouch: a counted one would confirm the name its public record holds.
        val subjectVouches = if (shownName == null) emptyList() else vouches[subject.did].orEmpty()
        val vouchesPaused = vouches[subject.did].orEmpty().filter { it.paused }
        subject.did to
            ShownIdentity(
                name = shownName,
                nameReserved = if (withheld != null) NameReserved.NAME else handleMark?.let { NameReserved.HANDLE },
                reservation = withheld ?: handleMark,
                verifiedBy =
                    (counted.map { it.ordered() to it.view() } +
                            subjectVouches.filter { it.counted }.map { it.ordered() to it.view(checkNotNull(judged)) })
                        .sortedWith(compareBy({ it.first.position }, { it.first.at }))
                        .map { it.second }
                        .ifEmpty { null },
                paused =
                    (paused.map { it.ordered() to it.pausedView() } +
                            vouchesPaused.map { it.ordered() to it.pausedView(checkNotNull(judged)) })
                        .sortedWith(compareBy({ it.first.position }, { it.first.at }))
                        .map { it.second }
                        .ifEmpty { null },
            )
    }
}

/** Where a verification sorts among a subject's: its root's place in the operator's order, then outside, own vouch, delegated by date. */
private fun StoredVerification.ordered(): ShownOrder = ShownOrder(position, Long.MIN_VALUE)

/** [shownIdentities] of one subject. */
internal fun JdbcTransaction.shownIdentity(subject: IdentityOf): ShownIdentity = shownIdentities(listOf(subject)).getValue(subject.did)

/**
 * Each subject as reservations judge it: a club with the organization account it counts as staff of, only when a reservation could matter
 * (some reservation exists), so a page of rows with none costs no extra query.
 */
internal fun JdbcTransaction.nameHolders(
    subjects: Collection<IdentityOf>,
    reserved: ReservedNames,
    vouchedRoots: Map<String, Set<String>> = emptyMap(),
): Map<String, NameHolder> {
    val clubs = subjects.filter { it.club }.map { it.did }
    val staffOf =
        if (reserved.reservations.isEmpty() || clubs.isEmpty()) emptyMap() else linksOf(clubs = clubs).associate { it.club to it.org }
    val orgHandles =
        staffOf.values
            .distinct()
            .inChunks { chunk ->
                Actors.select(Actors.did, Actors.handle).where { Actors.did inList chunk }.map { it[Actors.did] to it[Actors.handle] }
            }
            .toMap()
    return subjects.associate { subject ->
        val org = staffOf[subject.did]?.let { NameHolder(it, orgHandles[it] ?: Handle.INVALID.value) }
        subject.did to NameHolder(subject.did, subject.handle, staffOf = org, vouchedBy = vouchedRoots[subject.did].orEmpty())
    }
}

/** A trusted verifier's verification of a subject, as stored. */
private data class StoredVerification(
    val verifier: String,
    /** Its verifier's place in the operator's order. */
    val position: Int,
    val verifierName: String,
    val handle: String,
    val displayName: String,
    val createdAt: Long,
) {
    /**
     * Whether it counts for a subject whose verified handle is [handle] and whose shown name is [shownName]: the handles equal lowercased
     * (`handle.invalid` never matches) and the names exactly after NFC. A withheld name is never shown, so never matches.
     */
    fun counts(handle: String, shownName: String?): Boolean = describes(this.handle, displayName, handle, shownName)

    fun view() = OutsideVerification(Did(verifier), name = verifierName, createdAt = Instant.fromEpochMilliseconds(createdAt))

    fun pausedView() =
        PausedVerification(
            Did(verifier),
            name = verifierName,
            createdAt = Instant.fromEpochMilliseconds(createdAt),
            verifiedHandle = Handle(handle),
            verifiedName = displayName,
        )
}

/** [text] in Unicode NFC, as names are compared by verifications and vouches. */
internal fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

/**
 * Whether a verification of [recordHandle] and [recordName] describes a subject whose verified handle is [handle] and whose name is [name]:
 * the handles equal lowercased (`handle.invalid` never matches) and the names exactly after NFC. Views pass the name shown, so a withheld
 * name never matches; the admin site passes the name as written to find suggested owners.
 */
internal fun describes(recordHandle: String, recordName: String, handle: String, name: String?): Boolean =
    handle != Handle.INVALID.value && recordHandle.lowercase() == handle.lowercase() && name != null && nfc(recordName) == nfc(name)

/** The trusted verifiers' verifications of each of [dids], in the operator's order, each verifier's newest first. */
private fun JdbcTransaction.verificationsOf(dids: Collection<String>): Map<String, List<StoredVerification>> =
    dids
        .distinct()
        .inChunks { chunk ->
            OutsideVerifications.join(TrustedVerifiers, JoinType.INNER, OutsideVerifications.verifierDid, TrustedVerifiers.did)
                .select(
                    OutsideVerifications.subjectDid,
                    OutsideVerifications.verifierDid,
                    OutsideVerifications.handle,
                    OutsideVerifications.displayName,
                    OutsideVerifications.createdAt,
                    TrustedVerifiers.shownName,
                    TrustedVerifiers.position,
                )
                // A verifier trusted for vouches alone counts none of its Bluesky verifications (clubs/delegated-verification).
                .where { (OutsideVerifications.subjectDid inList chunk) and (TrustedVerifiers.countsOutside eq true) }
                .orderBy(TrustedVerifiers.position to SortOrder.ASC, OutsideVerifications.createdAt to SortOrder.DESC)
                .map {
                    it[OutsideVerifications.subjectDid] to
                        StoredVerification(
                            verifier = it[OutsideVerifications.verifierDid],
                            position = it[TrustedVerifiers.position],
                            verifierName = it[TrustedVerifiers.shownName],
                            handle = it[OutsideVerifications.handle],
                            displayName = it[OutsideVerifications.displayName],
                            createdAt = it[OutsideVerifications.createdAt],
                        )
                }
        }
        .groupBy({ it.first }, { it.second })

/**
 * A club row as [IdentityOf] names it: its name as written, or none when the reader may not see it ([seen] false), so neither a
 * verification nor a reservation tells them anything of a name hidden from them.
 */
internal fun clubIdentityOf(row: org.jetbrains.exposed.v1.core.ResultRow, seen: Boolean = true) =
    IdentityOf(row[Clubs.did], row[Clubs.handle], row[Clubs.displayName]?.takeIf { seen }, club = true)

/** Each of [clubs]' name as shown to a reader who may see it: its name, or its handle when it has none or its name is withheld. */
internal fun JdbcTransaction.clubNamesShown(clubs: Collection<IdentityOf>): Map<String, String> {
    val shown = shownIdentities(clubs)
    return clubs.associate { it.did to (shown[it.did]?.name ?: it.handle) }
}

/**
 * Whether search may list an account or club with [handle], [did] and [name] (its shown name, null while withheld) for [query], both
 * already [fold]ed alike: by its DID or its whole handle, by its shown name, or by its handle, less the first label while that label is
 * reserved for someone else ([nameReserved] `handle`), so a withheld name or a brand-like handle never finds it (identity/reserved-names).
 */
@Suppress("LongParameterList") // What search matched on, and how it folds text.
internal fun findableBy(
    query: String,
    did: String,
    handle: String,
    name: String?,
    nameReserved: String?,
    fold: (String) -> String,
): Boolean {
    val q = fold(query)
    if (q.isEmpty()) return false
    val hasHandle = handle != Handle.INVALID.value
    val searchedHandle = if (nameReserved == NameReserved.HANDLE) handle.substringAfter('.', "") else handle
    return did == query ||
        (hasHandle && fold(handle) == q) ||
        (name != null && fold(name).contains(q)) ||
        (hasHandle && fold(searchedHandle).contains(q))
}

/**
 * The first [limit] of [dids], the accounts a prefix search for [q] read, that it may list ([findableBy]), in their order. Give it more
 * than [limit]: a reserved name or handle label is told only here, after the query (identity/reserved-names).
 */
internal fun JdbcTransaction.findableProfiles(dids: List<String>, q: String, limit: Int, avatars: AvatarUrls): List<ProfileViewBasic> {
    val profiles = basicProfiles(dids, avatars)
    return dids
        .mapNotNull { profiles[it] }
        .filter { findableBy(q, it.did.value, it.handle.value, it.displayName, it.nameReserved, String::lowercase) }
        .take(limit)
}
