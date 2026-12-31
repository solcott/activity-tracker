@file:Suppress("TooManyFunctions") // The five club queries and the per-viewer visibility rules they share.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubInboxes
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubPrefs
import io.github.solcott.activitytracker.appview.db.ClubPrefsHidden
import io.github.solcott.activitytracker.appview.db.ClubPrefsListed
import io.github.solcott.activitytracker.appview.db.ClubPrefsStatsHidden
import io.github.solcott.activitytracker.appview.db.ClubRules
import io.github.solcott.activitytracker.appview.db.ClubSports
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.inListIfGiven
import io.github.solcott.activitytracker.appview.db.likeContains
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.decodeStringList
import io.github.solcott.activitytracker.appview.index.ClubSearchText
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.appview.index.clubDescription
import io.github.solcott.activitytracker.appview.index.clubLabelDefinitions
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atgrp.InboxSpaceType
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.core.wrapAsExpression
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * Club queries (clubs/club-membership, clubs/club-search, clubs/club-page). What a viewer may see of a club follows its own spaces'
 * policies, recomputed per viewer, never widened:
 * - a Private club (meta not public) shows only to its members; anyone else gets only its DID and handle, which are public anyway;
 * - its member rows only to viewers its members space admits (anyone when public, else confirmed members), less athletes in a block with
 *   the viewer; its member count to anyone who may see it;
 * - its rules, each rule's title and text alone, to any signed-in viewer who may see it, so they can be agreed to before joining
 *   (clubs/club-moderation), and to anyone its members space admits; nothing else of its members space to non-members;
 * - search lists only Public clubs the AppView reads in full. The AppView's own reader membership ([serviceDid], role `app`) is never a
 *   member.
 */
class ClubViews(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val images: ClubImageUrls,
    private val serviceDid: Did,
    /** Trail stewards (clubs/trail-stewards): a club's domain and stewardship; none without one. */
    private val stewards: TrailStewardViews? = null,
    private val clock: Clock = Clock.System,
) {
    suspend fun club(viewer: Did?, params: GetClub.Params): GetClub.Output = db.tx {
        val row = shownClubRow(params.club, viewer) ?: throw clubNotFound(params.club)
        GetClub.Output(clubView(row, viewer))
    }

    suspend fun clubs(viewer: Did, params: GetClubs.Params): GetClubs.Output = db.tx {
        val offset = offsetOf(params.cursor)
        val limit = Paging.clamp(params.limit)
        val dids =
            confirmedClubsOf(viewer)
                .orderBy(ClubMembers.joinedAt to SortOrder.DESC, ClubMembers.clubDid to SortOrder.ASC)
                .limit(limit + 1)
                .offset(offset.toLong())
                .map { it[ClubMembers.clubDid] }
        pageOf(dids.withIndex().toList(), limit, { (offset + it.index + 1).toString() }) { page, cursor ->
            GetClubs.Output(rowsOf(page.map { it.value }).map { basic(it, viewer) }, cursor = cursor)
        }
    }

    suspend fun named(viewer: Did, params: GetClubViews.Params): GetClubViews.Output = db.tx {
        val dids = params.clubs.take(GetClubViews.MAX_CLUBS).map { it.value }
        // Invites are shown through these views, so a club in a block with the viewer (clubs/club-invites) is left out.
        val rows = rowsOf(dids).let { rows -> rows.filterNot { it[Clubs.did] in clubsInBlockWith(viewer, rows) } }
        GetClubViews.Output(rows.map { basic(it, viewer) })
    }

    /**
     * Public clubs only: matched by folded name, filtered by sport, ranked by distance when a point is given (clubs with no home after, by
     * size), else by size. The database orders the [SEARCH_CANDIDATES] it hands over the same way, so the cap keeps the best of them.
     */
    suspend fun search(viewer: Did?, params: SearchClubs.Params): SearchClubs.Output = db.tx {
        val offset = offsetOf(params.cursor)
        val limit = Paging.clamp(params.limit)
        val query = params.q?.trim()?.removePrefix("@")?.take(SearchClubs.MAX_Q_LENGTH)?.takeIf { it.isNotEmpty() }
        val sports = params.sports.orEmpty().take(MAX_SPORT_FILTERS)
        var condition =
            (Clubs.metaPublic eq true) and (Clubs.unlisted eq false) and (Clubs.access eq ClubAccess.FULL) and clubNotTakenDown(Clubs.did)
        if (query != null) condition = condition and (Clubs.searchName like likeContains(ClubSearchText.fold(query)))
        if (sports.isNotEmpty()) {
            condition = condition and (Clubs.did inSubQuery ClubSports.select(ClubSports.clubDid).where { ClubSports.sport inList sports })
        }
        val lat = params.lat
        val lng = params.lng
        val point = if (lat != null && lng != null) lat to lng else null
        val candidates =
            Clubs.selectAll()
                .where { condition }
                .apply { if (point != null) orderBy(distanceOrder(point), SortOrder.ASC_NULLS_LAST) }
                .orderBy(sizeOrder() to SortOrder.DESC, Clubs.did to SortOrder.ASC)
                .limit(SEARCH_CANDIDATES)
                .toList()
                .let { rows -> if (viewer == null) rows else rows.filterNot { it[Clubs.did] in clubsHiddenFromSearch(viewer, rows) } }
                .let { rows -> if (query == null) rows else findableClubs(rows, query) }
        val counts = memberCounts(candidates.map { it[Clubs.did] })
        val bySize = compareByDescending<ResultRow> { counts[it[Clubs.did]] ?: 0 }.thenBy { it[Clubs.did] }
        val ranked =
            if (point != null) {
                val (homed, homeless) = candidates.map { row -> row to distanceTo(row, point) }.partition { it.second != null }
                homed.sortedBy { it.second } + homeless.sortedWith(compareBy(bySize) { it.first })
            } else {
                candidates.sortedWith(bySize).map { it to null }
            }
        val page = offsetPageAt(ranked, offset, limit)
        val views = page.items.map { (row, distance) -> basic(row, viewer, counts[row[Clubs.did]] ?: 0).copy(distance = distance) }
        SearchClubs.Output(views, cursor = page.cursor)
    }

    /**
     * The members whose activities [club]'s feed holds for [viewer] (clubs/club-feed): its confirmed people, less the AppView and app
     * halves, and to a non-member of a club that shows its members only those listed there (clubs/club-membership), so the feed reveals no
     * membership the member list doesn't. Refused for a club unknown, taken down or in a block with the viewer, one the AppView can't fully
     * read, or a viewer who is neither a member nor shown its listed members ([requireClubShownTo]); [members] alone keeps serving a club
     * the AppView reads only in part.
     */
    internal fun JdbcTransaction.feedAuthors(club: Did, viewer: Did): Op<Boolean> {
        val (_, audience) =
            requireClubShownTo(
                club.value,
                viewer,
                needFullAccess = true,
                refusal = "This club's feed isn't shown to you",
                listedMayRead = true,
            )
        val people = clubPeople(club.value) and listedOnly(club.value, audience)
        return (Activities.authorDid inSubQuery ClubMembers.select(ClubMembers.memberDid).where { people }) and
            (Activities.authorDid notInList appReadersOf(club.value)) and
            // An account the club took down is served to no one in the club but itself (clubs/club-moderation).
            clubAccountServed(viewer, stringParam(club.value), Activities.authorDid) and
            (Activities.authorDid notInSubQuery ClubPrefsHidden.select(ClubPrefsHidden.did).where { ClubPrefsHidden.clubDid eq club.value })
    }

    /**
     * Who [club]'s stats count for [viewer] (clubs/club-stats): its confirmed people less the AppView and app halves, whose accounts are
     * served and who haven't left club stats or this club's. Served to its confirmed members only, whether or not it shows its members to
     * others, and refused as [feedAuthors] is otherwise. [viewerMember] says whether the viewer is one of the club's confirmed people,
     * listed or not.
     */
    internal fun JdbcTransaction.statsScope(club: Did, viewer: Did): StatsScope {
        requireClubShownTo(
            club.value,
            viewer,
            needFullAccess = true,
            refusal = "This club's stats aren't shown to you",
            listedMayRead = false,
        )
        return statsListing(club, viewer)
    }

    /**
     * Who [club]'s stats count, and [viewer]'s place in them, with no check that [viewer] may read them: for callers that have checked
     * already, such as a club goal's total, served to a Public club's signed-in non-members too (goals/club-goals).
     */
    internal fun JdbcTransaction.statsListing(club: Did, viewer: Did): StatsScope {
        val people = clubPeopleDids(club.value)
        val unlisted =
            if (people.isEmpty()) {
                emptySet()
            } else {
                val optedOut =
                    ClubPrefs.select(ClubPrefs.did)
                        .where { (ClubPrefs.did inList people) and (ClubPrefs.statsHidden eq true) }
                        .map {
                            it[ClubPrefs.did]
                        } +
                        ClubPrefsStatsHidden.select(ClubPrefsStatsHidden.did)
                            .where { (ClubPrefsStatsHidden.did inList people) and (ClubPrefsStatsHidden.clubDid eq club.value) }
                            .map { it[ClubPrefsStatsHidden.did] }
                val notServed =
                    Actors.select(Actors.did).where { (Actors.did inList people) and not(accountServed(Actors.did)) }.map { it[Actors.did] }
                // An account the club took down counts for no one but itself (clubs/club-moderation).
                val takenDown = takenDownAccounts(club.value) - viewer.value
                (optedOut + notServed + takenDown).toSet()
            }
        return StatsScope(
            listed = people.filterNot { it in unlisted },
            viewerMember = viewer.value in people,
            viewerListed = viewer.value in people && viewer.value !in unlisted,
            clubSports = ClubSports.select(ClubSports.sport).where { ClubSports.clubDid eq club.value }.map { it[ClubSports.sport] },
        )
    }

    /**
     * A club's confirmed members, owners first: all of them to its confirmed members, and to a non-member of a club that shows its members
     * only those listed there (clubs/club-membership). Served to members while the AppView reads the club only in part too: it keeps the
     * last synced members for at most 24 hours, then drops them (clubs/club-records).
     */
    suspend fun members(viewer: Did?, params: GetMembers.Params): GetMembers.Output = db.tx {
        val (_, audience) =
            requireClubShownTo(
                params.club.value,
                viewer,
                needFullAccess = false,
                refusal = "Members aren't shown to you",
                listedMayRead = true,
            )
        if (params.banned == true) return@tx bannedMembers(params, viewer)
        val actors = params.actors?.map { it.value }
        if (actors != null && actors.size > GetMembers.MAX_ACTORS) {
            invalidRequest("At most ${GetMembers.MAX_ACTORS} actors")
        }
        val rows =
            peopleRows(
                    clubMembersShownTo(viewer, params.club.value) and
                        (ClubMembers.memberDid neq serviceDid.value) and
                        listedOnly(params.club.value, audience) and
                        inListIfGiven(ClubMembers.memberDid, actors) and
                        notBlocked(viewer, ClubMembers.memberDid),
                )
                .map { it[ClubMembers.memberDid] to rolesOf(it) }
                .sortedWith(compareBy<Pair<String, List<String>>> { rank(it.second) }.thenBy { it.first })
        val page = offsetPage(rows, params.limit, params.cursor)
        val profiles = basicProfiles(page.items.map { it.first }, avatars)
        val labels = clubAccountLabels(params.club.value, page.items.map { it.first })
        // A member who never used this app (they joined from another Atmosphere app) has no profile here: shown by DID alone.
        val members =
            page.items.map { (did, roles) ->
                val actor = profiles[did] ?: unknownProfile(did)
                ClubMemberView(actor, roles = roles.filter { role -> role in RUNNING_ROLES }, labels = labels[did])
            }
        GetMembers.Output(members, cursor = page.cursor)
    }

    /**
     * The club's banned members (clubs/club-moderation), to its owners, admins and moderators only, so Manage club can mark their join
     * requests: a membership holding [ClubRole.BANNED], or an account the club labeled `banned` whose membership is gone. `NotAllowed` to
     * anyone else.
     */
    private fun JdbcTransaction.bannedMembers(params: GetMembers.Params, viewer: Did?): GetMembers.Output {
        val club = params.club.value
        if (viewer == null || confirmedRolesOf(club, viewer).none { it in ClubRole.MANAGERS }) {
            notAllowed("Only the club's moderators see who's banned")
        }
        val byRole =
            ClubMembers.select(ClubMembers.memberDid)
                .where { (ClubMembers.clubDid eq club) and (ClubMembers.banned eq true) }
                .map {
                    it[ClubMembers.memberDid]
                }
        val byLabel = bannedAccounts(club)
        val dids = (byRole + byLabel).distinct().sorted()
        val page = offsetPage(dids, params.limit, params.cursor)
        val profiles = basicProfiles(page.items, avatars)
        val labels = clubAccountLabels(club, page.items)
        val members =
            page.items.map { did ->
                ClubMemberView(profiles[did] ?: unknownProfile(did), roles = listOf(ClubRole.BANNED), labels = labels[did])
            }
        return GetMembers.Output(members, cursor = page.cursor)
    }

    /** [club]'s confirmed people: both halves of a membership, less the AppView's own; callers leave app halves out ([isAppReader]). */
    private fun clubPeople(club: String): Op<Boolean> = clubPeople(ClubMembers.clubDid eq club)

    /** [clubPeople] in the clubs [clubs] selects. */
    private fun clubPeople(clubs: Op<Boolean>): Op<Boolean> = clubs and confirmedMember() and (ClubMembers.memberDid neq serviceDid.value)

    /** The [ClubMembers] rows [where] selects (a [clubPeople] condition, perhaps narrowed), less app halves ([isAppReader]). */
    private fun JdbcTransaction.peopleRows(where: Op<Boolean>): List<ResultRow> =
        ClubMembers.select(ClubMembers.clubDid, ClubMembers.memberDid, ClubMembers.roles)
            .where { where }
            .filterNot { isAppReader(rolesOf(it)) }

    /** [club]'s confirmed people less the AppView's own and app halves: who its stats may count. */
    private fun JdbcTransaction.clubPeopleDids(club: String): List<String> = peopleRows(clubPeople(club)).map { it[ClubMembers.memberDid] }

    /** [dids]' clubs in that order, less those taken down. */
    private fun JdbcTransaction.rowsOf(dids: List<String>): List<ResultRow> {
        val rows = Clubs.selectAll().where { (Clubs.did inList dids) and clubNotTakenDown(Clubs.did) }.associateBy { it[Clubs.did] }
        return dids.mapNotNull { rows[it] }
    }

    private fun JdbcTransaction.clubView(row: ResultRow, viewer: Did?): ClubView {
        val basic = basic(row, viewer)
        // A Private club shows a non-member nothing it holds, not even who may see its members.
        if (!seesClub(row, viewer)) return ClubView(basic, memberListVisibility = ClubMemberListVisibility.MEMBERS, rules = emptyList())
        // The rules are agreed to before joining: any signed-in viewer who may see the club reads them (clubs/club-records).
        val rules =
            if (viewer != null) {
                ClubRules.selectAll()
                    .where { ClubRules.clubDid eq row[Clubs.did] }
                    .orderBy(ClubRules.ord to SortOrder.ASC_NULLS_LAST, ClubRules.rkey to SortOrder.ASC)
                    .map {
                        ClubRuleView(
                            SpaceUri.of(Did(row[Clubs.did]), Nsid.ATGRP_MEMBERS, ClubSpaceTypes.SKEY)
                                .record(Did(row[Clubs.did]), Nsid.ATGRP_RULE, it[ClubRules.rkey])
                                .value,
                            title = it[ClubRules.title],
                            text = it[ClubRules.body],
                        )
                    }
            } else {
                emptyList()
            }
        return ClubView(
            basic = basic,
            memberListVisibility = memberListVisibilityOf(row),
            rules = rules,
            description = row[Clubs.description],
            descriptionFacets = descriptionMentions(row, viewer),
            website = row[Clubs.website],
            cover = imageOf(row, row[Clubs.coverCid]),
            homeArea = areaOf(row),
            labelValueDefinitions =
                viewer?.takeIf { isConfirmedMember(row[Clubs.did], it) }?.let { clubLabelDefinitions(row[Clubs.did]).ifEmpty { null } },
            // Only a confirmed owner or admin sees every state: `basic` lists an unconfirmed membership's roles too.
            stewardship = stewardshipShown(row[Clubs.did], viewer?.let { confirmedRolesOf(row[Clubs.did], it) }.orEmpty()),
            // The organizations its counted vouches cover (clubs/delegated-verification), which name its tab.
            vouched = vouchedCounts(listOf(row[Clubs.did]))[row[Clubs.did]],
        )
    }

    /**
     * The mentions in [row]'s description that are links for [viewer] (clubs/club-page): those that count, less whoever it may not name to
     * them ([nameableMentions]).
     */
    private fun JdbcTransaction.descriptionMentions(row: ResultRow, viewer: Did?): List<RichTextFacet>? {
        val club = row[Clubs.did]
        return clubDescription(row)?.let { servedMentions(mapOf(club to it), viewer)[club] }?.let { nameableMentions(row, viewer, it) }
    }

    /**
     * [club]'s stewardship as a viewer holding [roles] there sees it (clubs/trail-stewards): owners and admins see every state, with when
     * its domain began failing; everyone else only an active one, as approved.
     */
    private fun JdbcTransaction.stewardshipShown(club: String, roles: List<String>): ClubStewardshipView? {
        val view = stewards?.run { stewardshipViewOf(club) } ?: return null
        return if (ownsOrAdmins(roles)) {
            view
        } else {
            view
                .takeIf { it.state == ClubStewardshipState.APPROVED || it.state == ClubStewardshipState.LAPSING }
                ?.let {
                    ClubStewardshipView(
                        ClubStewardshipState.APPROVED,
                        trailCount = it.trailCount,
                        decidedAt = it.decidedAt,
                        role = it.role,
                        boundaryName = it.boundaryName,
                    )
                }
        }
    }

    /**
     * A row of [row]'s club as [viewer] may see it. A Private club a non-member sees is only its DID and handle: its kind reads as a club
     * and its join policy as invite-only, the one way such a reader joins it.
     */
    @Suppress("CyclomaticComplexMethod") // Each field is shown or withheld by the one seen rule, read in line.
    internal fun JdbcTransaction.basic(row: ResultRow, viewer: Did?, count: Int? = null): ClubViewBasic {
        val did = row[Clubs.did]
        val viewerRow = viewer?.let {
            ClubMembers.selectAll().where { (ClubMembers.clubDid eq did) and (ClubMembers.memberDid eq it.value) }.singleOrNull()
        }
        // A banned member is told only that: no member, no roles (clubs/club-moderation). A ban by label holds with no membership.
        val banned = viewerRow?.get(ClubMembers.banned) == true || (viewer != null && isBannedByLabel(did, viewer.value))
        val state =
            when {
                banned -> ClubViewerState(member = false, roles = emptyList(), banned = true)
                else ->
                    viewerRow
                        ?.takeIf { it[ClubMembers.hasMembership] }
                        ?.let {
                            ClubViewerState(
                                member = it[ClubMembers.confirmed],
                                roles = rolesOf(it),
                                unconfirmed = (!it[ClubMembers.confirmed]).takeIf { unconfirmed -> unconfirmed },
                            )
                        }
            }
        val seen = row[Clubs.metaPublic] || (state != null && !banned)
        val visibility =
            when {
                !row[Clubs.metaPublic] -> ClubVisibility.PRIVATE
                row[Clubs.unlisted] -> ClubVisibility.UNLISTED
                else -> ClubVisibility.PUBLIC
            }
        val organization = stewards?.run { clubOrganizationOf(did) }
        // Reserved names and outside verifications (identity/reserved-names, identity/outside-verifications): a withheld name shows as the
        // handle, and a paused verification goes only to the club's managers.
        val identity = shownIdentity(clubIdentityOf(row, seen))
        val manages = state != null && !banned && state.member && state.roles.any { it in ClubRole.MANAGERS }
        return ClubViewBasic(
            did = Did(did),
            handle = Handle(row[Clubs.handle]),
            displayName = if (identity.nameReserved == NameReserved.NAME) row[Clubs.handle] else clubNameShown(row, seen),
            sports = if (seen) sportsOf(did) else emptyList(),
            kind = kindShown(row, seen),
            joinPolicy = joinPolicyShown(row, seen),
            visibility = visibility,
            memberCount = if (seen) count ?: memberCounts(listOf(did))[did] ?: 0 else 0,
            access = if (seen) row[Clubs.access] else ClubAccess.UNAVAILABLE,
            avatar = if (seen) imageOf(row, row[Clubs.avatarCid]) else null,
            // The handle is public, so its domain badge is too, while it verifies (clubs/trail-stewards).
            domain = stewards?.domainOf(row[Clubs.handle]),
            // Organization accounts (clubs/organization-accounts): public, like the handle they rest on.
            organizationClass = organization?.asOrg?.organizationClass,
            classSource = organization?.asOrg?.classSource,
            staffOf = organization?.staffOf,
            homeLocation = if (seen) placeOf(row) else null,
            membersShown = membersShownTo(row, seen),
            viewer = state,
            verifiedBy = identity.verifiedBy,
            verificationPaused = identity.paused?.takeIf { manages },
            nameReserved = identity.nameReserved,
        )
    }

    /** Those of [rows] search may list for [query]: not by a withheld name, nor by a handle's reserved first label ([findableBy]). */
    private fun JdbcTransaction.findableClubs(rows: List<ResultRow>, query: String): List<ResultRow> {
        val shown = shownIdentities(rows.map(::clubIdentityOf))
        return rows.filter { row ->
            val identity = shown.getValue(row[Clubs.did])
            findableBy(query, row[Clubs.did], row[Clubs.handle], identity.name, identity.nameReserved, ClubSearchText::fold)
        }
    }

    /** True when [row]'s club, Public or Unlisted, shows members who chose it to non-members; null otherwise, as the field is left out. */
    private fun membersShownTo(row: ResultRow, seen: Boolean) = (seen && row[Clubs.membersShown] && row[Clubs.metaPublic]).takeIf { it }

    /** [row]'s kind, or a club's to a reader who can't see it. */
    private fun kindShown(row: ResultRow, seen: Boolean) = if (seen) ClubKind.of(row[Clubs.kind]) else ClubKind.CLUB

    /** [row]'s join policy, or invite-only, the one way in, to a reader who can't see it. */
    private fun joinPolicyShown(row: ResultRow, seen: Boolean) = if (seen) joinPolicyOf(row) else JoinPolicy.INVITE

    /** How near a club's home is to [point], for ordering in the database; null, ordered last, without a home. */
    @Suppress("UNCHECKED_CAST") // A null home reads as NULL in the expression.
    private fun distanceOrder(point: Pair<Int, Int>): Expression<Long> {
        val homeLat = Clubs.homeLat as Expression<Int>
        val homeLng = Clubs.homeLng as Expression<Int>
        return BoxDistance(point.first, point.second, homeLat, homeLat, homeLng, homeLng)
    }

    /** A club's confirmed memberships, for ordering in the database; [memberCounts] gives the exact count shown. */
    private fun sizeOrder(): Expression<Long?> =
        wrapAsExpression<Long>(
            ClubMembers.select(ClubMembers.memberDid.count()).where { (ClubMembers.clubDid eq Clubs.did) and confirmedMember() },
        )

    private fun JdbcTransaction.memberCounts(clubs: List<String>): Map<String, Int> =
        if (clubs.isEmpty()) emptyMap()
        else peopleRows(clubPeople(ClubMembers.clubDid inList clubs)).groupingBy { it[ClubMembers.clubDid] }.eachCount()

    /** Those of [rows] search leaves out for [viewer]: [clubsInBlockWith] it, and its own clubs, which My clubs lists instead. */
    private fun JdbcTransaction.clubsHiddenFromSearch(viewer: Did, rows: List<ResultRow>): Set<String> {
        val own =
            confirmedClubsOf(viewer).andWhere { ClubMembers.clubDid inList rows.map { it[Clubs.did] } }.map { it[ClubMembers.clubDid] }
        return clubsInBlockWith(viewer, rows) + own
    }

    private fun JdbcTransaction.sportsOf(club: String): List<String> =
        ClubSports.select(ClubSports.sport).where { ClubSports.clubDid eq club }.map { it[ClubSports.sport] }.sorted()

    /** [row]'s club's cover image URL, if it has one. */
    internal fun coverOf(row: ResultRow): String? = imageOf(row, row[Clubs.coverCid])

    private fun imageOf(row: ResultRow, cid: String?): String? = images.clubImageOf(row, cid)

    /**
     * Records that [caller] has an invite inbox (clubs/club-records): [space] must be their own `org.atgrp.inbox`, else `NotInboxAuthority`
     * or `UnsupportedSpace`. Keeps only the fact and when it was last told; never reads, joins or syncs the inbox.
     */
    suspend fun inboxNotified(space: SpaceUri, caller: Did) {
        val error =
            when {
                space.authority != caller -> NotifyInbox.NOT_INBOX_AUTHORITY to "Not your inbox: $space"
                space.type != InboxSpaceType.NSID || space.skey != INBOX_KEY ->
                    NotifyInbox.UNSUPPORTED_SPACE to "Not an ${InboxSpaceType.NSID} space with the key $INBOX_KEY: $space"
                else -> null
            }
        if (error != null) throw XrpcError(HttpStatusCode.BadRequest.value, error.first, error.second)
        val now = clock.now().toEpochMilliseconds()
        db.tx {
            ClubInboxes.upsert {
                it[did] = caller.value
                it[announcedAt] = now
            }
        }
    }

    /**
     * Those of [GetInboxes.Params.actors] who told the AppView they have an invite inbox (clubs/club-invites), to the club's confirmed
     * owners, admins and moderators only (`NotAllowed` to anyone else), less athletes in a block with the viewer and accounts not served.
     */
    suspend fun inboxes(viewer: Did, params: GetInboxes.Params): GetInboxes.Output = db.tx {
        if (confirmedRolesOf(params.club.value, viewer).none { it in ClubRole.MANAGERS }) {
            notAllowed("Only the club's owners, admins and moderators see who can receive an invite")
        }
        if (params.actors.size > GetInboxes.MAX_ACTORS) invalidRequest("At most ${GetInboxes.MAX_ACTORS} actors")
        val asked = params.actors.map { it.value }.distinct()
        val found =
            if (asked.isEmpty()) emptyList()
            else
                ClubInboxes.select(ClubInboxes.did)
                    .where {
                        (ClubInboxes.did inList asked) and notBlocked(viewer, ClubInboxes.did) and accountServed(ClubInboxes.did)
                    }
                    .map { Did(it[ClubInboxes.did]) }
        GetInboxes.Output(found.sortedBy { it.value })
    }

    private companion object {
        const val SEARCH_CANDIDATES = 2_000
        const val MAX_SPORT_FILTERS = 10

        /**
         * An app reading the club rather than a person in it: `app` with at most `member` beside it. Left out of the member count and list
         * alike (clubs/club-hosting).
         */
        fun isAppReader(roles: List<String>) = readsAsApp(roles)

        /** Owners first, then admins, moderators and members. */
        fun rank(roles: List<String>): Int = RUNNING_ROLES.indexOfFirst { it in roles }.let { if (it < 0) RUNNING_ROLES.size else it }

        /** An unknown or missing join policy reads as invite (clubs/club-membership). */
        fun joinPolicyOf(row: ResultRow): String =
            row[Clubs.joinPolicy]?.takeIf { it in setOf(JoinPolicy.OPEN, JoinPolicy.APPROVAL, JoinPolicy.INVITE) } ?: JoinPolicy.INVITE

        /** Anyone when the club shows its members, which a Private club's profile can't make it do. */
        fun memberListVisibilityOf(row: ResultRow) =
            if (row[Clubs.membersShown] && row[Clubs.metaPublic]) ClubMemberListVisibility.ANYONE else ClubMemberListVisibility.MEMBERS

        fun placeOf(row: ResultRow): ClubPlace? {
            val lat = row[Clubs.homeLat]
            val lng = row[Clubs.homeLng]
            return if (lat == null || lng == null) null else ClubPlace(lat, lng = lng, name = row[Clubs.homeName].orEmpty())
        }

        fun areaOf(row: ResultRow): ClubArea? {
            val minLat = row[Clubs.areaMinLat]
            val minLng = row[Clubs.areaMinLng]
            val maxLat = row[Clubs.areaMaxLat]
            val maxLng = row[Clubs.areaMaxLng]
            val whole = minLat != null && minLng != null && maxLat != null && maxLng != null
            return if (whole) ClubArea(minLat, minLng = minLng, maxLat = maxLat, maxLng = maxLng) else null
        }

        /** Meters from [point] to the club's home; null for a club with no home. */
        fun distanceTo(row: ResultRow, point: Pair<Int, Int>): Int? {
            val place = placeOf(row) ?: return null
            return TrackMath.distanceMeters(
                    point.first.e7ToDegrees(),
                    point.second.e7ToDegrees(),
                    place.lat.e7ToDegrees(),
                    place.lng.e7ToDegrees(),
                )
                .toInt()
        }
    }
}

/** [row]'s club's display name to a reader who [seen] it, else its handle alone, as a Private club shows a non-member. */
internal fun clubNameShown(row: ResultRow, seen: Boolean): String =
    if (seen) row[Clubs.displayName] ?: row[Clubs.handle] else row[Clubs.handle]

/** [row]'s club's image [cid] (its avatar or cover) as a URL, only while its meta is public: a Private club shows none outside. */
internal fun ClubImageUrls.clubImageOf(row: ResultRow, cid: String?): String? =
    cid?.takeIf { row[Clubs.metaPublic] }?.let { url(row[Clubs.did], it) }

/** Club avatars and covers, served by this AppView from the club's spaces ([clubImageRoutes]). */
class ClubImageUrls(private val publicUrl: String) {
    fun url(did: String, cid: String): String = "$publicUrl$PATH/$did/$cid"

    companion object {
        const val PATH = "/img/club"
    }
}

/**
 * Who a club's stats count (clubs/club-stats): its [listed] members' DIDs; whether the viewer is a confirmed member ([viewerMember]) and
 * listed ([viewerListed]); and the club's own sports, in its profile's order.
 */
internal data class StatsScope(
    val listed: List<String>,
    val viewerMember: Boolean,
    val viewerListed: Boolean,
    val clubSports: List<String>,
)

/**
 * The club [identifier] names, or null; a club a label takes down (`!takedown`) is served nowhere, as if unknown. A handle finds a club
 * only under a verified one, so `handle.invalid` finds none (identity/handle-verification).
 */
private fun JdbcTransaction.clubRow(identifier: String): ResultRow? {
    val handle = identifier.takeUnless { it.startsWith("did:") }?.removePrefix("@")?.lowercase()
    if (handle == Handle.INVALID.value) return null
    return Clubs.selectAll()
        .where {
            val named = if (handle == null) Clubs.did eq identifier else Clubs.handle eq handle
            named and clubNotTakenDown(Clubs.did)
        }
        .singleOrNull()
}

/**
 * The club [identifier] names as [viewer] may find it: null when unknown or taken down, or in a block with them (its account or an owner),
 * which hides it from them everywhere, as from search and invites.
 */
internal fun JdbcTransaction.shownClubRow(identifier: String, viewer: Did?): ResultRow? =
    clubRow(identifier)?.takeUnless { viewer != null && it[Clubs.did] in clubsInBlockWith(viewer, listOf(it)) }

/**
 * Whether [viewer] sees what the club [row]'s page holds: its meta is public, or the club wrote them a membership and hasn't banned them.
 */
internal fun JdbcTransaction.seesClub(row: ResultRow, viewer: Did?) = row[Clubs.metaPublic] || hasMembership(row, viewer)

private fun JdbcTransaction.hasMembership(row: ResultRow, viewer: Did?): Boolean =
    viewer != null &&
        !ClubMembers.select(ClubMembers.memberDid).where { (ClubMembers.clubDid eq row[Clubs.did]) and writtenIn(viewer) }.empty()

/** Those of [clubs], and [among] them, whose page [viewer] may open with its description: found ([shownClubRow]) and seen ([seesClub]). */
internal fun JdbcTransaction.openClubRows(clubs: Collection<String>, viewer: Did, among: Op<Boolean>): List<ResultRow> {
    val rows = Clubs.selectAll().where { (Clubs.did inList clubs) and among and clubNotTakenDown(Clubs.did) }.toList()
    val blocked = clubsInBlockWith(viewer, rows)
    val hidden = rows.filterNot { it[Clubs.metaPublic] }.map { it[Clubs.did] }
    val own =
        if (hidden.isEmpty()) emptySet()
        else
            ClubMembers.select(ClubMembers.clubDid)
                .where { (ClubMembers.clubDid inList hidden) and writtenIn(viewer) }
                .mapTo(mutableSetOf()) { it[ClubMembers.clubDid] }
    return rows.filter { it[Clubs.did] !in blocked && (it[Clubs.metaPublic] || it[Clubs.did] in own) }
}

/** The [ClubMembers] rows of [viewer] in clubs that wrote them a membership and haven't banned them, confirmed or not. */
internal fun writtenIn(viewer: Did): Op<Boolean> =
    (ClubMembers.memberDid eq viewer.value) and
        (ClubMembers.hasMembership eq true) and
        (ClubMembers.banned eq false) and
        not(bannedByLabel(ClubMembers.clubDid, ClubMembers.memberDid))

/**
 * The club [identifier] names, refused to [viewer] unless they may read what it holds: not found exactly as [club] says it ([shownClubRow],
 * so a viewer in a block can't tell it exists), then forbidden with [refusal] when [needFullAccess] and the AppView reads it only in part,
 * or when they're no confirmed member and, where [listedMayRead], aren't shown its listed members either ([showsListed]). Returns the row
 * and which of the two admitted them.
 */
private fun JdbcTransaction.requireClubShownTo(
    identifier: String,
    viewer: Did?,
    needFullAccess: Boolean,
    refusal: String,
    listedMayRead: Boolean = false,
): Pair<ResultRow, ClubAudience> {
    val row = shownClubRow(identifier, viewer) ?: throw clubNotFound(identifier)
    val audience = clubAudience(row, viewer, needFullAccess, listedMayRead) ?: notAllowed(refusal)
    return row to audience
}

/**
 * Which of the two admits [viewer] to what the club [row] holds, or null when neither does: none while [needFullAccess] and the AppView
 * reads it only in part, else a confirmed member, or, where [listedMayRead], a viewer shown its listed members ([showsListed]). The rule
 * [requireClubShownTo] refuses by and [readsDiscussion] asks, without the refusal.
 */
private fun JdbcTransaction.clubAudience(row: ResultRow, viewer: Did?, needFullAccess: Boolean, listedMayRead: Boolean): ClubAudience? =
    when {
        needFullAccess && row[Clubs.access] != ClubAccess.FULL -> null
        readsMembers(row, viewer) -> ClubAudience.MEMBERS
        listedMayRead && showsListed(row, viewer) -> ClubAudience.LISTED
        else -> null
    }

/**
 * Whether [viewer] reads the club's members, rules, feed, stats and discussions as a member: its `members` space admits only confirmed
 * members (Atmosphere Groups' `MembersSpaceFixed`).
 */
private fun JdbcTransaction.readsMembers(row: ResultRow, viewer: Did?): Boolean =
    viewer != null && isConfirmedMember(row[Clubs.did], viewer)

/**
 * Whether signed-in [viewer] is shown the club's listed members and their feed (clubs/club-membership): the club shows its members
 * ([Clubs.membersShown]) and isn't Private, so anyone may see it.
 */
private fun showsListed(row: ResultRow, viewer: Did?): Boolean = viewer != null && row[Clubs.membersShown] && row[Clubs.metaPublic]

/** Which members [audience] may see of [club]: every confirmed one, or only those listed there. */
private fun listedOnly(club: String, audience: ClubAudience): Op<Boolean> =
    when (audience) {
        ClubAudience.MEMBERS -> Op.TRUE
        ClubAudience.LISTED ->
            ClubMembers.memberDid inSubQuery ClubPrefsListed.select(ClubPrefsListed.did).where { ClubPrefsListed.clubDid eq club }
    }

/**
 * Those of [people] the club [row] may name to [viewer], who isn't a confirmed member, without telling them who is in it: anyone who lets
 * everyone mention them, and the members it lists to that viewer, as its member list does ([showsListed], [listedOnly]).
 */
private fun JdbcTransaction.nameableTo(row: ResultRow, viewer: Did?, people: Set<String>): Set<String> {
    if (people.isEmpty()) return emptySet()
    val club = row[Clubs.did]
    val listed =
        if (!showsListed(row, viewer)) emptySet()
        else
            ClubMembers.select(ClubMembers.memberDid)
                .where {
                    clubMembersShownTo(viewer, club) and (ClubMembers.memberDid inList people) and listedOnly(club, ClubAudience.LISTED)
                }
                .mapTo(mutableSetOf()) { it[ClubMembers.memberDid] }
    return openToAll(people) + listed
}

/**
 * Those of [served], the mentions that count in the description of the club [row], that may be links for [viewer] wherever they read it, on
 * its page or in their Inbox: to anyone but a confirmed member only people whom being named there tells nothing more of ([nameableTo]). One
 * left out says nothing of why.
 */
internal fun JdbcTransaction.nameableMentions(row: ResultRow, viewer: Did?, served: List<RichTextFacet>): List<RichTextFacet>? {
    if (readsMembers(row, viewer)) return served
    val people = served.flatMap { it.features }.mapNotNullTo(mutableSetOf()) { (it as? FacetFeature.Mention)?.did?.value }
    val nameable = nameableTo(row, viewer, people)
    return served
        .map { facet -> facet.copy(features = facet.features.filter { it !is FacetFeature.Mention || it.did.value in nameable }) }
        .filter { it.features.isNotEmpty() }
        .ifEmpty { null }
}

/** Whether [member] is a confirmed member of [club] ([membership]). */
internal fun JdbcTransaction.isConfirmedMember(club: String, member: Did): Boolean =
    !ClubMembers.select(ClubMembers.memberDid).where { membership(stringParam(club), stringParam(member.value)) }.empty()

/**
 * Those of [rows] in a block with [viewer], either way (clubs/club-search, clubs/club-invites): a block with the club's own account, or
 * with an owner, hides the club.
 */
private fun JdbcTransaction.clubsInBlockWith(viewer: Did, rows: List<ResultRow>): Set<String> {
    if (rows.isEmpty()) return emptySet()
    val clubs = rows.map { it[Clubs.did] }
    val owners =
        ClubMembers.select(ClubMembers.clubDid, ClubMembers.memberDid, ClubMembers.roles)
            // The roles are JSON, narrowed to those that may name an owner before each is read: a club can have thousands of members.
            .where { (ClubMembers.clubDid inList clubs) and (ClubMembers.hasMembership eq true) and mayHold(ClubRole.OWNER) }
            .filter { ClubRole.OWNER in rolesOf(it) }
            .map { it[ClubMembers.clubDid] to it[ClubMembers.memberDid] } + clubs.map { it to it }
    val blocking = blockedAmong(viewer.value, owners.map { it.second })
    return owners.filter { it.second in blocking }.map { it.first }.toSet()
}

private const val NOT_FOUND = "ClubNotFound"

/** The one key an athlete's invite inbox has (`org.atgrp.inbox`'s `literal:self`). */
private const val INBOX_KEY = "self"

/** The answer to a club that's unknown, taken down or in a block with the viewer: one answer, so none of those can be told apart. */
private fun clubNotFound(club: String) = XrpcError(HttpStatusCode.BadRequest.value, NOT_FOUND, "No such club: $club")

/** Both halves of a membership, and not banned (clubs/club-moderation: a banned member is a non-member everywhere). */
internal fun confirmedMember() =
    (ClubMembers.hasMembership eq true) and
        (ClubMembers.confirmed eq true) and
        (ClubMembers.banned eq false) and
        not(bannedByLabel(ClubMembers.clubDid, ClubMembers.memberDid))

/** Whether [roles] are an app's that reads the club, rather than a person's in it: `app` with at most `member` beside it. */
internal fun readsAsApp(roles: List<String>): Boolean = ClubRole.APP in roles && roles.all { it == ClubRole.APP || it == ClubRole.MEMBER }

/** A [ClubMembers] row's roles. */
internal fun rolesOf(row: ResultRow): List<String> = decodeStringList(row[ClubMembers.roles]).orEmpty()

/**
 * [club] as [viewer] may read its discussions (clubs/club-discussions), refused exactly as its feed is (clubs/club-feed): not found when
 * unknown, taken down or in a block with them, else `NotAllowed` while the AppView reads it only in part or they're no confirmed member.
 */
internal fun JdbcTransaction.requireDiscussionReader(club: String, viewer: Did?): ResultRow =
    requireClubShownTo(club, viewer, needFullAccess = true, refusal = "This club's discussions aren't shown to you").first

/** Whether [viewer] may read [club]'s discussions: [requireDiscussionReader] without the refusal. */
internal fun JdbcTransaction.readsDiscussion(club: String, viewer: Did?): Boolean =
    shownClubRow(club, viewer)?.let { clubAudience(it, viewer, needFullAccess = true, listedMayRead = false) != null } ?: false

/** The clubs whose discussions [viewer] may read: every one [readsDiscussion] says so of, in a few statements however many they're in. */
internal fun JdbcTransaction.discussionsReadBy(viewer: Did): List<String> {
    val rows =
        Clubs.selectAll()
            .where { (Clubs.did inSubQuery confirmedClubsOf(viewer)) and (Clubs.access eq ClubAccess.FULL) and clubNotTakenDown(Clubs.did) }
            .toList()
    return rows.map { it[Clubs.did] } - clubsInBlockWith(viewer, rows)
}

/** Who a club admitted to a read: a confirmed member, or a non-member shown its listed members (clubs/club-membership). */
internal enum class ClubAudience {
    MEMBERS,
    LISTED,
}

/**
 * Who [viewer] is to the club [row]'s events (clubs/club-events "Who may see events"), or null when refused: none while the AppView reads
 * it only in part; a confirmed member sees events, attendees and who went ([EventAudience.MEMBERS]); a signed-in viewer of a Public club
 * (its meta readable by anyone and not unlisted, as search tells) sees only its events ([EventAudience.PUBLIC]). The caller found the row
 * with [shownClubRow], which leaves out a club taken down or in a block with the viewer.
 */
internal fun JdbcTransaction.eventAudience(row: ResultRow, viewer: Did?): EventAudience? =
    when {
        row[Clubs.access] != ClubAccess.FULL -> null
        readsMembers(row, viewer) -> EventAudience.MEMBERS
        viewer != null && isPublicClub(row) -> EventAudience.PUBLIC
        else -> null
    }

/** Of [clubs], those whose events [viewer] may see: shown to them ([shownClubRow]) and admitting them ([eventAudience]). */
internal fun JdbcTransaction.clubsWithEventsShownTo(clubs: Collection<String>, viewer: Did?): Set<String> =
    clubs.distinct().filter { club -> shownClubRow(club, viewer)?.let { eventAudience(it, viewer) } != null }.toSet()

/** A club as a viewer may read its events, and how. */
internal data class EventReader(val club: ResultRow, val audience: EventAudience)

/** A Public club: its meta readable by anyone and its profile not unlisted. */
internal fun isPublicClub(row: ResultRow): Boolean = row[Clubs.metaPublic] && !row[Clubs.unlisted]

/**
 * [club] as [viewer] may see its events, and what reads as they do (its goals): [notFound] when it's hidden from them (by default not found
 * as the club's own queries say it), else `NotAllowed` with [refusal] when [eventAudience] refuses them, or when [membersOnly] and they're
 * no confirmed member.
 */
internal fun JdbcTransaction.requireEventReader(
    club: String,
    viewer: Did?,
    membersOnly: Boolean = false,
    refusal: String = "This club's events aren't shown to you",
    notFound: () -> Nothing = { throw clubNotFound(club) },
): EventReader {
    val row = shownClubRow(club, viewer) ?: notFound()
    val audience = eventAudience(row, viewer)?.takeIf { !membersOnly || it == EventAudience.MEMBERS }
    return EventReader(row, audience ?: notAllowed(refusal))
}

/** Whether [roles] own or administer a club: the roles that write its profile, stewardship application and goals. */
internal fun ownsOrAdmins(roles: Collection<String>): Boolean = ClubRole.runs(roles)

/**
 * The [ClubMembers] rows of [club]'s confirmed members that anything naming its members may show [viewer]: all but accounts the club took
 * down, whom only they themselves are shown as members (clubs/club-moderation). The one rule for its member list, the people its
 * description names and those an @ in its texts offers; each adds whom the viewer blocks and which members it lists.
 */
internal fun clubMembersShownTo(viewer: Did?, club: String): Op<Boolean> =
    (ClubMembers.clubDid eq club) and confirmedMember() and clubAccountServed(viewer, ClubMembers.clubDid, ClubMembers.memberDid)

/** Each member of [club] shown to [viewer] ([clubMembersShownTo]) among [accounts] with their roles, less apps that read it. */
internal fun JdbcTransaction.memberRoles(club: String, viewer: Did, accounts: Collection<String>): Map<String, List<String>> =
    ClubMembers.select(ClubMembers.memberDid, ClubMembers.roles)
        .where { clubMembersShownTo(viewer, club) and (ClubMembers.memberDid inList accounts) }
        .associate { it[ClubMembers.memberDid] to rolesOf(it) }
        .filterValues { !readsAsApp(it) }

/** The accounts that read [club] as an app ([readsAsApp]), which its member list leaves out. */
internal fun JdbcTransaction.appReadersOf(club: String): List<String> =
    ClubMembers.select(ClubMembers.memberDid, ClubMembers.roles)
        .where { (ClubMembers.clubDid eq club) and mayHold(ClubRole.APP) }
        .filter { readsAsApp(rolesOf(it)) }
        .map { it[ClubMembers.memberDid] }

/** Those who run [club] as its page ranks them to [viewer]: its owners, then admins, then moderators, the longest there first. */
internal fun JdbcTransaction.runnersOf(club: String, viewer: Did): List<String> =
    ClubMembers.select(ClubMembers.memberDid, ClubMembers.roles)
        .where {
            val runs = RUNNING_ROLES.map(::mayHold).reduce { any, role -> any or role }
            clubMembersShownTo(viewer, club) and runs
        }
        .orderBy(ClubMembers.joinedAt to SortOrder.ASC, ClubMembers.memberDid to SortOrder.ASC)
        .map { it[ClubMembers.memberDid] to highestRole(rolesOf(it)) }
        .sortedBy { (_, role) -> RUNNING_ROLES.indexOf(role) }
        .map { it.first }

/** That the [ClubMembers] row's roles, which are JSON, name [role]: a filter before they're read ([rolesOf]), which decides. */
private fun mayHold(role: String): Op<Boolean> = ClubMembers.roles like "%\"$role\"%"

/** The highest of [roles] that this app knows, or [ClubRole.MEMBER] when it knows none. */
internal fun highestRole(roles: Collection<String>): String = RUNNING_ROLES.firstOrNull { it in roles } ?: ClubRole.MEMBER

/** The roles that run a club, highest first. */
private val RUNNING_ROLES = listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR)

/** [viewer]'s roles in [club] while they're a confirmed member; empty otherwise. */
internal fun JdbcTransaction.confirmedRolesOf(club: String, viewer: Did): List<String> =
    ClubMembers.select(ClubMembers.roles)
        .where { membership(stringParam(club), stringParam(viewer.value)) }
        .singleOrNull()
        ?.let(::rolesOf)
        .orEmpty()

/** An `exists` for the outer query: [member] is a confirmed member of the club in [club]. */
internal fun confirmedMemberOf(club: Expression<String>, member: Expression<String>): Op<Boolean> =
    org.jetbrains.exposed.v1.core.exists(
        ClubMembers.select(ClubMembers.memberDid).where { membership(club, member) },
    )

/** The [ClubMembers] row of [member] in [club], while they're a confirmed member ([confirmedMember]). */
internal fun membership(club: Expression<String>, member: Expression<String>): Op<Boolean> =
    (ClubMembers.clubDid eq club) and (ClubMembers.memberDid eq member) and confirmedMember()

/** The clubs [viewer] is a confirmed member of, as [ClubMembers.clubDid]. */
internal fun confirmedClubsOf(viewer: Did): Query =
    ClubMembers.select(ClubMembers.clubDid).where { (ClubMembers.memberDid eq viewer.value) and confirmedMember() }

/** The club column [club] isn't taken down. */
internal fun clubNotTakenDown(club: Expression<String>): Op<Boolean> = not(labelled(club, LabelValues.TAKEDOWN))

/** Who a club admitted to its events (clubs/club-events). */
internal enum class EventAudience {
    /** A confirmed member: events, attendees, answers and who went. */
    MEMBERS,

    /** A signed-in non-member of a Public club: its events only. */
    PUBLIC,
}
