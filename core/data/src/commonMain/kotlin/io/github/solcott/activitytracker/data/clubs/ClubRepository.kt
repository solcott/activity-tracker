@file:Suppress("TooManyFunctions") // Every club write: as the athlete, and as the club through its session.

package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.ServiceAuthAuthenticator
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubViews
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.SearchClubs
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.CancelJoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.ConfigRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ConfirmationRecord
import io.github.solcott.activitytracker.lexicon.atgrp.DenyJoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.InviteRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.JoinRequest
import io.github.solcott.activitytracker.lexicon.atgrp.LeaveGroup
import io.github.solcott.activitytracker.lexicon.atgrp.ListJoinRequests
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.SpacePolicy as GroupPolicy
import io.github.solcott.activitytracker.lexicon.atproto.DescribeServer
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.activitytracker.lexicon.atproto.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUpdate
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import io.ktor.client.HttpClient
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** What a new club starts as (clubs/club-hosting, design D3). */
data class ClubDraft(
    /** The full handle, such as `lonepeak.clubs.example.com`. */
    val handle: String,
    val about: AboutRecord,
    /** A [JoinPolicy] value: the club is created with approval, and takes this once the AppView is admitted (design D2). */
    val joinPolicy: String,
    /** Whether the club's meta is public (Public or Unlisted); [ClubProfileRecord.unlisted] tells the two apart. */
    val metaPublic: Boolean,
    /** Whether the club shows its members to anyone. */
    val membersPublic: Boolean,
    val profile: ClubProfileRecord,
)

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
    /** The athlete's own clubs, from the AppView, most recently joined first (clubs/club-page). */
    fun myClubsOutcome(): Flow<Outcome<List<ClubViewBasic>>> = outcomeFlow {
        clients.appView.query(GetClubs.method, GetClubs.Params(limit = MY_CLUBS)).clubs
    }

    /** [club] (a DID or handle) as the athlete may see it. A club the AppView can't read loads as unavailable, not as a failure. */
    fun clubOutcome(club: String): Flow<Outcome<ClubView>> = outcomeFlow {
        clients.appView.query(GetClub.method, GetClub.Params(club)).club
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
                    q = query.trim().take(SearchClubs.MAX_QUERY_LENGTH).ifEmpty { null },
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
     * The invites in the athlete's inbox (clubs/club-invites): each writer's `org.atgrp.invite`s, leaving out lapsed ones and those from
     * clubs the AppView doesn't serve them (blocked, or gone). An inbox that doesn't exist yet is made, so the first visit to Clubs leaves
     * one for clubs to write to, and has no invites.
     */
    suspend fun invites(): List<ClubInvite> {
        val inbox = spaceOf(clients.did, Nsid.ATGRP_INBOX)
        val now = clock.now()
        val hidden = hidden()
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
        return pending
            .sortedByDescending { it.invite.createdAt }
            .mapNotNull { p -> clubs[p.club]?.let { ClubInvite(it, p.uri, p.rkey, p.invite.message, p.invite.expiresAt) } }
    }

    /** The clubs that wrote to the athlete's [inbox]; none when it can't be read, and none after making it when it doesn't exist yet. */
    private suspend fun inboxWriters(inbox: SpaceUri): List<Did> =
        when (val read = clients.spaces.listWriters(inbox)) {
            is SpaceRead.Found -> read.value.filterIsInstance<SpaceUpdate.RepoWrite>().map { it.repo }.distinct() - clients.did
            SpaceRead.NotFound -> {
                ensureInbox()
                emptyList()
            }
            SpaceRead.NoAccess -> emptyList()
        }

    /** An invite read from the inbox, before its club's view is known. */
    private class Pending(val club: Did, val rkey: String, val uri: String, val invite: InviteRecord)

    /**
     * Accepts [invite] (clubs/club-invites): joins with it, which admits under any join policy, writes the confirmation, and hides it from
     * the invites list. Throws when the club refuses it (revoked, lapsed), leaving it listed.
     */
    suspend fun acceptInvite(invite: ClubInvite) {
        val answer = requestJoin(invite.club.did, invite = invite.uri)
        if (answer.status != RequestJoin.Status.ADMITTED) confirm(invite.club.did)
        hide(invite.uri)
    }

    /**
     * Declines [invite]: hides it from this account's list. The athlete can't delete a club's record from their inbox with the
     * participation scope, so it stays there, unanswered, until it lapses or the club revokes it.
     */
    suspend fun declineInvite(invite: ClubInvite) = hide(invite.uri)

    private suspend fun hidden(): Set<String> =
        db.keyValue().get(hiddenKey())?.let { AtJson.decodeOrNull(HIDDEN_INVITES, it) }.orEmpty().toSet()

    private suspend fun hide(uri: String) {
        val kept = (hidden() + uri).toList().takeLast(MAX_HIDDEN_INVITES)
        db.keyValue().put(KeyValueEntity(hiddenKey(), AtJson.encodeToString(HIDDEN_INVITES, kept)))
    }

    private fun hiddenKey() = "club_invites_hidden.${clients.did.value}"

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

    /** Creates [draft] on the app's group host ([create]); throws when none is configured. */
    suspend fun create(draft: ClubDraft): Did = create(checkNotNull(config.groupHostUrl) { "No group host is configured" }, draft)

    /** Places matching [query] in the AppView's region (design D10); throws with `PlaceSearchUnavailable` when it has no geocoder. */
    suspend fun searchPlaces(query: String): SearchPlaces.Output =
        clients.appView.query(SearchPlaces.method, SearchPlaces.Params(query.trim().take(SearchPlaces.MAX_QUERY_LENGTH)))

    /**
     * Creates a club at [hostUrl] (design D2): provisions it with this app's session, writes the owner tier, its club space and profile,
     * has the AppView admitted as reader, then takes [ClubDraft.joinPolicy] and confirms the creator's membership. Returns the club's DID.
     */
    suspend fun create(hostUrl: String, draft: ClubDraft): Did {
        val club = pendingCreate(draft.handle) ?: provision(hostUrl, draft)
        writeRoles(club)
        createClubSpace(club, draft)
        putAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, SELF, ClubProfileRecord.serializer(), draft.profile)
        if (draft.membersPublic) setMembersPublic(club, true)
        admitAppView(club)
        if (draft.joinPolicy != JoinPolicy.APPROVAL) setConfig(club, ConfigRecord(draft.joinPolicy))
        confirm(club)
        db.keyValue().delete(pendingKey(draft.handle))
        return club
    }

    /** Asks [club]'s host to let the athlete in (with [invite] from their inbox, under any policy), and confirms at once if admitted. */
    suspend fun requestJoin(club: Did, invite: String? = null, message: String? = null): RequestJoin.Output {
        val answer = asMember(club) { it.procedure(RequestJoin.method, RequestJoin.Input(club, invite, message)) }
        if (answer.status == RequestJoin.Status.ADMITTED) confirm(club)
        notifyAppView(club)
        return answer
    }

    suspend fun cancelJoinRequest(club: Did) {
        asMember(club) { it.procedure(CancelJoinRequest.method, CancelJoinRequest.Input(club)) }
    }

    /** Leaves [club]: the host deletes the membership, and the athlete's confirmation goes too (clubs/club-membership). */
    suspend fun leave(club: Did) {
        asMember(club) { it.procedure(LeaveGroup.method, LeaveGroup.Input(club)) }
        unconfirm(club)
        sessions.drop(club)
    }

    /** The athlete's half of a membership in [club]: their `org.atgrp.confirmation` in its members space. */
    suspend fun confirm(club: Did) {
        val record = AtJson.encodeToJsonElement(ConfirmationRecord.serializer(), ConfirmationRecord(clock.now()))
        clients.spaces.putRecord(spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_CONFIRMATION, SELF, record)
        notifyAppView(club)
    }

    suspend fun unconfirm(club: Did) = clients.spaces.deleteRecord(spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_CONFIRMATION, SELF)

    // As the club.

    suspend fun setAbout(club: Did, about: AboutRecord) =
        putAsClub(club, spaceOf(club, Nsid.ATGRP_META), Nsid.ATGRP_ABOUT, SELF, AboutRecord.serializer(), about)

    suspend fun setConfig(club: Did, config: ConfigRecord) =
        putAsClub(club, spaceOf(club, Nsid.ATGRP_META), Nsid.ATGRP_CONFIG, SELF, ConfigRecord.serializer(), config)

    suspend fun setProfile(club: Did, profile: ClubProfileRecord) =
        putAsClub(club, spaceOf(club, Nsid.SPACE_CLUB), Nsid.CLUB_PROFILE, SELF, ClubProfileRecord.serializer(), profile)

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
            MembershipRecord(all, clock.now()),
        )
    }

    /** Puts [member] out of [club] by deleting their membership. */
    suspend fun removeMember(club: Did, member: Did) =
        deleteAsClub(club, spaceOf(club, Nsid.ATGRP_MEMBERS), Nsid.ATGRP_MEMBERSHIP, member.value)

    /** Every pending join request, read live from the host: the AppView never stores them. */
    suspend fun joinRequests(club: Did): List<JoinRequest> =
        sessions.call(club) { client ->
            buildList {
                var cursor: String? = null
                do {
                    val page = client.query(ListJoinRequests.method, ListJoinRequests.Params(ListJoinRequests.MAX_LIMIT, cursor))
                    addAll(page.requests)
                    cursor = page.cursor?.takeIf { page.requests.isNotEmpty() }
                } while (cursor != null)
            }
        }

    suspend fun denyJoinRequest(club: Did, member: Did) {
        sessions.call(club) { it.procedure(DenyJoinRequest.method, DenyJoinRequest.Input(member)) }
    }

    /** Invites [invitee] into [club]: an `org.atgrp.invite` written as the club into their inbox. Returns its URI for revoking. */
    suspend fun invite(club: Did, invitee: Did, message: String? = null): String {
        val rkey = Tid.next(clock)
        val inbox = spaceOf(invitee, Nsid.ATGRP_INBOX)
        putAsClub(club, inbox, Nsid.ATGRP_INVITE, rkey, InviteRecord.serializer(), InviteRecord(clock.now(), message = message))
        return inbox.record(club, Nsid.ATGRP_INVITE, rkey).value
    }

    suspend fun revokeInvite(club: Did, invitee: Did, rkey: String) =
        deleteAsClub(club, spaceOf(invitee, Nsid.ATGRP_INBOX), Nsid.ATGRP_INVITE, rkey)

    // Creating a club.

    private suspend fun provision(hostUrl: String, draft: ClubDraft): Did {
        val host = XrpcClient(http, hostUrl).query(DescribeServer.method, NoParams).did
        val serviceAuth = clients.pds.query(GetServiceAuth.method, GetServiceAuth.Params(host.value, lxm = PROVISION_GROUP)).token
        val request = buildJsonObject {
            put("handle", draft.handle)
            put("displayName", draft.about.displayName)
            draft.about.description?.let { put("description", it.take(PROVISION_DESCRIPTION_CHARS)) }
            put("joinPolicy", JoinPolicy.APPROVAL)
            put("metaPublicRead", draft.metaPublic)
        }
        val provisioned = oauth.provisionGroup(hostUrl, serviceAuth, request, OAuthClientConfig.CLUB_SCOPE)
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
            RoleRecord(displayName = "Moderator", permissions = listOf(AtgrpScopes.MODERATE), canAssign = listOf(ClubRole.MEMBER)),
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
        val write = listOf("space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}")
        val policy =
            GroupPolicy(
                grants =
                    listOf(
                        GroupPolicy.Grant(ClubRole.OWNER, read = true, permissions = write),
                        GroupPolicy.Grant(ClubRole.ADMIN, read = true, permissions = write),
                        GroupPolicy.Grant(ClubRole.MODERATOR, read = true),
                        GroupPolicy.Grant(ClubRole.MEMBER, read = true),
                        GroupPolicy.Grant(ClubRole.APP, read = true),
                    ),
                publicRead = draft.metaPublic.takeIf { it },
            )
        try {
            sessions.call(club) { it.procedure(Space.CreateSpace.method, Space.CreateSpace.Input(Nsid.SPACE_CLUB, SELF, policyOf(policy))) }
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SPACE_ALREADY_EXISTS) throw e
        }
    }

    private suspend fun setMembersPublic(club: Did, public: Boolean) {
        val policy = GroupPolicy(listOf(GroupPolicy.Grant(ClubRole.MEMBER, read = true, write = true)), publicRead = public.takeIf { it })
        sessions.call(club) {
            it.procedure(Space.UpdateSpace.method, Space.UpdateSpace.Input(spaceOf(club, Nsid.ATGRP_MEMBERS), policyOf(policy)))
        }
    }

    /** Tells the AppView of [club], which asks to join it as reader (design D2), then admits that request with `app` and `member`. */
    private suspend fun admitAppView(club: Did) {
        notifyAppView(club)
        val appView = Did(clients.managingApp().substringBefore('#'))
        if (joinRequests(club).any { it.member == appView }) setMembership(club, appView, listOf(ClubRole.APP))
    }

    private suspend fun notifyAppView(club: Did) {
        clients.appView.procedure(NotifyClub.method, NotifyClub.Input(club))
    }

    // Calls.

    private suspend fun <T> putAsClub(club: Did, space: SpaceUri, collection: String, rkey: String, serializer: KSerializer<T>, value: T) {
        val record = AtJson.encodeToJsonElement(serializer, value)
        sessions.call(club) { it.procedure(Space.PutRecord.method, Space.PutRecord.Input(space, club, collection, rkey, record)) }
    }

    private suspend fun deleteAsClub(club: Did, space: SpaceUri, collection: String, rkey: String) {
        sessions.call(club) { it.procedure(Space.DeleteRecord.method, Space.DeleteRecord.Input(space, club, collection, rkey)) }
    }

    /** Runs [call] at [club]'s host as the athlete, with their PDS's service auth for the host, minted per method. */
    private suspend fun <T> asMember(club: Did, call: suspend (XrpcClient) -> T): T {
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
        const val MAX_HIDDEN_INVITES = 500
        val HIDDEN_INVITES = ListSerializer(String.serializer())
        const val PROVISION_GROUP = "org.atgrp.internal.provisionGroup"
        const val PROVISION_DESCRIPTION_CHARS = 3000

        /** The host's own `admin` role's powers (group-host 0.8.0), which `owner` keeps once `admin` is narrowed. */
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

        /** An `org.atgrp.policy`, carried as a space policy of a type this app doesn't model. */
        fun policyOf(policy: GroupPolicy): SpacePolicy =
            SpacePolicy.Unknown(
                buildJsonObject {
                    put("\$type", "org.atgrp.policy")
                    AtJson.encodeToJsonElement(GroupPolicy.serializer(), policy).jsonObject.forEach { (k, v) -> put(k, v) }
                },
            )
    }
}
