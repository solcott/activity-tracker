package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.di.grantsRepoWrite
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GetOwnVouches
import io.github.solcott.activitytracker.lexicon.app.GetVouched
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.SearchVouchable
import io.github.solcott.activitytracker.lexicon.app.VouchRecord
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.Vouchable
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.atproto.DeleteRecord
import io.github.solcott.activitytracker.lexicon.atproto.PutRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock

/**
 * The athlete's session as [club] can't write its vouches: it was granted before the app asked for them, or to someone who isn't an owner
 * (the host grants a club's public repo to owners alone). Nothing was written, and an owner signs in as the club again.
 */
class ClubVouchScopeMissingException(val club: Did, cause: Throwable? = null) : Exception("Sign in as $club again to verify for it", cause)

/**
 * An organization's vouches for the organizations under it (clubs/delegated-verification): public `actor.vouch` records in the author's
 * repo, keyed by the subject's DID, so vouching again for the same organization replaces the earlier one. An account vouches as itself
 * through the outbox (data/outbox), a plain idempotent put or delete; a club organization vouches as the club through its own session
 * ([GroupSessions]), as Edit club writes, which needs a connection. Reads ask the AppView: what the author wrote with each one's status and
 * its scope, the organizations it may vouch for, and anyone's counted vouches.
 */
@SingleIn(SessionScope::class)
@Inject
class VouchRepository(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val sessions: GroupSessions,
    private val clock: Clock,
) {
    /** The signed-in account, which vouches as itself when no club is named. */
    val self: Did
        get() = clients.did

    /** What [author] (the account, or a club it owns or administers) vouched for, each with its status, and its scope; one page. */
    suspend fun own(author: Did? = null, cursor: String? = null): GetOwnVouches.Output =
        clients.appView.query(GetOwnVouches.method, GetOwnVouches.Params(`as` = author.notSelf(), cursor = cursor))

    /** The organizations [author] may vouch for whose name or handle matches [query]; each says whether it may and, if not, why. */
    suspend fun search(query: String, author: Did? = null): SearchVouchable.Output =
        clients.appView.query(
            SearchVouchable.method,
            SearchVouchable.Params(q = query.trim().take(SearchVouchable.MAX_Q_LENGTH), `as` = author.notSelf()),
        )

    /** [actor]'s counted vouches, as its members tab lists them, optionally only one [relation]; one page. */
    suspend fun vouched(actor: Did, relation: String? = null, cursor: String? = null): GetVouched.Output =
        clients.appView.query(GetVouched.method, GetVouched.Params(actor = actor, relation = relation, cursor = cursor))

    /** [vouched] as a page for a members tab's paging (ui/content-loading). */
    suspend fun vouchedPage(actor: Did, cursor: String?): Outcome<Page<VouchedOrganization, Unit>> = outcomeOf {
        val output = vouched(actor, cursor = cursor)
        pageOf(output.organizations, output.cursor)
    }

    /** [search] as a single page for a debounced search box (ui/content-loading); the query has no further pages. */
    suspend fun searchPage(query: String, author: Did?): Outcome<Page<Vouchable, Unit>> = outcomeOf {
        pageOf(search(query, author).organizations, null)
    }

    /** [own] as an outcome, for Verified organizations' load. */
    suspend fun ownPage(author: Did?, cursor: String?): Outcome<Page<OwnVouch, VouchScope?>> = outcomeOf {
        val output = own(author, cursor)
        Page(output.vouches, output.scope, output.cursor)
    }

    /**
     * Whether the athlete's session as [club] was granted its vouches; false with no session as it here. A grant naming the club permission
     * set counts, though one from before vouches joined the set is still refused at the write ([ClubVouchScopeMissingException]).
     */
    suspend fun canVouchAs(club: Did): Boolean {
        val granted = sessions.scope(club) ?: return false
        return "include:${Nsid.AUTH_CLUB}" in granted.split(' ') || VOUCH_ACTIONS.all { grantsRepoWrite(granted, Nsid.ACTOR_VOUCH, it) }
    }

    /** Whether the account can vouch for [subject]: its vouch is keyed by the DID, which must be a valid record key. */
    fun canVouch(subject: Did): Boolean = RKEY.matches(subject.value)

    /**
     * Vouches for [subject] as it is now ([handle], [displayName], [kind]) as [relation] (an unknown one written as member), letting it
     * vouch in turn for [mayVouch] (at most four kinds). Written by [author], the account itself when null or the account, else a club it
     * acts as as an owner, refused with [ClubVouchScopeMissingException] when its session wasn't granted vouches. Verify again is the same
     * call with the subject's current facts.
     */
    @Suppress("LongParameterList") // The subject as it is now, how it belongs, and who writes.
    suspend fun vouch(
        subject: Did,
        handle: Handle,
        displayName: String,
        kind: String,
        relation: String,
        mayVouch: List<String> = emptyList(),
        author: Did? = null,
    ) {
        require(canVouch(subject)) { "A vouch is keyed by its subject's DID, which isn't a record key: $subject" }
        val record =
            VouchRecord(
                subject = subject,
                handle = handle,
                displayName = ActivityRecord.clampText(displayName.trim(), VouchRecord.MAX_DISPLAY_NAME_GRAPHEMES),
                kind = kind,
                relation = relation.takeIf { it in VouchRelation.all } ?: VouchRelation.MEMBER,
                createdAt = clock.now(),
                mayVouch = mayVouch.distinct().take(VouchRecord.MAX_MAY_VOUCH).ifEmpty { null },
            )
        val club = author.notSelf()
        if (club != null) {
            val json = AtJson.encodeToJsonElement(VouchRecord.serializer(), record)
            sessions.writeVouch(club) { it.procedure(PutRecord.method, PutRecord.Input(club, Nsid.ACTOR_VOUCH, subject.value, json)) }
        } else {
            writer.put(Nsid.ACTOR_VOUCH, subject.value, VouchRecord.serializer(), record)
            outbox.drain()
        }
    }

    /** Takes back [author]'s vouch for [subject]: deletes its record, so the subject stops showing it. */
    suspend fun revoke(subject: Did, author: Did? = null) {
        require(canVouch(subject)) { "A vouch is keyed by its subject's DID, which isn't a record key: $subject" }
        val club = author.notSelf()
        if (club != null) {
            sessions.writeVouch(club) { it.procedure(DeleteRecord.method, DeleteRecord.Input(club, Nsid.ACTOR_VOUCH, subject.value)) }
        } else {
            writer.delete(Nsid.ACTOR_VOUCH, subject.value)
            outbox.drain()
        }
    }

    private fun Did?.notSelf(): Did? = this?.takeIf { it != clients.did }
}

/** Runs [write] as [club], a refusal for its session's scope as [ClubVouchScopeMissingException]. */
private suspend fun GroupSessions.writeVouch(club: Did, write: suspend (XrpcClient) -> Unit) {
    try {
        call(club) { write(it) }
    } catch (e: XrpcException) {
        throw if (e.error in SCOPE_MISSING) ClubVouchScopeMissingException(club, e) else e
    }
}

/** A put makes or replaces a vouch, a delete takes it back. */
private val VOUCH_ACTIONS = listOf("create", "update", "delete")

/** What a group host answers a write its token's grant doesn't cover: its own name for it, and atproto's. */
private val SCOPE_MISSING = setOf("ScopeMissing", SpaceErrors.SCOPE_MISSING)

/** atproto's record key syntax. */
private val RKEY = Regex("^[A-Za-z0-9._:~-]{1,512}$")
