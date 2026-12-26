@file:Suppress("TooManyFunctions") // Every club write: as the athlete, and as the club through its session.

package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthErrorException
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.CursorPage
import io.github.solcott.activitytracker.atproto.xrpc.ServiceAuthAuthenticator
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.atproto.xrpc.collectPages
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.profile.NameChecks
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipApplicationRecord
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.CourseCrossing
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.GetCourseCrossings
import io.github.solcott.activitytracker.lexicon.app.GetInboxes
import io.github.solcott.activitytracker.lexicon.app.GetMembers
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.NotifyInbox
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.app.askedOf
import io.github.solcott.activitytracker.lexicon.app.jurisdictionFits
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.textsFit
import io.github.solcott.activitytracker.lexicon.atgrp.ASSIGN_ALL
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.CancelJoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.CheckAddress
import io.github.solcott.activitytracker.lexicon.atgrp.CheckGroupHandle
import io.github.solcott.activitytracker.lexicon.atgrp.ConfigRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ConfirmationRecord
import io.github.solcott.activitytracker.lexicon.atgrp.DeleteGroup
import io.github.solcott.activitytracker.lexicon.atgrp.DenyJoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.InviteRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.JoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.LeaveGroup
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.github.solcott.activitytracker.lexicon.atgrp.ListSpaceRecords
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ProvisionGroup
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.UpdateGroupHandle
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceRecordUri
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUpdate
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import io.ktor.client.HttpClient
import kotlin.time.Clock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A rule to write in its place: under [rkey], or a new one when null. */
data class ClubRuleWrite(val rkey: String?, val rule: RuleRecord)

/** What a new club starts as (clubs/club-hosting, design D3). */
@Suppress("ArrayInDataClass") // A draft is built once and handed over, never compared.
data class ClubDraft(
    /** The full handle, such as `lonepeak.clubs.example.com`. */
    val handle: String,
    val about: AboutRecord,
    /** A [JoinPolicy] value: the club is created with approval, and takes this once the AppView is admitted (design D2). */
    val joinPolicy: String,
    /** Whether the club's meta is public (Public or Unlisted); [ClubProfileRecord.unlisted] tells the two apart. */
    val metaPublic: Boolean,
    /** Written as the club at creation; its [ClubProfileRecord.membersShown] is the owner's "Show members to anyone". */
    val profile: ClubProfileRecord,
    /** The club's picture as a JPEG, uploaded as the club; null for none. */
    val avatar: ByteArray? = null,
    /** The header's cover photo as a JPEG, uploaded as the club; null for none. */
    val cover: ByteArray? = null,
)

/** A club's about and profile as the club holds them, for editing; [profile] is null for a club with none. */
data class ClubProfileEdit(val about: AboutRecord, val profile: ClubProfileRecord?)

/** The host refused [handle] for a new club: another account has it, or a group kept it as its address. Nothing was made. */
class ClubHandleTakenException(val handle: String) : Exception("$handle is taken")

/**
 * The athlete's session as [club] was granted before club discussions, so it can't create the club's discussion space or pin threads
 * (clubs/club-discussions): nothing was written, and they sign in as the club again.
 */
class ClubDiscussionScopeMissingException(val club: Did) : Exception("Sign in as $club again to manage its discussions")

/**
 * The athlete's session as [club] was granted before club events, so it can't create the club's events space or write events
 * (clubs/club-events): nothing was written, and they sign in as the club again.
 */
class ClubEventsScopeMissingException(val club: Did) : Exception("Sign in as $club again to manage its events")

/**
 * The athlete's session as [club] was granted before trail stewards, so it can't write the club's stewardship application or trail updates,
 * or create its trails space (clubs/trail-stewards): nothing was written, and they sign in as the club again.
 */
class ClubTrailsScopeMissingException(val club: Did) : Exception("Sign in as $club again to look after trails")

/**
 * The athlete's session as [club] was granted before club goals, so it can't write the club's goals (goals/club-goals): nothing was
 * written, and they sign in as the club again.
 */
class ClubGoalsScopeMissingException(val club: Did) : Exception("Sign in as $club again to set its goals")

/**
 * The athlete's session as [club] doesn't cover uploading photos ([AppScopes.CLUB_PHOTO_SCOPE]): it was granted before the app asked for
 * that, or their role as the club doesn't allow it. Nothing was uploaded, and they sign in as the club again.
 */
class ClubPhotosScopeMissingException(val club: Did) : Exception("Sign in as $club again to add photos")

/** [domain] doesn't point at the club yet, or isn't a domain the host takes as a handle: Manage club shows the record to add. */
class ClubDomainNotPointingException(val domain: String, cause: Throwable) : Exception("$domain doesn't point at the club yet", cause)

/**
 * An organization's application to look after trails (clubs/trail-stewards): an [area] (1e-7 degrees) or [subjects] (`feed.path` and
 * `feed.segment` URIs), or both, with who it is, its relationship to the land manager and an organization's contact.
 */
data class StewardshipApplicationDraft(
    val about: String,
    val relationship: String,
    val contact: String,
    val area: ClubArea? = null,
    val subjects: List<AtUri> = emptyList(),
    /** A land manager's jurisdiction ("Salt Lake County"), which it applies for in place of trails (clubs/organization-accounts). */
    val jurisdiction: String? = null,
) {
    /** The role asked for: a land manager's when it names a jurisdiction, else a steward's. */
    val role: String
        get() = if (jurisdiction != null) GrantRole.LAND_MANAGER else GrantRole.STEWARD

    /**
     * Whether Submit is offered: a land manager's jurisdiction, or trails or an area; and each text within the lexicon's limits and not
     * blank.
     */
    val isValid: Boolean
        get() =
            (jurisdiction?.let(ClubStewardshipApplicationRecord::jurisdictionFits) ?: (subjects.isNotEmpty() || area != null)) &&
                subjects.size <= ClubStewardshipApplicationRecord.MAX_SUBJECTS &&
                ClubStewardshipApplicationRecord.textsFit(about, relationship, contact)
}

/** The club host creates clubs only for people it has admitted (group-host 0.10's founders), and this athlete isn't one. */
class ClubHostClosedException : Exception("The club host creates clubs only for people it has admitted")

/**
 * The club host refused a change to the members space's policy (`MembersSpaceFixed`): on Atmosphere Groups `member` always reads and writes
 * there and nobody else reads it, so a club's members list is never shown to anyone outside it.
 */
class ClubMembersPrivateException(cause: Throwable) : Exception("The club host keeps the members list to members", cause)

/**
 * The athlete's club writes (clubs/club-hosting, clubs/club-membership, clubs/club-invites), never through the AppView:
 * - as themselves, through their own PDS: their invite inbox ([ensureInbox]), their half of a membership ([confirm], [unconfirm]), and
 *   asking the club's host to join ([requestJoin]), with service auth for the host;
 * - as the club, through its session ([GroupSessions]): about, config, profile, roles, rules, memberships, join requests and invites.
 *
 * Creating a club ([create]) is resumable: the club made by `provisionGroup` is remembered for the account until every step after it is
 * done, each step can be run again, so a retry finishes the same club rather than starting a second one.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress(
    "LongParameterList", // The account, its club sessions, OAuth and identity for the host, and local state.
    "LargeClass", // Every club write and host call as the athlete or as the club, each small.
)
class ClubRepository(
    private val clients: SessionClients,
    private val sessions: GroupSessions,
    private val oauth: OAuthClient,
    private val identity: IdentityResolver,
    private val http: HttpClient,
    private val db: AppDatabase,
    private val clock: Clock,
    private val config: AtprotoConfig,
) {
    private val names = NameChecks(clients)

    /**
     * [did]'s handle if it resolves back to [did], else null, also when the lookup fails: what a review shows for an account with no
     * profile.
     */
    suspend fun verifiedHandle(did: Did): Handle? = runSuspendCatching {
        identity.resolve(did.value).handle
    }
        .getOrNull()
        ?.takeUnless { it == Handle.INVALID }

    /**
     * The reservation a club's [name] falls under for someone else (identity/reserved-names): for [club], one the athlete manages, or a
     * club not made yet when null, which owns nothing. Null when none, or when the check fails.
     */
    suspend fun reservedName(name: String, club: Did?): String? = names.reservedFor(name, club)

    /** The signed-in athlete. */
    val athlete: Did
        get() = clients.did

    private val marks = ClubMarks(db, clients.did)

    /** Whether this session predates clubs and must sign in again to join, accept, invite or create (spaces/client-protocol). */
    val needsSignIn: Boolean
        get() = !clients.hasClubScopes

    /** The club invites, by URI, the athlete accepted or declined in this session, on any screen: none of them waits any more. */
    val answeredInvites: Flow<Set<String>>
        get() = inviteAnswers.map { it.accepted + it.declined }.distinctUntilChanged()

    private val inviteAnswers = MutableStateFlow(InviteAnswers())

    /**
     * The clubs the athlete finished joining (true) or left (false) in this session, on any screen. The AppView may still say that either
     * waits for them to finish joining (clubs/club-updates), until it has read both the club's members and their own confirmation. A club
     * they ask to join again is out of it, since its next approval does wait.
     */
    val membershipsHere: StateFlow<Map<Did, Boolean>>
        field = MutableStateFlow(emptyMap<Did, Boolean>())

    /** The athlete's own clubs, from the AppView, most recently joined first (clubs/club-page). */
    fun myClubsOutcome(): Flow<Outcome<List<ClubViewBasic>>> = outcomeFlow { myClubs() }

    /** [myClubsOutcome], once. */
    suspend fun myClubs(): List<ClubViewBasic> = clients.appView.query(GetClubs.method, GetClubs.Params(limit = MY_CLUBS)).clubs

    /** [club] (a DID or handle) as the athlete may see it. A club the AppView can't read loads as unavailable, not as a failure. */
    fun clubOutcome(club: String): Flow<Outcome<ClubView>> = outcomeFlow { club(club) }

    /**
     * [club] (a DID or handle) as the athlete may see it, once. A club the AppView has never heard of (one on another host, opened by a
     * link) is named to it with `notifyClub` and asked for once more (design D4); one it still can't read comes back unavailable. A name
     * that isn't an account stays `ClubNotFound`.
     */
    suspend fun club(club: String): ClubView = getClubOrNull(club) ?: introduce(club)

    /**
     * Who a race's [course] crosses (segments/trail-updates): the land managers and stewards whose grants cover its segments, each with the
     * segments it covers in course order, land managers first. Edit event's Course closures sheet names them. A course over
     * [GetCourseCrossings.MAX_COURSE] segments is asked for its first ones only; an empty course crosses no one.
     */
    suspend fun courseCrossings(course: List<AtUri>): List<CourseCrossing> {
        if (course.isEmpty()) return emptyList()
        val asked = course.distinct().take(GetCourseCrossings.MAX_COURSE)
        return clients.appView.query(GetCourseCrossings.method, GetCourseCrossings.Params(asked)).crossings
    }

    /** Names [club] to the AppView and asks again; a name that isn't an account keeps the AppView's `ClubNotFound`. */
    private suspend fun introduce(club: String): ClubView {
        val named = runSuspendCatching { identity.resolve(club) }.getOrNull() ?: return getClub(club)
        runSuspendCatching { notifyAppView(named.did) }
        return getClubOrNull(named.did.value) ?: unavailableClub(named.did, named.handle)
    }

    private suspend fun getClub(club: String): ClubView = clients.appView.query(GetClub.method, GetClub.Params(club)).club

    private suspend fun getClubOrNull(club: String): ClubView? =
        try {
            getClub(club)
        } catch (e: XrpcException) {
            if (e.error != GetClub.CLUB_NOT_FOUND) throw e
            null
        }

    /**
     * The first [limit] of [club]'s confirmed members, owners and admins first; none when the club doesn't show its members to the athlete
     * (clubs/club-membership).
     */
    suspend fun members(club: Did, limit: Int, actors: List<Did>? = null): List<ClubMemberView> =
        try {
            clients.appView.query(GetMembers.method, GetMembers.Params(club, limit = limit, actors = actors)).members
        } catch (e: XrpcException) {
            if (e.error != NOT_ALLOWED) throw e
            emptyList()
        }

    /**
     * Every confirmed member of [club] the athlete may see, owners and admins first, read a page at a time up to [MAX_MEMBER_PAGES] pages;
     * none when the club doesn't show its members to the athlete (clubs/club-membership).
     */
    suspend fun allMembers(club: Did): List<ClubMemberView> =
        try {
            collectPages(MAX_MEMBER_PAGES) { cursor ->
                val page = clients.appView.query(GetMembers.method, GetMembers.Params(club, limit = MEMBERS_PAGE, cursor = cursor))
                CursorPage(page.members, page.cursor)
            }
        } catch (e: XrpcException) {
            if (e.error != NOT_ALLOWED) throw e
            emptyList()
        }

    /** The DIDs [club] banned, for its owners, admins and moderators (clubs/club-moderation); none for anyone else. */
    suspend fun bannedMembers(club: Did): Set<Did> =
        try {
            clients.appView.query(GetMembers.method, GetMembers.Params(club, limit = BANNED_LISTED, banned = true)).members.mapTo(
                mutableSetOf(),
            ) {
                it.actor.did
            }
        } catch (e: XrpcException) {
            if (e.error != NOT_ALLOWED) throw e
            emptySet()
        }

    /** The athlete's pending invite from [club], or null ([invites]). */
    suspend fun inviteFrom(club: Did): ClubInvite? = invites().firstOrNull { it.club.did == club }

    /**
     * Whether the athlete asked to join [club] and hasn't heard back. The host gives a requester no read of their own request, so this
     * account remembers it from [requestJoin] until it's cancelled, admitted or the athlete leaves; a denied request stays Requested until
     * they cancel it (clubs/club-membership).
     */
    suspend fun hasRequested(club: Did): Boolean = club.value in marks.requests()

    /**
     * The clubs the athlete asked to join and isn't in yet, for the Clubs tab's Pending rows. A club that admitted them, or that the
     * AppView no longer serves them, is forgotten.
     */
    suspend fun requestedClubs(): List<ClubViewBasic> {
        val asked = marks.requests()
        if (asked.isEmpty()) return emptyList()
        val views =
            asked.toList().chunked(GetClubViews.MAX_CLUBS).flatMap { dids ->
                clients.appView.query(GetClubViews.method, GetClubViews.Params(dids.map(::Did))).clubs
            }
        val waiting = views.filter { it.viewer?.member != true }
        val kept = waiting.mapTo(HashSet()) { it.did.value }
        if (kept != asked) marks.saveRequests(kept)
        return waiting.sortedBy { asked.indexOf(it.did.value) }
    }

    /** Up to [NEARBY] public clubs nearest [point] (clubs/club-search), for the Clubs tab's Near you. */
    suspend fun nearby(point: GeoPoint): List<ClubViewBasic> {
        val near = SearchClubs.Params(lat = point.lat.toE7(), lng = point.lng.toE7(), limit = NEARBY)
        return clients.appView.query(SearchClubs.method, near).clubs
    }

    /**
     * A page of public, listed clubs (clubs/club-search) matching [query] (a name or handle; blank for any), in [sport] when given, and
     * nearest [near] first when given.
     */
    suspend fun searchPage(query: String, sport: String?, near: GeoPoint?, cursor: String?): Outcome<Page<ClubViewBasic, Unit>> =
        outcomeOf {
            val params =
                SearchClubs.Params(
                    q = query.trim().take(SearchClubs.MAX_Q_LENGTH).ifEmpty { null },
                    sports = sport?.let(::listOf),
                    lat = near?.lat?.toE7(),
                    lng = near?.lng?.toE7(),
                    cursor = cursor,
                )
            clients.appView.query(SearchClubs.method, params).let { pageOf(it.clubs, it.cursor) }
        }

    /** The athlete's pending invites, newest first ([invites]). */
    fun invitesOutcome(): Flow<Outcome<List<ClubInvite>>> = outcomeFlow { invites() }

    /**
     * The athlete's pending and declined invites, newest first, as the Inbox lists them ([inbox]), updated as they answer invites on any
     * screen.
     */
    fun inboxOutcome(): Flow<Outcome<ClubInvites>> =
        combine(outcomeFlow { inbox() }, inviteAnswers) { outcome, answers -> outcome.mapData { answers.applyTo(it) } }

    /** The athlete's pending invites, newest first: those in [inbox] they haven't declined. */
    suspend fun invites(): List<ClubInvite> = inbox().pending

    /**
     * The invites in the athlete's inbox (clubs/club-invites): each writer's `org.atgrp.invite`s, leaving out lapsed ones, accepted ones
     * and those from clubs the AppView doesn't serve them (blocked, or gone), split into pending and declined. An inbox that doesn't exist
     * yet is made, so the first visit to Clubs or the Inbox leaves one for clubs to write to, and has no invites.
     */
    suspend fun inbox(): ClubInvites {
        val inbox = spaceOf(clients.did, Nsid.ATGRP_INBOX)
        val now = clock.now()
        val hidden = marks.acceptedInvites()
        val declined = marks.declinedInvites()
        val pending =
            inboxWriters(inbox).flatMap { club ->
                val records =
                    (clients.spaces.listAllRecords(inbox, club, Nsid.ATGRP_INVITE, INVITE_PAGE) as? SpaceRead.Found)?.value.orEmpty()
                records.mapNotNull { record ->
                    val invite = record.value?.let { AtJson.decodeOrNull(InviteRecord.serializer(), it) }
                    val uri = inbox.record(club, Nsid.ATGRP_INVITE, record.rkey).value
                    invite
                        ?.takeIf { it.expiresAt?.let { expiry -> expiry > now } ?: true }
                        ?.takeIf { uri !in hidden }
                        ?.let { Pending(club, record.rkey, uri, it) }
                }
            }
        val clubs =
            pending
                .map { it.club }
                .distinct()
                .chunked(GetClubViews.MAX_CLUBS)
                .flatMap { dids -> clients.appView.query(GetClubViews.method, GetClubViews.Params(dids)).clubs }
                .associateBy { it.did }
        val invites =
            pending
                .sortedByDescending { it.invite.createdAt }
                .mapNotNull { p -> clubs[p.club]?.let { ClubInvite(it, p.uri, p.rkey, p.invite.message, p.invite.expiresAt) } }
        val (wasDeclined, waiting) = invites.partition { it.uri in declined }
        return ClubInvites(pending = waiting, declined = wasDeclined)
    }

    /** The clubs that wrote to the athlete's [inbox]; none when it can't be read, and none after making it when it doesn't exist yet. */
    private suspend fun inboxWriters(inbox: SpaceUri): List<Did> =
        when (val read = clients.spaces.listWriters(inbox)) {
            is SpaceRead.Found -> {
                announceInbox(inbox)
                read.value.filterIsInstance<SpaceUpdate.RepoWrite>().map { it.repo }.distinct() - clients.did
            }
            SpaceRead.NotFound -> {
                announceInbox(ensureInbox())
                emptyList()
            }
            SpaceRead.NoAccess -> emptyList()
        }

    /** Whether the AppView heard of the athlete's inbox from this session ([announceInbox]). */
    private var inboxAnnounced = false

    /**
     * Tells the AppView the athlete has [inbox] (clubs/club-records), so club managers choosing whom to invite see they can receive one;
     * once a session after it succeeds. A failure is only logged-and-dropped here: the next read of the inbox tries again.
     */
    private suspend fun announceInbox(inbox: SpaceUri) {
        if (inboxAnnounced) return
        runSuspendCatching { clients.appView.procedure(NotifyInbox.method, NotifyInbox.Input(inbox)) }.onSuccess { inboxAnnounced = true }
    }

    /**
     * Those of [athletes] who told the AppView they have an invite inbox (clubs/club-invites), asked in batches of [GetInboxes.MAX_ACTORS]
     * as a manager of [club]; null when any batch fails, so Invite people offers Invite rather than guessing.
     */
    suspend fun inboxesAmong(club: Did, athletes: List<Did>): Set<Did>? = runSuspendCatching {
        athletes.distinct().chunked(GetInboxes.MAX_ACTORS).flatMapTo(HashSet()) { batch ->
            clients.appView.query(GetInboxes.method, GetInboxes.Params(club, actors = batch)).inboxes
        }
    }
        .getOrNull()

    /** An invite read from the inbox, before its club's view is known. */
    private class Pending(val club: Did, val rkey: String, val uri: String, val invite: InviteRecord)

    /**
     * Accepts [invite] (clubs/club-invites): joins with it, which admits under any join policy ([requestJoin] writes the confirmation), and
     * hides it from the invites list once answered. A host that only takes it as a request leaves the athlete requested ([hasRequested]),
     * which the club page then shows in place of the invite, so it isn't offered again. Throws when the club refuses it (revoked, lapsed),
     * leaving it listed. Returns the host's answer.
     */
    suspend fun acceptInvite(invite: ClubInvite): String {
        val status = requestJoin(invite.club.did, invite = invite.uri).status
        if (status == RequestJoin.Status.ADMITTED || status == RequestJoin.Status.PENDING) {
            marks.acceptInvite(invite.uri)
            inviteAnswers.update { it.copy(accepted = it.accepted + invite.uri, declined = it.declined - invite.uri) }
        }
        return status
    }

    /**
     * Declines [invite]: moves it to this account's declined invites, which the Inbox folds away and can still accept. The athlete can't
     * delete a club's record from their inbox with the participation scope, so it stays there, unanswered, until it lapses or the club
     * revokes it.
     */
    suspend fun declineInvite(invite: ClubInvite) {
        marks.declineInvite(invite.uri)
        inviteAnswers.update { it.copy(declined = it.declined + invite.uri) }
    }

    /** The signed-in athlete's own `org.atgrp.inbox`, writable by anyone and readable by them, made once (clubs/club-invites). */
    suspend fun ensureInbox(): SpaceUri = clients.spaces.createSpace(Nsid.ATGRP_INBOX, SELF, SpacePolicy.Member(publicWrite = true)).uri

    /**
     * The handle suffix new clubs take on the app's group host (such as `.clubs.example.com`), from its `describeServer`; null when no host
     * is configured or it doesn't answer, when Create club can't make one.
     */
    suspend fun clubHandleDomain(): String? {
        val host = config.groupHostUrl ?: return null
        return runSuspendCatching { XrpcClient(http, host).query(DescribeServer.method, NoParams).availableUserDomains.firstOrNull() }
            .getOrNull()
            ?.let { if (it.startsWith('.')) it else ".$it" }
    }

    /**
     * Whether [handle] (`lonepeak.clubs.example.com`) is free for a new club on the app's group host, from its `checkAddress`; null when no
     * host is configured, or it can't say (another host's release, no answer), when only creating tells.
     */
    suspend fun clubHandleAvailable(handle: String): Boolean? {
        val host = config.groupHostUrl ?: return null
        return runSuspendCatching { XrpcClient(http, host).query(CheckAddress.method, CheckAddress.Params(handle)).available }.getOrNull()
    }

    /**
     * Creates [draft] on the app's group host ([create]); throws when none is configured, and [ClubHandleTakenException] when its handle is
     * taken.
     */
    suspend fun create(draft: ClubDraft): Did = create(checkNotNull(config.groupHostUrl) { "No group host is configured" }, draft)

    /** Places matching [query] in the AppView's region (design D10); throws with `PlaceSearchUnavailable` when it has no geocoder. */
    suspend fun searchPlaces(query: String): SearchPlaces.Output =
        clients.appView.query(SearchPlaces.method, SearchPlaces.Params(query.trim().take(SearchPlaces.MAX_Q_LENGTH)))

    /**
     * Creates a club at [hostUrl] (design D2): provisions it with this app's session, writes the owner tier, its club space, its discussion
     * space (clubs/club-discussions), its events space (clubs/club-events) and profile, has the AppView admitted as reader, then takes
     * [ClubDraft.joinPolicy] and confirms the creator's membership. Returns the club's DID. Every step after provisioning can run again, so
     * a retry finishes the same club.
     */
    suspend fun create(hostUrl: String, draft: ClubDraft): Did {
        val begun = pendingCreate(draft.handle)
        val club = begun ?: provision(hostUrl, draft)
        writeRoles(club)
        createClubSpace(club, draft)
        createDiscussionSpace(club)
        createEventsSpace(club)
        // Photos are uploaded as the club, each time a retry gets here, and named by the records that show them.
        val avatar = draft.avatar?.let { bytes -> sessions.uploadPhoto(club, bytes, JPEG) }
        // A retry's name and description may be edited since, or never have been written past what the host took.
        if (avatar != null || begun != null) setAbout(club, draft.about.copy(avatar = avatar ?: draft.about.avatar))
        val cover = draft.cover?.let { bytes -> sessions.uploadPhoto(club, bytes, JPEG) }
        // A Private club never shows its members to non-members.
        val profile =
            draft.profile.copy(cover = cover ?: draft.profile.cover, membersShown = draft.profile.membersShown?.takeIf { draft.metaPublic })
        putAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, SELF, ClubProfileRecord.serializer(), profile)
        admitAppView(club)
        if (draft.joinPolicy != JoinPolicy.APPROVAL) setConfig(club, ConfigRecord(draft.joinPolicy))
        confirm(club)
        db.keyValue().delete(pendingKey(draft.handle))
        return club
    }

    /** Asks [club]'s host to let the athlete in (with [invite] from their inbox, under any policy), and confirms at once if admitted. */
    suspend fun requestJoin(club: Did, invite: String? = null, message: String? = null): RequestJoin.Output {
        val answer = asMember(club) { it.procedure(RequestJoin.method, RequestJoin.Input(club, invite = invite, message = message)) }
        if (answer.status == RequestJoin.Status.ADMITTED) confirm(club)
        val pending = answer.status == RequestJoin.Status.PENDING
        if (pending) membershipsHere.update { it - club }
        marks.setRequested(club, pending)
        notifyAppView(club)
        return answer
    }

    /** Withdraws the athlete's request to join [club]. One the host no longer holds (denied, or admitted meanwhile) counts as withdrawn. */
    suspend fun cancelJoinRequest(club: Did) {
        try {
            asMember(club) { it.procedure(CancelJoinRequest.method, CancelJoinRequest.Input(club)) }
        } catch (e: XrpcException) {
            if (e.status != NOT_FOUND && !e.error.endsWith("NotFound")) throw e
        }
        marks.setRequested(club, false)
    }

    /** Leaves [club]: the host deletes the membership, and the athlete's confirmation goes too (clubs/club-membership). */
    suspend fun leave(club: Did) {
        asMember(club) { it.procedure(LeaveGroup.method, LeaveGroup.Input(club)) }
        unconfirm(club)
        sessions.drop(club)
        marks.setRequested(club, false)
    }

    /**
     * Deletes [club] at its host, for an owner (task 6.10): its account, repo and spaces go, and the host refuses anyone without
     * `group.configure`. Then this device forgets its session as the club, the invites it sent and any request, and the athlete's own
     * confirmation, best effort, since the members space it named is gone.
     */
    suspend fun delete(club: Did) {
        asMember(club) { it.procedure(DeleteGroup.method, DeleteGroup.Input(club)) }
        sessions.drop(club, revoke = false)
        db.keyValue().delete(sentKey(club))
        marks.setRequested(club, false)
        runSuspendCatching { unconfirm(club) }
    }

    /** The athlete's half of a membership in [club]: their `org.atgrp.confirmation` in its members space. */
    suspend fun confirm(club: Did) {
        val record = AtJson.encodeToJsonElement(ConfirmationRecord.serializer(), ConfirmationRecord(clock.now()))
        clients.spaces.putRecord(spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_CONFIRMATION, SELF, record)
        membershipsHere.update { it + (club to true) }
        notifyAppView(club)
    }

    suspend fun unconfirm(club: Did) {
        clients.spaces.deleteRecord(spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_CONFIRMATION, SELF)
        membershipsHere.update { it + (club to false) }
    }

    // As the club.

    suspend fun setAbout(club: Did, about: AboutRecord) =
        putAsClub(club, spaceOf(club, Nsid.ATGRP_META), Nsid.ATGRP_ABOUT, SELF, AboutRecord.serializer(), about)

    suspend fun setConfig(club: Did, config: ConfigRecord) =
        putAsClub(club, spaceOf(club, Nsid.ATGRP_META), Nsid.ATGRP_CONFIG, SELF, ConfigRecord.serializer(), config)

    suspend fun setProfile(club: Did, profile: ClubProfileRecord) =
        putAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, SELF, ClubProfileRecord.serializer(), profile)

    /**
     * Names [org] as the organization account [club] is staff of in its profile (clubs/organization-accounts), or, with null, names none;
     * the link counts once the account's own record names the club too, and the AppView hears of a change at once. Leaves a profile already
     * saying so as it is. False when the club has no profile to name it in; [GroupSessionRefusedException] when this device holds no
     * session as the club.
     */
    suspend fun nameOrganization(club: Did, org: Did?): Boolean {
        val profile = editableProfile(club).profile ?: return false
        if (profile.org != org) {
            setProfile(club, profile.copy(org = org))
            notifyAppView(club)
        }
        return true
    }

    /**
     * Stops [club]'s profile naming [org], when it does: the organization chose another club or none. A club with no profile names no one,
     * so there is nothing to do; [GroupSessionRefusedException] when this device holds no session as the club.
     */
    suspend fun unnameOrganization(club: Did, org: Did) {
        val profile = editableProfile(club).profile ?: return
        if (profile.org == org) {
            setProfile(club, profile.copy(org = null))
            notifyAppView(club)
        }
    }

    suspend fun setRole(club: Did, key: String, role: RoleRecord) =
        putAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_ROLE, key, RoleRecord.serializer(), role)

    /** Writes [rule] under [rkey], a new TID by default. Returns its rkey. */
    suspend fun putRule(club: Did, rule: RuleRecord, rkey: String = Tid.next(clock)): String {
        putAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_RULE, rkey, RuleRecord.serializer(), rule)
        return rkey
    }

    suspend fun deleteRule(club: Did, rkey: String) = deleteAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_RULE, rkey)

    /**
     * Gives [member] [roles] (always with `member`): admits someone waiting, or changes a member's roles, within the caller's `canAssign`.
     */
    suspend fun setMembership(club: Did, member: Did, roles: List<String>) {
        val all = (roles + ClubRole.MEMBER).distinct()
        putAsClub(
            club,
            spaceOf(club, Nsid.ATGRP_MEMBERS),
            Nsid.ATGRP_MEMBERSHIP,
            member.value,
            MembershipRecord.serializer(),
            MembershipRecord(all, createdAt = clock.now()),
        )
    }

    /** Puts [member] out of [club] by deleting their membership. */
    suspend fun removeMember(club: Did, member: Did) =
        deleteAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_MEMBERSHIP, member.value)

    /** Every pending join request, read live from the host: the AppView never stores them. */
    suspend fun joinRequests(club: Did): List<JoinRequest> =
        sessions.call(club) { client ->
            collectPages { cursor ->
                val page = client.query(ListJoinRequests.method, ListJoinRequests.Params(ListJoinRequests.MAX_LIMIT, cursor = cursor))
                CursorPage(page.requests, page.cursor)
            }
        }

    suspend fun denyJoinRequest(club: Did, member: Did) {
        sessions.call(club) { it.procedure(DenyJoinRequest.method, DenyJoinRequest.Input(member)) }
    }

    /**
     * Invites [invitee] into [club]: an `org.atgrp.invite` written as the club into their inbox, with [message] cut to the record's
     * [InviteRecord.MAX_MESSAGE_GRAPHEMES]. Returns its URI for revoking. Nothing asks first whether their inbox exists: their PDS answers
     * anyone its policy refuses `SpaceNotFound`, whether or not it does, so a missing inbox and one that exists read alike, and the club's
     * host stores the invite and answers 200 either way. An invite to someone who never opened Clubs looks sent and never arrives; only a
     * host that refuses the write with `SpaceNotFound` makes it [ClubInboxMissingException].
     */
    suspend fun invite(club: Did, invitee: Did, message: String? = null): String {
        val rkey = Tid.next(clock)
        val inbox = spaceOf(invitee, Nsid.ATGRP_INBOX)
        val text = publishedText(message, InviteRecord.MAX_MESSAGE_GRAPHEMES)
        val record = InviteRecord(clock.now(), message = text)
        try {
            putAsClub(club, inbox, Nsid.ATGRP_INVITE, rkey, InviteRecord.serializer(), record)
        } catch (e: XrpcException) {
            // A host that does check the inbox says so here.
            throw if (e.error == SpaceErrors.SPACE_NOT_FOUND) ClubInboxMissingException(invitee) else e
        }
        return inbox.record(club, Nsid.ATGRP_INVITE, rkey).value
    }

    /**
     * Invites [invitee] into [club] ([invite]) and remembers it on this account for [sentInvites]. Throws [ClubInboxMissingException] when
     * their host says they have no inbox yet.
     */
    suspend fun invite(club: Did, invitee: ProfileViewBasic, message: String?): SentClubInvite {
        val uri = invite(club, invitee.did, message)
        val sent = SentClubInvite(invitee, uri.substringAfterLast('/'), clock.now())
        saveSent(club, sentInvites(club).filterNot { it.invitee.did == invitee.did } + sent)
        return sent
    }

    /** The invites this account sent as [club] and hasn't revoked, newest first. */
    suspend fun sentInvites(club: Did): List<SentClubInvite> =
        db.keyValue().get(sentKey(club))?.let { AtJson.decodeOrNull(SENT_INVITES, it) }.orEmpty().sortedByDescending { it.sentAt }

    /** Revokes [sent]: deletes it from the invitee's inbox, so it admits no one, and forgets it. One already gone counts as revoked. */
    suspend fun revokeInvite(club: Did, sent: SentClubInvite) {
        try {
            revokeInvite(club, sent.invitee.did, sent.rkey)
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SPACE_NOT_FOUND && e.status != NOT_FOUND) throw e
        }
        saveSent(club, sentInvites(club).filterNot { it.rkey == sent.rkey })
    }

    suspend fun revokeInvite(club: Did, invitee: Did, rkey: String) =
        deleteAsClub(club, spaceOf(invitee, Nsid.ATGRP_INBOX), Nsid.ATGRP_INVITE, rkey)

    private suspend fun saveSent(club: Did, sent: List<SentClubInvite>) {
        db.keyValue().put(KeyValueEntity(sentKey(club), AtJson.encodeToString(SENT_INVITES, sent.takeLast(MAX_SENT_INVITES))))
    }

    private fun sentKey(club: Did) = "club_invites_sent.${clients.did.value}.${club.value}"

    /** Whether this account holds a session as [club], so it can write as the club (invite, manage). */
    suspend fun canActAs(club: Did): Boolean = sessions.has(club)

    /**
     * Whether the athlete's session as [club] may upload its photos: false for one granted before the app asked for that, or with none,
     * when adding one asks them to sign in as the club again.
     */
    suspend fun canUploadPhotos(club: Did): Boolean = sessions.canUploadPhotos(club)

    /**
     * Drops this device's session as [club] once the athlete no longer holds a role that acts as it (clubs/club-hosting "Stepping down ends
     * acting as the club"): another owner's change, or stepping down elsewhere. The host already limits the session to their roles and ends
     * their app passwords and group tokens. [roles], as the AppView serves them, only says when to ask: it may lag a new role, so the
     * session goes only when the host itself refuses it what every role acting as the club may do, and is revoked there too.
     */
    suspend fun dropSessionIfSteppedDown(club: Did, roles: List<String>) {
        if (roles.any { it in ClubRole.MANAGERS } || !sessions.has(club)) return
        // Refused, the session is dropped and revoked as the call fails ([GroupSessions.call]).
        runSuspendCatching { sessions.call(club) { it.query(ListJoinRequests.method, ListJoinRequests.Params(limit = 1)) } }
    }

    // Managing a club (clubs/club-page "Managing a club").

    /**
     * [club]'s pending join requests ([joinRequests]), oldest first, each with who asked; one the AppView can't name goes by their verified
     * handle, or by [Handle.INVALID] when they have none, never by their DID.
     */
    suspend fun joinRequestViews(club: Did): List<ClubJoinRequest> {
        val appView = Did(clients.managingApp().substringBefore('#'))
        return joinRequests(club)
            .filter { it.member != appView }
            .sortedBy { it.createdAt }
            .map { request ->
                val profile = runSuspendCatching {
                    clients.appView.query(GetProfile.method, GetProfile.Params(request.member.value))
                }
                    .getOrNull()
                val basic =
                    profile?.let { ProfileViewBasic(did = it.did, handle = it.handle, displayName = it.displayName, avatar = it.avatar) }
                        ?: ProfileViewBasic(did = request.member, handle = verifiedHandle(request.member) ?: Handle.INVALID)
                ClubJoinRequest(basic, request.message, request.createdAt)
            }
    }

    /** Admits [member], who asked to join, as a plain member. */
    suspend fun approve(club: Did, member: Did) = setMembership(club, member, emptyList())

    /**
     * Saves the club's name and description in its `org.atgrp.about`, keeping its avatar and website: the record is read as the club holds
     * it, since a view serves the avatar only as a URL, never its blob.
     */
    suspend fun saveAbout(club: Did, current: ClubView, name: String, description: String) {
        val held = heldAbout(club)
        val about =
            (held ?: AboutRecord(displayName = "", website = current.website)).copy(
                displayName = name.trim(),
                description = description.trim().ifEmpty { null },
            )
        setAbout(club, about)
        notifyAppView(club)
    }

    /**
     * The club's about and profile as the club holds them (clubs/club-page "Managing a club"), read through its session, for editing in
     * place: what a view serves leaves out the photos' blobs and the exact home. A club with no profile record comes back without one.
     */
    suspend fun editableProfile(club: Did): ClubProfileEdit {
        val about = heldAbout(club)
        val profile = heldProfile(club)
        return ClubProfileEdit(about ?: AboutRecord(club.value), profile)
    }

    /**
     * Whom and what an @ and [q] after it suggest in the description of [club], or of one still being made for null (feed/mentions). [q] is
     * what the athlete is typing, so nothing keeps or logs it.
     */
    suspend fun mentionSuggestions(club: Did?, q: String): GetMentionSuggestions.Output =
        clients.appView.query(
            GetMentionSuggestions.method,
            GetMentionSuggestions.Params(q = GetMentionSuggestions.askedOf(q), club = club, clubText = "description"),
        )

    /**
     * Saves an edited [about] and [profile] (clubs/club-page "Managing a club"). A new [avatar] or [cover] (JPEG) is uploaded as the club
     * and replaces the one the record names; null keeps what [about] and [profile] already name.
     *
     * The two records are in spaces of their own, which no one call writes together, so a save is kept whole here: only a record that
     * changed is written, a failed write is settled ([settle]), and leaving the page doesn't stop it between the two.
     */
    suspend fun saveProfile(club: Did, about: AboutRecord, profile: ClubProfileRecord, avatar: ByteArray?, cover: ByteArray?) {
        val avatarBlob = avatar?.let { bytes -> sessions.uploadPhoto(club, bytes, JPEG) }
        val coverBlob = cover?.let { bytes -> sessions.uploadPhoto(club, bytes, JPEG) }
        val edit =
            ClubProfileEdit(
                if (avatarBlob != null) about.copy(avatar = avatarBlob) else about,
                if (coverBlob != null) profile.copy(cover = coverBlob) else profile,
            )
        val heldAbout = heldAbout(club)
        val heldProfile = heldProfile(club)
        withContext(NonCancellable) {
            runSuspendCatching {
                // The profile first: it is the one a role may lack, and refused it leaves nothing to undo.
                if (edit.profile != heldProfile) setProfile(club, checkNotNull(edit.profile))
                if (edit.about != heldAbout) setAbout(club, edit.about)
            }
                .onFailure { if (!settle(club, edit, heldProfile)) throw it }
            notifyAppView(club)
        }
    }

    /**
     * After a write of [edit] failed: true when both records are at the host all the same (only an answer was lost), else false with the
     * profile put back to [before] if it was written, so no half of the edit stays. With the host out of reach nothing can be read or put
     * back; the form keeps the edit, and saving again finishes it.
     */
    private suspend fun settle(club: Did, edit: ClubProfileEdit, before: ClubProfileRecord?): Boolean = runSuspendCatching {
        val profileWritten = heldProfile(club) == edit.profile
        if (profileWritten && heldAbout(club) == edit.about) return@runSuspendCatching true
        if (profileWritten && edit.profile != before) {
            if (before != null) setProfile(club, before) else deleteAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, SELF)
        }
        false
    }
        .getOrDefault(false)

    /**
     * Takes [visibility] (a [ClubVisibility] value; design D7): Public and Unlisted have `meta` and the club space read by anyone, Private
     * by the club's roles only, and the profile's `unlisted` tells Public from Unlisted. Each space keeps its other grants. The members
     * space is never touched: the host keeps it to members whatever the club's visibility (`MembersSpaceFixed`).
     */
    suspend fun saveVisibility(club: Did, visibility: String) {
        val public = visibility != ClubVisibility.PRIVATE
        val profile = heldProfile(club)
        // Unlisted is marked on the profile: without one the club would be public and listed, so nothing is changed (Settings offers it
        // only with a profile).
        require(profile != null || visibility != ClubVisibility.UNLISTED) { "$club has no profile to mark Unlisted" }
        setPublicRead(club, spaceOf(club, Nsid.ATGRP_META), public)
        setPublicRead(club, spaceOf(club, Nsid.SPACE_CLUB), public)
        // Going Private also turns off showing members, so a club made public again doesn't reopen its list unasked.
        val shown = profile?.membersShown?.takeIf { public }
        if (profile != null)
            setProfile(club, profile.copy(unlisted = (visibility == ClubVisibility.UNLISTED).takeIf { it }, membersShown = shown))
        notifyAppView(club)
    }

    /**
     * Turns the club's "Show members to anyone" on or off (clubs/club-membership): the profile's `membersShown`, by which the AppView lists
     * to signed-in non-members the members who chose to be listed. The members space itself stays members-only. Needs a profile.
     */
    suspend fun saveMembersShown(club: Did, shown: Boolean) {
        val profile =
            checkNotNull(heldProfile(club)) {
                "$club has no profile to show members on"
            }
        setProfile(club, profile.copy(membersShown = shown.takeIf { it }))
        notifyAppView(club)
    }

    /**
     * Turns discussions on for [club], created before them (clubs/club-discussions "Admins turn discussions on for an existing club"):
     * makes its discussion space, read only by its roles, and has the club tell the AppView, which starts syncing it at once. A club
     * session granted before discussions is refused first ([ClubDiscussionScopeMissingException]), creating nothing: the admin signs in as
     * the club again. Running it again on a club that has the space changes nothing.
     */
    suspend fun turnOnDiscussions(club: Did) {
        requireDiscussionScope(club)
        createDiscussionSpace(club)
        notifyAsClub(club)
    }

    /**
     * Whether the athlete's session as [club] may create its discussion space (the widened club scope): false for one granted before
     * discussions, or when they hold none, when turning discussions on asks them to sign in as the club again.
     */
    suspend fun canTurnOnDiscussions(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canCreate(it, Nsid.SPACE_CLUB_DISCUSSION) } ?: false

    /**
     * Turns events on for [club], created before them (clubs/club-events "Admins turn events on for an existing club"): makes its events
     * space, read only by its roles, and has the club tell the AppView, which starts syncing it at once. A club session granted before
     * events is refused first ([ClubEventsScopeMissingException]), creating nothing. Running it again on a club that has the space changes
     * nothing.
     */
    suspend fun turnOnEvents(club: Did) {
        createEventsSpace(club)
        notifyAsClub(club)
    }

    /**
     * Whether the athlete's session as [club] may create its events space (the club scope widened for events): false for one granted before
     * events, or when they hold none, when turning events on asks them to sign in as the club again.
     */
    suspend fun canTurnOnEvents(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canCreate(it, Nsid.SPACE_CLUB_EVENTS) } ?: false

    /**
     * Turns [club]'s trails space on (segments/trail-updates), the first time an approved steward's owner or admin opens Our trails: made
     * with [trailsSpacePolicy], read by anyone, and the club tells the AppView, which syncs it at once. A session as the club granted
     * before stewards is refused first ([ClubTrailsScopeMissingException]), creating nothing; one that exists already is kept.
     */
    suspend fun turnOnTrails(club: Did) {
        if (!canTurnOnTrails(club)) throw ClubTrailsScopeMissingException(club)
        // The policy grants `steward`, and the host refuses a policy naming a role the club lacks: clubs made before stewards have none.
        // A session from before club photos can't hand on an upload it doesn't hold; [letStewardsUpload] adds it later.
        setRole(club, ClubRole.STEWARD, if (sessions.canUploadPhotos(club)) STEWARD_ROLE else STEWARD_ROLE.copy(permissions = null))
        sessions.asClub(club) { it.createSpace(Nsid.SPACE_CLUB_TRAILS, SELF, trailsSpacePolicy()) }
        notifyAsClub(club)
    }

    /**
     * Lets [club]'s stewards add photos to its trail updates when its `steward` role is from before they could, keeping the rest of the
     * role. Only an owner's session that may upload photos itself asks; a club without the role, or with one that has it, is left alone.
     */
    suspend fun letStewardsUpload(club: Did) {
        if (!canTurnOnTrails(club) || !sessions.canUploadPhotos(club)) return
        val role = getAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_ROLE, RoleRecord.serializer(), ClubRole.STEWARD) ?: return
        val held = role.permissions.orEmpty()
        if (AppScopes.CLUB_PHOTO_SCOPE !in held) setRole(club, ClubRole.STEWARD, role.copy(permissions = held + AppScopes.CLUB_PHOTO_SCOPE))
    }

    /** Whether the athlete's session as [club] may create its trails space: false for one granted before stewards, or with none. */
    suspend fun canTurnOnTrails(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canCreate(it, Nsid.SPACE_CLUB_TRAILS) } ?: false

    /**
     * Whether [domain] points at [club] yet, through its `_atproto` TXT record or `/.well-known/atproto-did` (clubs/trail-stewards): Manage
     * club's Check, asked at the club's host as the athlete.
     */
    suspend fun domainReady(club: Did, domain: String): Boolean =
        asMember(club) { it.query(CheckGroupHandle.method, CheckGroupHandle.Params(club, domain.trim().lowercase())) }.ready

    /**
     * Makes [domain] [club]'s handle, once it points at the club; the AppView shows it, with the domain badge, after its next check of the
     * club's handle, which the club's notice asks for at once. A domain that doesn't point at the club yet is refused
     * [ClubDomainNotPointingException], one the host won't take [ClubHandleTakenException].
     */
    suspend fun useDomain(club: Did, domain: String) {
        val handle = domain.trim().lowercase()
        try {
            asMember(club) { it.procedure(UpdateGroupHandle.method, UpdateGroupHandle.Input(club, handle)) }
        } catch (e: XrpcException) {
            throw when (e.error) {
                UpdateGroupHandle.NOT_POINTING,
                UpdateGroupHandle.INVALID_HANDLE -> ClubDomainNotPointingException(handle, e)
                UpdateGroupHandle.HANDLE_NOT_AVAILABLE -> ClubHandleTakenException(handle)
                else -> e
            }
        }
        if (sessions.has(club)) runSuspendCatching { notifyAsClub(club) }
    }

    /**
     * Writes [club]'s stewardship application into its club space as the club (clubs/trail-stewards), first giving owners and admins the
     * application's collection on a club made before it, keeping the rest of the space's policy. A session as the club granted before
     * stewards is refused first ([ClubTrailsScopeMissingException]).
     */
    suspend fun applyToSteward(club: Did, application: StewardshipApplicationDraft) {
        val space = spaceOf(club, Nsid.SPACE_CLUB)
        val scope = sessions.scope(club)
        if (scope == null || !AppSpaceScopes.canWrite(scope, Nsid.SPACE_CLUB, Nsid.CLUB_STEWARDSHIP_APPLICATION)) {
            throw ClubTrailsScopeMissingException(club)
        }
        sessions.asClub(club) { it.grantClubSpaceWrite(space) }
        val record =
            ClubStewardshipApplicationRecord(
                about = application.about.trim(),
                relationship = application.relationship.trim(),
                contact = application.contact.trim(),
                createdAt = clock.now(),
                area = application.area,
                subjects = application.subjects,
                role = application.role,
                jurisdiction = application.jurisdiction?.trim(),
            )
        putAsClub(club, space, Nsid.CLUB_STEWARDSHIP_APPLICATION, SELF, ClubStewardshipApplicationRecord.serializer(), record)
        runSuspendCatching { notifyAsClub(club) }
    }

    /** Takes [policy] (open, approval or invite) as the club's join policy. */
    suspend fun saveJoinPolicy(club: Did, policy: String) {
        setConfig(club, ConfigRecord(policy))
        notifyAppView(club)
    }

    /**
     * Turns "Show this club in Activity Tracker" on or off (design D2): off removes the AppView's membership, so it stops reading the club
     * and drops it within a day; on admits it again with `app`, through approval for a moment when the club isn't already approval: an
     * invite-only club would refuse its request, and an open one admit it at once as a plain member, never given `app`.
     */
    suspend fun saveAppAccess(club: Did, on: Boolean, joinPolicy: String) {
        val appView = Did(clients.managingApp().substringBefore('#'))
        if (!on) {
            removeMember(club, appView)
            return
        }
        val switch = joinPolicy != JoinPolicy.APPROVAL
        if (switch) setConfig(club, ConfigRecord(JoinPolicy.APPROVAL))
        try {
            admitAppView(club)
        } finally {
            if (switch) setConfig(club, ConfigRecord(joinPolicy))
        }
    }

    /**
     * Writes [rules] as the club's rules in this order: each keeps its rkey, so a reorder rewrites them in place with new positions.
     * Returns the rkeys written, in order.
     */
    suspend fun saveRules(club: Did, rules: List<ClubRuleWrite>): List<String> = rules.mapIndexed { index, write ->
        putRule(club, write.rule.copy(order = index), write.rkey ?: Tid.next(clock))
    }

    /**
     * Hands [club] to [to] (clubs/club-page "Owners also manage admins and owners"): [to] is made an owner first, and only once that's
     * written does the caller step down, to admin when [stayAdmin], else out of the club; their session as the club goes last. With
     * [owners] already at three, or the caller its last owner without anyone made owner, it's refused before anything is written.
     */
    suspend fun handOver(club: Did, to: ClubMemberView, stayAdmin: Boolean, owners: Int) {
        if (owners >= MAX_OWNERS && ClubRole.OWNER !in to.roles) throw ClubHandOverRefusedException("$club already has $owners owners")
        setMembership(club, to.actor.did, (to.roles - ClubRole.MEMBER) + ClubRole.OWNER)
        if (stayAdmin) {
            setMembership(club, clients.did, listOf(ClubRole.ADMIN))
        } else {
            removeMember(club, clients.did)
            unconfirm(club)
        }
        sessions.drop(club)
        notifyAppView(club)
    }

    /** Changes [member]'s roles to [roles] (plus `member`), within the caller's `canAssign`. */
    suspend fun saveRoles(club: Did, member: Did, roles: List<String>) {
        setMembership(club, member, roles)
        notifyAppView(club)
    }

    /** Puts [member] out of the club. */
    suspend fun remove(club: Did, member: Did) {
        removeMember(club, member)
        notifyAppView(club)
    }

    /** The last owner of [club] can't leave it: they hand it over first. */
    fun refuseLastOwnerLeaving(owners: Int, isOwner: Boolean) {
        if (isOwner && owners <= 1) throw ClubHandOverRefusedException("The last owner can't leave")
    }

    // Creating a club.

    private suspend fun provision(hostUrl: String, draft: ClubDraft): Did {
        val host = XrpcClient(http, hostUrl).query(DescribeServer.method, NoParams).did
        // A fresh token for each attempt: the host may take each one only once.
        val serviceAuth = suspend {
            clients.pds.query(GetServiceAuth.method, GetServiceAuth.Params(host.value, lxm = PROVISION_GROUP)).token
        }
        val request = buildJsonObject {
            put("handle", draft.handle)
            put("displayName", draft.about.displayName)
            draft.about.description?.let { put("description", it.take(PROVISION_DESCRIPTION_CHARS)) }
            put("joinPolicy", JoinPolicy.APPROVAL)
            put("metaPublicRead", draft.metaPublic)
        }
        val provisioned =
            try {
                oauth.forGroups.provisionGroup(hostUrl, serviceAuth, request, AppScopes.CLUB_SCOPE)
            } catch (e: OAuthErrorException) {
                throw when (e.error) {
                    CheckAddress.HANDLE_NOT_AVAILABLE -> ClubHandleTakenException(draft.handle)
                    ProvisionGroup.NOT_ALLOWED -> ClubHostClosedException()
                    else -> e
                }
            }
        val club = provisioned.session.did
        sessions.save(club, provisioned.session)
        db.keyValue().put(KeyValueEntity(pendingKey(draft.handle), club.value))
        setAbout(club, draft.about)
        return club
    }

    /** The club a create for [handle] already provisioned, while the athlete still holds its session. */
    private suspend fun pendingCreate(handle: String): Did? = db.keyValue().get(pendingKey(handle))?.let(::Did)?.takeIf { sessions.has(it) }

    /**
     * The owner tier over the host's own roles (design D2, spike 1.3): `owner` with the host admin's powers, the creator made owner, then
     * `moderator` and `app`, and only then `admin` narrowed, since `canAssign` may name only roles that exist.
     */
    private suspend fun writeRoles(club: Did) {
        setRole(
            club,
            ClubRole.OWNER,
            RoleRecord(displayName = "Owner", permissions = OWNER_PERMISSIONS, canAssign = listOf(RoleRecord.ASSIGN_ALL)),
        )
        setMembership(club, clients.did, listOf(ClubRole.OWNER))
        setRole(
            club,
            ClubRole.MODERATOR,
            // authModerate alone lets a moderator only read and delete memberships; authManageMembers adds approving, denying and
            // inviting, which clubs/club-hosting gives moderators.
            RoleRecord(
                displayName = "Moderator",
                permissions = listOf(AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
                canAssign = listOf(ClubRole.MEMBER),
            ),
        )
        setRole(club, ClubRole.APP, RoleRecord(displayName = "Activity Tracker"))
        setRole(
            club,
            ClubRole.ADMIN,
            RoleRecord(
                displayName = "Admin",
                permissions = listOf(AtgrpScopes.MANAGE_BASIC, AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
                canAssign = listOf(ClubRole.MODERATOR, ClubRole.MEMBER, ClubRole.APP),
            ),
        )
    }

    /** The club space (design D7), read as meta is: by anyone when meta is public, else by every role; owners and admins write it. */
    private suspend fun createClubSpace(club: Did, draft: ClubDraft) {
        sessions.asClub(club) { it.createSpace(Nsid.SPACE_CLUB, SELF, clubSpacePolicy(draft.metaPublic)) }
    }

    /**
     * The club's discussion space (clubs/club-discussions): members and moderators read it and write their threads, comments and likes in
     * their own copies; owners and admins too, and write the club's pins as the club; the AppView only reads. Never read by anyone else, as
     * the members space isn't (the host's `MembersSpaceFixed`). Refused first for a club session granted before discussions; one that
     * exists already is kept.
     */
    private suspend fun createDiscussionSpace(club: Did) {
        requireDiscussionScope(club)
        sessions.asClub(club) { it.createSpace(Nsid.SPACE_CLUB_DISCUSSION, SELF, discussionSpacePolicy(publicRead = false)) }
    }

    /**
     * The club's events space (clubs/club-events): every role reads it and writes its RSVPs in its own copy, owners, admins and moderators
     * also write events as the club, and the AppView only reads; never anyone else. Refused first for a club session granted before events;
     * one that exists already is kept.
     */
    private suspend fun createEventsSpace(club: Did) {
        if (!canTurnOnEvents(club)) throw ClubEventsScopeMissingException(club)
        sessions.asClub(club) { it.createSpace(Nsid.SPACE_CLUB_EVENTS, SELF, eventsSpacePolicy()) }
    }

    /** Refuses, before anything is written, a session as [club] that can't create its discussion space ([canTurnOnDiscussions]). */
    private suspend fun requireDiscussionScope(club: Did) {
        if (!canTurnOnDiscussions(club)) throw ClubDiscussionScopeMissingException(club)
    }

    /** The club telling the AppView about itself with its own service auth, which has it look at the club's spaces again at once. */
    private suspend fun notifyAsClub(club: Did, input: NotifyClub.Input = NotifyClub.Input(club)) {
        val serviceAuth =
            sessions.call(club) {
                it.query(GetServiceAuth.method, GetServiceAuth.Params(clients.appViewDid, lxm = NotifyClub.method.nsid)).token
            }
        clients.appViewAs(serviceAuth).procedure(NotifyClub.method, input)
    }

    /**
     * Has the AppView ask to join [club] as reader (design D2), then admits that request with `app` and `member`: at creation, and when its
     * access is turned back on. The notice carries the club's own service auth and asks to join whether or not the AppView knows the club,
     * since only the club itself has it ask (clubs/club-hosting) and it may already have seen the club's declaration on Jetstream.
     */
    private suspend fun admitAppView(club: Did) {
        notifyAsClub(club, NotifyClub.Input(club, join = true))
        val appView = Did(clients.managingApp().substringBefore('#'))
        if (joinRequests(club).any { it.member == appView }) setMembership(club, appView, listOf(ClubRole.APP))
    }

    private suspend fun notifyAppView(club: Did) {
        clients.appView.procedure(NotifyClub.method, NotifyClub.Input(club))
    }

    // Calls.

    @Suppress("LongParameterList") // A space record's address, and its value with how to write it.
    private suspend fun <T> putAsClub(club: Did, space: SpaceUri, collection: String, rkey: String, serializer: KSerializer<T>, value: T) {
        val record = AtJson.encodeToJsonElement(serializer, value)
        sessions.asClub(club) { it.putRecord(space, collection, rkey, record) }
    }

    /**
     * [club]'s own `self` record in [collection] of [space]; null when there is none. Read at the host as the athlete ([ListSpaceRecords]):
     * the host's `getRecord` wants a space credential, which the club's own session doesn't hold. Every caller writes the record back as
     * the club, so without a session as the club here it's refused first ([GroupSessionRefusedException]).
     */
    private suspend fun <T> getAsClub(
        club: Did,
        space: SpaceUri,
        collection: String,
        serializer: KSerializer<T>,
        rkey: String = SELF,
    ): T? {
        if (!sessions.has(club)) throw GroupSessionRefusedException(club)
        val params = ListSpaceRecords.Params(club, space = space, collection = collection, limit = ListSpaceRecords.MAX_LIMIT)
        val records = asMember(club) { it.query(ListSpaceRecords.method, params) }.records
        val record = records.firstOrNull { it.repo == club && SpaceRecordUri(it.uri).rkey == rkey } ?: return null
        return AtJson.decodeFromJsonElement(serializer, record.value)
    }

    /** [club]'s about as the club holds it, or null without one. */
    private suspend fun heldAbout(club: Did): AboutRecord? =
        getAsClub(club, spaceOf(club, Nsid.ATGRP_META), Nsid.ATGRP_ABOUT, AboutRecord.serializer())

    /** [club]'s profile as the club holds it, or null without one. */
    private suspend fun heldProfile(club: Did): ClubProfileRecord? =
        getAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, ClubProfileRecord.serializer())

    /**
     * Sets whether anyone may read [space], keeping the rest of its policy as the host holds it. The host refuses this for the members
     * space ([ClubMembersPrivateException]).
     */
    private suspend fun setPublicRead(club: Did, space: SpaceUri, public: Boolean) {
        try {
            sessions.asClub(club) { it.setPublicRead(space, public) }
        } catch (e: XrpcException) {
            throw if (e.error == MEMBERS_SPACE_FIXED) ClubMembersPrivateException(e) else e
        }
    }

    private suspend fun deleteAsClub(club: Did, space: SpaceUri, collection: String, rkey: String) {
        sessions.asClub(club) { it.deleteRecord(space, collection, rkey) }
    }

    /** Runs [call] at [club]'s host as the athlete, with their PDS's service auth for the host, minted per method. */
    internal suspend fun <T> asMember(club: Did, call: suspend (XrpcClient) -> T): T {
        val hostUrl = identity.resolveDid(club).pdsEndpoint ?: throw XrpcException(0, "GroupNotFound", "$club has no host")
        val host = XrpcClient(http, hostUrl).query(DescribeServer.method, NoParams).did
        return call(XrpcClient(http, hostUrl, ServiceAuthAuthenticator({ clients.pds }, host.value, clock)))
    }

    private fun pendingKey(handle: String) = "club_create.${clients.did.value}.${handle.lowercase()}"

    private companion object {
        const val SELF = "self"
        const val MY_CLUBS = 100
        const val NEARBY = 5
        const val INVITE_PAGE = 100
        const val JPEG = "image/jpeg"
        const val MAX_OWNERS = 3
        const val MAX_SENT_INVITES = 500
        val SENT_INVITES = ListSerializer(SentClubInvite.serializer())

        /** A list of strings: hidden invite URIs, or requested clubs' DIDs. */
        const val NOT_ALLOWED = "NotAllowed"

        /** How many banned members Manage club reads, to mark their join requests: the lexicon's page size. */
        private const val BANNED_LISTED = 100

        /** How many members one [allMembers] page asks for: the lexicon's page size. */
        private const val MEMBERS_PAGE = 100

        /** The most pages [allMembers] reads, so a cursor that never ends can't keep it reading. */
        private const val MAX_MEMBER_PAGES = 50

        /** The host's refusal of a members-space policy that opens it to anyone or takes `member`'s reads or writes. */
        const val MEMBERS_SPACE_FIXED = "MembersSpaceFixed"
        const val NOT_FOUND = 404
        const val PROVISION_GROUP = "org.atgrp.internal.provisionGroup"
        const val PROVISION_DESCRIPTION_CHARS = 3000

        /** The host's own `admin` role's powers (group-host 0.8.0), which `owner` keeps once `admin` is narrowed. */

        /**
         * Members who may post trail updates as the club besides owners and admins (clubs/trail-stewards); its grant to write them is in
         * the trails space, and only a role can hold the one to upload their photos.
         */
        val STEWARD_ROLE = RoleRecord(displayName = "Steward", permissions = listOf(AppScopes.CLUB_PHOTO_SCOPE))

        val OWNER_PERMISSIONS =
            listOf(
                AtgrpScopes.MANAGE_ADMIN,
                "space:*?collection=com.atproto.label.record",
                "space:*?manage=update",
                "space:*?manage=create&manage=delete",
                "space:*?collection=*",
                "repo:*",
            )

        fun spaceOf(authority: Did, type: String) = SpaceUri.of(authority, type, SELF)
    }
}

/** Club invites the athlete [accepted] or [declined] this session, by URI, laid over an inbox read before they answered. */
private data class InviteAnswers(val accepted: Set<String> = emptySet(), val declined: Set<String> = emptySet()) {
    fun applyTo(read: ClubInvites): ClubInvites {
        val declinedNow = declined + read.declined.map { it.uri }
        val (nowDeclined, pending) = (read.pending + read.declined).filterNot { it.uri in accepted }.partition { it.uri in declinedNow }
        return ClubInvites(pending = pending, declined = nowDeclined)
    }
}
