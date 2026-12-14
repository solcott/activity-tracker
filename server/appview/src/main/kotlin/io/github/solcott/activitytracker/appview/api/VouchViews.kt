package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.identity.ReservedNames.Companion.reservedNames
import io.github.solcott.activitytracker.appview.index.ClubSearchText
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.VouchRefusal
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.lexicon.app.organizationKinds
import io.ktor.http.HttpStatusCode
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * The vouch queries (clubs/delegated-verification): the organizations an account's counted vouches cover, a verifier's own vouches with
 * each one's status and what it may vouch for, and the organizations it may vouch for. Vouches and organizations are public, so nothing
 * here is private; athletes are never listed, since a vouch counts only for an organization.
 */
class VouchViews(
    private val db: Database,
    private val domains: ClubDomains,
    private val avatars: AvatarUrls,
    private val clubImages: ClubImageUrls,
) {
    /**
     * [GetVouched]: the organizations [GetVouched.Params.actor]'s counted vouches cover, by relation then name, blocks applied.
     * `ActorNotFound` for an account not served to [viewer] ([isAccountServed]) or a club not shown to them ([shownClubRow]).
     */
    suspend fun vouched(viewer: Did?, params: GetVouched.Params): GetVouched.Output = db.tx {
        val actor = params.actor.value
        if (viewer != null && isBlocked(viewer.value, actor)) actorNotFound(actor)
        val isClub = !Clubs.select(Clubs.did).where { Clubs.did eq actor }.empty()
        if (if (isClub) shownClubRow(actor, viewer) == null else !isAccountServed(actor, viewer)) actorNotFound(actor)
        val pageSize = Paging.clamp(params.limit)
        val offset = offsetOf(params.cursor)
        val graph = vouchGraphBy(listOf(actor)) ?: return@tx GetVouched.Output(emptyList())
        val counted =
            judgeVouches(graph, reservedNames())
                .verdicts
                .filter { it.counted && it.vouch.author == actor && (params.relation == null || it.vouch.relation == params.relation) }
                .filter { viewer == null || !isBlocked(viewer.value, it.vouch.subject) }
        val views = organizationViewsOf(counted.map { it.vouch.subject }, domains, avatars, clubImages)
        val rows =
            counted
                .mapNotNull { verdict ->
                    views[verdict.vouch.subject]?.let { view ->
                        VouchedOrganization(
                            view,
                            relation = verdict.vouch.relation,
                            isClub = graph.facts[verdict.vouch.subject]?.isClub == true,
                        )
                    }
                }
                .sortedWith(
                    compareBy(
                        { relationOrder(it.relation) },
                        { (it.organization.displayName ?: it.organization.handle.value).lowercase() },
                        { it.organization.did.value },
                    ),
                )
        val page = rows.drop(offset).take(pageSize)
        GetVouched.Output(page, cursor = nextOffset(offset, pageSize, page.size))
    }

    /**
     * [GetOwnVouches]: every vouch [GetOwnVouches.Params.as] (the viewer, or a club they own or administer) wrote, newest first, each with
     * its subject as it is now and whether it counts, and what that account may vouch for now.
     */
    suspend fun ownVouches(viewer: Did, params: GetOwnVouches.Params): GetOwnVouches.Output = db.tx {
        val author = callerOf(viewer, params.`as`)
        val pageSize = Paging.clamp(params.limit)
        val offset = offsetOf(params.cursor)
        val graph = checkNotNull(vouchGraphBy(listOf(author), always = true))
        val judged = judgeVouches(graph, reservedNames())
        val verdicts = judged.verdicts.filter { it.vouch.author == author }.sortedByDescending { it.vouch.createdAt }
        val page = verdicts.drop(offset).take(pageSize)
        val views = organizationViewsOf(page.map { it.vouch.subject }, domains, avatars, clubImages)
        val vouches = page.map { verdict ->
            val vouch = verdict.vouch
            val facts = graph.facts[vouch.subject]
            OwnVouch(
                Did(vouch.subject),
                handle = Handle(facts?.handle ?: vouch.handle),
                kind = facts?.kind ?: vouch.kind,
                isClub = facts?.isClub == true,
                relation = vouch.relation,
                createdAt = Instant.fromEpochMilliseconds(vouch.createdAt),
                vouchedHandle = Handle(vouch.handle),
                vouchedName = vouch.displayName,
                vouchedKind = vouch.kind,
                status = verdict.status,
                displayName = judged.shownNames[vouch.subject],
                avatar = views[vouch.subject]?.avatar,
                mayVouch = vouch.mayVouch.takeIf { it.isNotEmpty() }?.sortedBy(::kindOrder),
            )
        }
        GetOwnVouches.Output(vouches, scope = scopeOf(judged, author), cursor = nextOffset(offset, pageSize, page.size))
    }

    /**
     * [SearchVouchable]: organizations whose handle or name matches [SearchVouchable.Params.q], each with whether
     * [SearchVouchable.Params.as] may vouch for it now, or why not ([VouchRefusal]). Nothing when it may vouch for nothing. Blocks with the
     * viewer are applied.
     */
    suspend fun searchVouchable(viewer: Did, params: SearchVouchable.Params): SearchVouchable.Output = db.tx {
        val author = callerOf(viewer, params.`as`)
        val q = params.q.trim().removePrefix("@").trim().take(SearchVouchable.MAX_Q_LENGTH).lowercase()
        val limit = (params.limit ?: DEFAULT_SEARCH_LIMIT).coerceIn(1, SearchVouchable.MAX_LIMIT)
        if (q.isEmpty()) return@tx SearchVouchable.Output(emptyList())
        val graph = vouchGraphBy(listOf(author)) ?: return@tx SearchVouchable.Output(emptyList())
        val judged = judgeVouches(graph, reservedNames())
        val scope = graph.scopeOf(author) { judged.shownNames[it] } ?: return@tx SearchVouchable.Output(emptyList())
        val found =
            (organizationAccountsMatching(q, limit) + organizationClubsMatching(q, limit)).distinct().filter {
                !isBlocked(viewer.value, it)
            }
        val facts = orgFactsOf(found)
        val views = organizationViewsOf(found, domains, avatars, clubImages)
        val reserved = reservedNames()
        val rows = found.mapNotNull { did ->
            val view = views[did] ?: return@mapNotNull null
            val subject = facts[did] ?: return@mapNotNull null
            if (subject.handle == Handle.INVALID.value) return@mapNotNull null
            val reservation = if (view.nameReserved == NameReserved.NAME) reserved.match(subject.name) else null
            val reason =
                when {
                    did == author -> VouchRefusal.SELF
                    subject.kind !in scope.kinds -> VouchRefusal.KIND
                    !scope.root.admits(subject.location) -> VouchRefusal.OUTSIDE_REGION
                    subject.name == null -> VouchRefusal.NO_NAME
                    // A name reserved for the root's vouches is shown once the vouch counts: the vouch is what owns it.
                    view.nameReserved == NameReserved.NAME && reservation?.ownerVerifiers?.contains(scope.root.did) != true ->
                        VouchRefusal.NAME_RESERVED
                    else -> null
                }
            Vouchable(view, isClub = subject.isClub, allowed = reason == null, name = subject.name, reason = reason)
        }
        SearchVouchable.Output(
            rows
                .sortedWith(compareBy({ !it.allowed }, { matchRank(q, it) }, { (it.name ?: it.organization.handle.value).lowercase() }))
                .take(limit),
        )
    }

    /**
     * [asDid] when given and the viewer owns or administers that club (the club's own sign-in), else the viewer; anyone else is refused.
     */
    private fun JdbcTransaction.callerOf(viewer: Did, asDid: Did?): String {
        if (asDid == null || asDid == viewer) return viewer.value
        if (!ownsOrAdmins(confirmedRolesOf(asDid.value, viewer))) notAllowed("Only the club's owners and admins manage its vouches")
        return asDid.value
    }

    /** What [author] may vouch for now, as the scope line reads it. */
    private fun scopeOf(judged: JudgedVouches, author: String): VouchScope? =
        judged.graph
            .scopeOf(author) { judged.shownNames[it] }
            ?.let { scope ->
                VouchScope(
                    Did(scope.root.did),
                    rootName = scope.root.name,
                    kinds = scope.kinds.sortedBy(::kindOrder),
                    regionName = scope.root.regionName,
                    delegateKinds = scope.delegateKinds.takeIf { it.isNotEmpty() }?.sortedBy(::kindOrder),
                )
            }

    /** Organization accounts whose handle or profile name matches [q], at most a few pages of them. */
    private fun JdbcTransaction.organizationAccountsMatching(q: String, limit: Int): List<String> {
        val match = NameMatch(q)
        val name = Actors.displayName.lowerCase()
        return Organizations.join(Actors, JoinType.INNER, Organizations.did, Actors.did)
            .select(Actors.did)
            .where {
                (Actors.handle neq Handle.INVALID.value) and
                    ((Actors.handle like match.anywhere) or (name like match.anywhere)) and
                    accountServed(Actors.did)
            }
            .orderBy(Actors.handle to SortOrder.ASC)
            .limit(limit * CANDIDATES_PER_RESULT)
            .map { it[Actors.did] }
    }

    /** Organization clubs whose handle or searchable name matches [q]. A club's name is searchable only while its meta is public. */
    private fun JdbcTransaction.organizationClubsMatching(q: String, limit: Int): List<String> {
        val match = NameMatch(ClubSearchText.fold(q))
        return Clubs.select(Clubs.did)
            .where {
                (Clubs.kind inList ClubKind.organizationKinds) and
                    (Clubs.handle neq Handle.INVALID.value) and
                    ((Clubs.handle like match.anywhere) or (Clubs.searchName like match.anywhere))
            }
            .orderBy(Clubs.handle to SortOrder.ASC)
            .limit(limit * CANDIDATES_PER_RESULT)
            .map { it[Clubs.did] }
    }

    private companion object {
        const val DEFAULT_SEARCH_LIMIT = 20
        const val CANDIDATES_PER_RESULT = 2

        fun relationOrder(relation: String): Int = VouchRelation.all.indexOf(relation).let { if (it < 0) Int.MAX_VALUE else it }

        fun kindOrder(kind: String): Int = OrganizationKind.all.indexOf(kind).let { if (it < 0) Int.MAX_VALUE else it }

        /** The handle or name equal to [q] first, then a start, then anywhere. */
        fun matchRank(q: String, row: Vouchable): Int {
            val handle = row.organization.handle.value
            val name = row.name?.lowercase()
            return when {
                handle == q || name == q -> NAME_WHOLE
                handle.startsWith(q) || name?.startsWith(q) == true -> NAME_PREFIX
                name?.split(' ')?.any { it.startsWith(q) } == true -> NAME_WORD
                else -> NAME_ANYWHERE
            }
        }

        fun actorNotFound(actor: String): Nothing =
            throw XrpcError(HttpStatusCode.BadRequest.value, "ActorNotFound", "Unknown actor $actor")
    }
}
