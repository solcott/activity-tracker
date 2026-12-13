package io.github.solcott.activitytracker.appview.admin

import io.github.solcott.activitytracker.appview.api.JudgedVouches
import io.github.solcott.activitytracker.appview.api.VouchVerdict
import io.github.solcott.activitytracker.appview.api.judgeVouches
import io.github.solcott.activitytracker.appview.api.orgFactsOf
import io.github.solcott.activitytracker.appview.api.vouchGraphAbout
import io.github.solcott.activitytracker.appview.api.vouchGraphBy
import io.github.solcott.activitytracker.appview.db.Vouches
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.Reservation
import io.github.solcott.activitytracker.appview.identity.ReservedNames
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.identity.VouchTrusts.domains
import io.github.solcott.activitytracker.lexicon.Handle
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// What the admin site reads about vouches (admin/account-tools, clubs/delegated-verification): public vouch records' identifiers, kinds,
// relations and dates, the public names and handles of the organizations they name, and whether each counts. Nothing here is private.

/** A vouch as the admin site lists it: who wrote it about whom, what it was given for, and whether it counts now ([status]). */
internal data class VouchRow(
    val author: String,
    val authorHandle: String,
    val subject: String,
    val subjectHandle: String,
    /** The subject's name as shown, null while withheld or unset. */
    val subjectName: String?,
    val kind: String,
    val relation: String,
    val status: String,
    val createdAt: Long,
    /** The kinds it lets its subject vouch for in turn. */
    val mayVouch: Set<String>,
    /** The root it counts under, by the operator's name for it, when it is judged under one. */
    val root: String?,
)

/** A trusted verifier's delegate, with the vouches it wrote. */
internal data class DelegateRow(val vouch: VouchRow, val vouches: List<VouchRow>)

/** What stops a trusted verifier's own vouches counting, if anything: [NOT_ORGANIZATION] or [NO_DOMAIN]. */
internal object RootProblem {
    const val NOT_ORGANIZATION = "It isn't an organization, so its vouches count for nothing."
    const val NO_DOMAIN = "Its handle isn't a domain of its own, so its vouches count for nothing."
}

/** An account or club that owns a reservation through a verifier owner's counted vouch. */
internal data class VouchedOwner(val did: String, val handle: String, val verifier: String)

internal object VouchAdminQueries {
    /** The vouches [did] wrote, newest first, each with its status. */
    suspend fun vouchesBy(db: Database, did: String): List<VouchRow> = db.tx {
        val graph = vouchGraphBy(listOf(did), always = true) ?: return@tx emptyList()
        rowsOf(judgeVouches(graph, reservedNames())).filter { it.author == did }
    }

    /** The vouches about [did], newest first, each with its status. */
    suspend fun vouchesAbout(db: Database, did: String): List<VouchRow> = db.tx {
        val graph = vouchGraphAbout(listOf(did), always = true) ?: return@tx emptyList()
        rowsOf(judgeVouches(graph, reservedNames())).filter { it.subject == did }
    }

    /** Trusted verifier [root]'s delegates: the subjects of its vouches that let them vouch in turn, each with the vouches it wrote. */
    suspend fun delegatesOf(db: Database, root: String): List<DelegateRow> {
        val granted = vouchesBy(db, root).filter { it.mayVouch.isNotEmpty() }
        return granted.map { grant -> DelegateRow(grant, vouchesBy(db, grant.subject)) }
    }

    /** How many vouches count under each root, its own and its delegates'. */
    suspend fun countedByRoot(db: Database): Map<String, Int> = db.tx {
        val subjects = Vouches.select(Vouches.subjectDid).withDistinct().map { it[Vouches.subjectDid] }
        val graph = vouchGraphAbout(subjects) ?: return@tx emptyMap()
        judgeVouches(graph, reservedNames()).verdicts.filter { it.counted }.groupingBy { checkNotNull(it.root).did }.eachCount()
    }

    /** What stops each of [dids], trusted verifiers, from standing as a root: not an organization, or no domain of its own. */
    suspend fun rootProblems(db: Database, dids: Collection<String>): Map<String, String> = db.tx {
        val facts = orgFactsOf(dids)
        val domains = domains()
        dids
            .mapNotNull { did ->
                val fact = facts[did]
                when {
                    fact?.kind == null -> did to RootProblem.NOT_ORGANIZATION
                    domains.of(fact.handle) == null -> did to RootProblem.NO_DOMAIN
                    else -> null
                }
            }
            .toMap()
    }

    /**
     * The accounts and clubs that own [reservation] through a verifier owner's counted vouch, judged by the name as written (the vouch is
     * what owns it), at most [IdentityAdminQueries.LISTED].
     */
    suspend fun vouchedOwners(db: Database, reservation: Reservation): List<VouchedOwner> = db.tx {
        if (reservation.ownerVerifiers.isEmpty()) return@tx emptyList()
        val one = ReservedNames(listOf(reservation))
        val subjects =
            Vouches.select(Vouches.subjectDid, Vouches.displayName)
                .filter { one.match(it[Vouches.displayName]) != null }
                .map { it[Vouches.subjectDid] }
                .distinct()
        val graph = vouchGraphAbout(subjects) ?: return@tx emptyList()
        val judged = judgeVouches(graph, ReservedNames(listOf(reservation)))
        val names = graph.trusts.mapValues { it.value.name }
        judged.vouchedRoots
            .mapNotNull { (did, roots) ->
                val facts = graph.facts[did] ?: return@mapNotNull null
                val root = roots.firstOrNull { it in reservation.ownerVerifiers } ?: return@mapNotNull null
                if (one.match(facts.name) == null) return@mapNotNull null
                VouchedOwner(did, facts.handle, names[root] ?: root)
            }
            .sortedBy { it.handle }
            .take(IdentityAdminQueries.LISTED)
    }

    private fun JdbcTransaction.rowsOf(judged: JudgedVouches): List<VouchRow> =
        judged.verdicts.sortedByDescending { it.vouch.createdAt }.map { it.row(judged) }

    private fun VouchVerdict.row(judged: JudgedVouches): VouchRow {
        val facts = judged.graph.facts
        return VouchRow(
            author = vouch.author,
            authorHandle = facts[vouch.author]?.handle ?: Handle.INVALID.value,
            subject = vouch.subject,
            subjectHandle = facts[vouch.subject]?.handle ?: vouch.handle,
            subjectName = judged.shownNames[vouch.subject],
            kind = vouch.kind,
            relation = vouch.relation,
            status = status,
            createdAt = vouch.createdAt,
            mayVouch = vouch.mayVouch,
            root = root?.name,
        )
    }
}
