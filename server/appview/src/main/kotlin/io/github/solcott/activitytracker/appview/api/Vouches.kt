package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.VouchMayVouch
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.identity.VouchTrust
import io.github.solcott.activitytracker.appview.identity.VouchTrusts.domains
import io.github.solcott.activitytracker.appview.identity.VouchTrusts.loadedTrusts
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.linksOf
import io.github.solcott.activitytracker.appview.segments.orgIdentitiesOf
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.lexicon.app.VouchedCount
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.pointE7
import java.text.Normalizer
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Whether each vouch counts (clubs/delegated-verification), decided when read, so a handle, name, kind or trust change applies at once.
// Vouches are public records about organizations and trusts are operator data: nothing here is private, and no athlete is ever named.

/** An `actor.vouch` as stored. */
internal data class StoredVouch(
    val author: String,
    val subject: String,
    val handle: String,
    val displayName: String,
    val kind: String,
    val relation: String,
    val createdAt: Long,
    val mayVouch: Set<String>,
)

/**
 * An organization as vouches judge it: its [kind] (null when it isn't one now), its verified [handle], its [name] as written in its profile
 * (a club's as a signed-out reader sees it), its home [location] (a club's own, or an account's counted linked club's) and whether it is a
 * club.
 */
internal data class OrgFacts(
    val did: String,
    val kind: String?,
    val handle: String,
    val name: String?,
    val location: GeoPoint?,
    val isClub: Boolean,
)

/** A vouch's verdict: [status] ([VouchStatus]), the [root] trust it is judged under when there is one, and the delegate that wrote it. */
internal data class VouchVerdict(val vouch: StoredVouch, val status: String, val root: VouchTrust?, val via: String?) {
    val counted: Boolean
        get() = status == VouchStatus.COUNTED

    /** Would count but for a changed handle, name or kind: shown paused to its subject, flagged to its author. */
    val paused: Boolean
        get() = status in PAUSED
}

/** What an organization may vouch for: the [kinds] under [root]'s trust, as that root itself or as its delegate ([delegated]). */
internal data class VouchScopeOf(val root: VouchTrust, val kinds: Set<String>, val delegated: Boolean) {
    /** The kinds it may let a subject vouch for in turn: a root's own, while its trust allows one level. */
    val delegateKinds: Set<String>
        get() = if (!delegated && root.depth >= 1) root.kinds else emptySet()
}

private val PAUSED = setOf(VouchStatus.RENAMED, VouchStatus.HANDLE_CHANGED, VouchStatus.KIND_CHANGED)

/**
 * The vouches to judge ([vouches]), the root vouches for their delegates ([rootVouches]), the vouching trusts and every organization
 * involved, read in a few batched queries. [judge] decides each under the counting rules.
 */
internal class VouchGraph(
    val vouches: List<StoredVouch>,
    private val rootVouches: List<StoredVouch>,
    val trusts: Map<String, VouchTrust>,
    val facts: Map<String, OrgFacts>,
    private val domains: ClubDomains,
) {
    /** Every DID the graph knows an organization for. */
    val dids: Set<String>
        get() = facts.keys

    /** [vouches] judged with names from [nameOf]: the name shown here, or as written when deciding who owns a reservation. */
    fun judge(nameOf: (String) -> String?): List<VouchVerdict> = vouches.map { judge(it, nameOf) }

    /** [rootVouches] judged likewise: the delegations, by delegate. */
    fun judgeDelegations(nameOf: (String) -> String?): List<VouchVerdict> = rootVouches.map { judge(it, nameOf) }

    /**
     * What [did] may vouch for now: as a root, its trust's kinds and region (and the kinds it may delegate with one level); as a delegate,
     * under the first root in the operator's order whose counted vouch lets it, the kinds both allow. Null when neither.
     */
    fun scopeOf(did: String, nameOf: (String) -> String?): VouchScopeOf? {
        trusts[did]?.let { trust ->
            return if (rootStands(did) && trust.kinds.isNotEmpty()) VouchScopeOf(trust, trust.kinds, delegated = false) else null
        }
        return grantsTo(did, nameOf)
            .map { (grant, trust) -> VouchScopeOf(trust, grant.mayVouch intersect trust.kinds, delegated = true) }
            .firstOrNull { it.kinds.isNotEmpty() }
    }

    /**
     * The counted root vouches that let [delegate] vouch, each with its root's trust, in the operator's order. Only a trust with a level to
     * give (`depth`) delegates, so no chain goes past one delegate.
     */
    private fun grantsTo(delegate: String, nameOf: (String) -> String?): List<Pair<StoredVouch, VouchTrust>> =
        rootVouches
            .filter { it.subject == delegate }
            .mapNotNull { grant -> trusts[grant.author]?.takeIf { it.depth >= 1 }?.let { grant to it } }
            .filter { (grant, _) -> judge(grant, nameOf).counted }
            .sortedBy { (_, trust) -> trust.position }

    /** Whether [did] may stand as a root: an organization whose handle is a domain of its own that verifies both ways. */
    fun rootStands(did: String): Boolean = facts[did]?.let { it.kind != null && domains.of(it.handle) != null } == true

    private fun judge(vouch: StoredVouch, nameOf: (String) -> String?): VouchVerdict {
        val subject = facts[vouch.subject]?.takeIf { it.kind != null }
        val trust = trusts[vouch.author]
        return when {
            subject == null -> VouchVerdict(vouch, VouchStatus.NOT_ORGANIZATION, trust, via = null)
            trust != null && !rootStands(trust.did) -> VouchVerdict(vouch, VouchStatus.VERIFIER_NOT_TRUSTED, trust, via = null)
            trust != null -> VouchVerdict(vouch, scoped(vouch, subject, trust) ?: described(vouch, subject, nameOf), trust, via = null)
            else -> delegated(vouch, subject, nameOf)
        }
    }

    /**
     * [vouch] by a delegate: under the first root (in the operator's order) whose counted vouch for the delegate lets it vouch, its best
     * verdict there (counted, then paused, then any). A delegate's own `mayVouch` never counts, and no chain goes past one delegate.
     */
    private fun delegated(vouch: StoredVouch, subject: OrgFacts, nameOf: (String) -> String?): VouchVerdict {
        val verdicts =
            grantsTo(vouch.author, nameOf).map { (grant, trust) ->
                val status =
                    when {
                        vouch.kind !in grant.mayVouch || vouch.kind !in trust.kinds -> VouchStatus.OUT_OF_SCOPE
                        !trust.admits(subject.location) -> VouchStatus.OUTSIDE_REGION
                        else -> described(vouch, subject, nameOf)
                    }
                VouchVerdict(vouch, status, trust, via = vouch.author)
            }
        return verdicts.firstOrNull { it.counted }
            ?: verdicts.firstOrNull { it.paused }
            ?: verdicts.firstOrNull()
            ?: VouchVerdict(vouch, VouchStatus.VERIFIER_NOT_TRUSTED, root = null, via = null)
    }

    /** Why [trust] doesn't cover [vouch] of [subject], or null when it does. */
    private fun scoped(vouch: StoredVouch, subject: OrgFacts, trust: VouchTrust): String? =
        when {
            vouch.kind !in trust.kinds -> VouchStatus.OUT_OF_SCOPE
            !trust.admits(subject.location) -> VouchStatus.OUTSIDE_REGION
            else -> null
        }

    /** Whether [vouch] still describes [subject]: counted, or what changed. A name [nameOf] withholds never matches. */
    private fun described(vouch: StoredVouch, subject: OrgFacts, nameOf: (String) -> String?): String {
        val name = nameOf(subject.did)
        return when {
            subject.handle == Handle.INVALID.value || vouch.handle.lowercase() != subject.handle.lowercase() -> VouchStatus.HANDLE_CHANGED
            name == null || nfc(vouch.displayName) != nfc(name) -> VouchStatus.RENAMED
            vouch.kind != subject.kind -> VouchStatus.KIND_CHANGED
            else -> VouchStatus.COUNTED
        }
    }
}

private fun nfc(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)

/**
 * The graph for the vouches about [subjects], or null when no trusted verifier's vouches count (so a view pays nothing), unless [always]
 * (the admin site, which shows each vouch's status even then).
 */
internal fun JdbcTransaction.vouchGraphAbout(subjects: Collection<String>, always: Boolean = false): VouchGraph? {
    val trusts = loadedTrusts()
    if ((trusts.isEmpty() && !always) || subjects.isEmpty()) return null
    return vouchGraph(trusts, storedVouches(subjects = subjects.distinct()))
}

/**
 * The graph for the vouches [authors] wrote, with the root vouches that may make them delegates, or null when no trusted verifier's vouches
 * count, unless [always] (an author's own list, which shows each vouch's status even then).
 */
internal fun JdbcTransaction.vouchGraphBy(authors: Collection<String>, always: Boolean = false): VouchGraph? {
    val trusts = loadedTrusts()
    if ((trusts.isEmpty() && !always) || authors.isEmpty()) return null
    return vouchGraph(trusts, storedVouches(authors = authors.distinct()), authors)
}

private fun JdbcTransaction.vouchGraph(
    trusts: Map<String, VouchTrust>,
    vouches: List<StoredVouch>,
    authors: Collection<String> = emptyList(),
): VouchGraph {
    val delegates = (vouches.map { it.author } + authors).filter { it !in trusts }.distinct()
    val delegating = trusts.values.filter { it.depth >= 1 }.map { it.did }
    val rootVouches =
        if (delegates.isEmpty() || delegating.isEmpty()) emptyList()
        else storedVouches(subjects = delegates).filter { it.author in delegating }
    val dids =
        (vouches.flatMap { listOf(it.author, it.subject) } + rootVouches.flatMap { listOf(it.author, it.subject) } + authors + trusts.keys)
            .distinct()
    return VouchGraph(vouches, rootVouches, trusts, orgFactsOf(dids), domains())
}

/** Stored vouches about [subjects] or by [authors], with their `mayVouch`. */
internal fun JdbcTransaction.storedVouches(subjects: List<String>? = null, authors: List<String>? = null): List<StoredVouch> {
    val keys = subjects ?: authors.orEmpty()
    val column = if (subjects != null) Vouches.subjectDid else Vouches.authorDid
    val mayColumn = if (subjects != null) VouchMayVouch.subjectDid else VouchMayVouch.authorDid
    val mayVouch =
        keys
            .inChunks { chunk ->
                VouchMayVouch.select(VouchMayVouch.authorDid, VouchMayVouch.subjectDid, VouchMayVouch.kind)
                    .where { mayColumn inList chunk }
                    .map { (it[VouchMayVouch.authorDid] to it[VouchMayVouch.subjectDid]) to it[VouchMayVouch.kind] }
            }
            .groupBy({ it.first }, { it.second })
    return keys.inChunks { chunk ->
        Vouches.select(
                Vouches.authorDid,
                Vouches.subjectDid,
                Vouches.handle,
                Vouches.displayName,
                Vouches.kind,
                Vouches.relation,
                Vouches.createdAt,
            )
            .where { column inList chunk }
            .map {
                val author = it[Vouches.authorDid]
                val subject = it[Vouches.subjectDid]
                StoredVouch(
                    author = author,
                    subject = subject,
                    handle = it[Vouches.handle],
                    displayName = it[Vouches.displayName],
                    kind = it[Vouches.kind],
                    relation = it[Vouches.relation],
                    createdAt = it[Vouches.createdAt],
                    mayVouch = mayVouch[author to subject].orEmpty().toSet(),
                )
            }
    }
}

/** [OrgFacts] for each of [dids] that is an organization or an indexed account or club. */
internal fun JdbcTransaction.orgFactsOf(dids: Collection<String>): Map<String, OrgFacts> {
    if (dids.isEmpty()) return emptyMap()
    val identities = orgIdentitiesOf(dids)
    val accounts =
        dids
            .distinct()
            .inChunks { chunk ->
                Actors.select(Actors.did, Actors.handle, Actors.displayName).where { Actors.did inList chunk }.map { it }
            }
            .associateBy { it[Actors.did] }
    val linked = linksOf(orgs = identities.keys.filter { it in accounts }).associate { it.org to it.club }
    val clubDids = (dids.filter { it !in accounts } + linked.values).distinct()
    val clubs =
        clubDids
            .inChunks { chunk ->
                Clubs.select(Clubs.did, Clubs.handle, Clubs.displayName, Clubs.metaPublic, Clubs.homeLat, Clubs.homeLng)
                    .where { Clubs.did inList chunk }
                    .map { it }
            }
            .associateBy { it[Clubs.did] }
    fun homeOf(club: String?): GeoPoint? =
        club?.let(clubs::get)?.let { row ->
            val lat = row[Clubs.homeLat]
            val lng = row[Clubs.homeLng]
            if (lat != null && lng != null) pointE7(lat, lng) else null
        }
    return dids
        .distinct()
        .mapNotNull { did ->
            val identity = identities[did]
            val account = accounts[did]
            val club = if (account == null) clubs[did] else null
            when {
                account != null ->
                    OrgFacts(
                        did,
                        kind = identity?.kind,
                        handle = account[Actors.handle],
                        name = account[Actors.displayName],
                        location = homeOf(linked[did]),
                        isClub = false,
                    )
                club != null ->
                    OrgFacts(
                        did,
                        kind = identity?.kind,
                        handle = club[Clubs.handle],
                        name = club[Clubs.displayName]?.takeIf { club[Clubs.metaPublic] },
                        location = homeOf(did),
                        isClub = true,
                    )
                else -> null
            }
        }
        .associateBy { it.did }
}

/**
 * [graph] judged with names as shown here ([judgeVouches]): [vouchedRoots], per organization, the roots whose vouches (direct or through a
 * delegate) would count for it by its name as written, which make it a reservation's owner; [shownNames], each organization's name shown
 * (null while withheld or unset); and [verdicts], the graph's vouches judged by those names.
 */
internal class JudgedVouches(
    val graph: VouchGraph,
    val vouchedRoots: Map<String, Set<String>>,
    val shownNames: Map<String, String?>,
    val verdicts: List<VouchVerdict>,
)

/**
 * How many organizations each of [authors]' counted vouches cover, with the commonest relation (ties by the lexicon's order), for those
 * with at least one: what names an organization's tab.
 */
internal fun JdbcTransaction.vouchedCounts(authors: Collection<String>): Map<String, VouchedCount> {
    val graph = vouchGraphBy(authors) ?: return emptyMap()
    return judgeVouches(graph, reservedNames())
        .verdicts
        .filter { it.counted }
        .groupBy { it.vouch.author }
        .mapValues { (_, verdicts) ->
            val relations = verdicts.groupingBy { it.vouch.relation }.eachCount()
            val commonest = relations.entries.sortedWith(compareBy({ -it.value }, { VouchRelation.all.indexOf(it.key) })).first().key
            VouchedCount(verdicts.size, relation = commonest)
        }
}
