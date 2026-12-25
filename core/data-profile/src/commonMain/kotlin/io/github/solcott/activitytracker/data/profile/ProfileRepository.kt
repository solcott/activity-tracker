package io.github.solcott.activitytracker.data.profile

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.FieldChange
import io.github.solcott.activitytracker.data.activity.RecordMerge
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.ownBlobUrl
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.FollowRecord
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // Each read and its outcome stream, and the saves and follows that change what they read.
class ProfileRepository(
    private val clients: SessionClients,
    internal val clock: Clock,
    logger: Logger,
    internal val saves: ProfileSaves,
) {
    private val names = NameChecks(clients)

    /**
     * The reservation [name] falls under for someone other than the signed-in account (identity/reserved-names), or null; null when the
     * check fails.
     */
    suspend fun reservedName(name: String): String? = names.reservedFor(name, clients.did)

    /** The signed-in athlete's handle, as the session holds it. */
    val handle: String
        get() = clients.handle.value

    private val logger = logger.withTag("ProfileRepository")

    val did
        get() = clients.did

    /** The tier spaces holding non-public details: the athlete's own, and others' Followers and Mutuals tiers. */
    private val tiers = clients.tiers

    /**
     * Every detail the last save sent this session left set, whatever their visibility; null before one.
     * [LeaderboardBracketsRepository.refreshOnSave][io.github.solcott.activitytracker.data.segments.LeaderboardBracketsRepository.refreshOnSave]
     * recomputes the brackets from each.
     */
    val savedDetails: StateFlow<ProfileDetails?> = saves.sentDetails

    /**
     * Whether a profile save is waiting to upload (profile/private-details): the athlete's own profile shows it, marked as not sent yet.
     */
    val saveWaiting: Flow<Boolean> = saves.waiting

    private val pendingFollows = PendingFollows()

    /**
     * Each athlete's details as [withHiddenDetails] last showed them and as the AppView served them, before tier details were laid under
     * them, so [unfollow] can take back what only a follower may see from that view, and from no other.
     */
    private val laidDetails = MutableStateFlow<Map<Did, LaidDetails>>(emptyMap())

    /**
     * [actor]'s profile as the AppView shows it (public details only), with the non-public details this athlete may see laid under the
     * public ones: all of their own, and a followed athlete's Mutuals details when that athlete's PDS admits them as a mutual.
     */
    suspend fun profile(actor: String): ProfileView {
        val view = withHiddenDetails(pendingFollows.applyTo(clients.appView.query(GetProfile.method, GetProfile.Params(actor))))
        if (view.did != did) return view
        val queued = saves.queued()
        return if (queued.isNotEmpty()) view.withQueued(queued) else withLastSent(view)
    }

    /** The athlete's own [view] with their last sent save laid over it until the AppView has indexed it. */
    private fun withLastSent(view: ProfileView): ProfileView {
        val pending = saves.lastSent ?: return view
        val avatarCid = pending.record.avatar?.ref?.link
        val shown =
            view.copy(
                displayName = pending.record.displayName,
                description = pending.record.description,
                // The AppView's once it has the text: it leaves out the mentions it doesn't serve, so the overlay can still match.
                descriptionFacets =
                    if (pending.record.description == view.description) view.descriptionFacets else pending.record.descriptionFacets,
                followPolicy = pending.record.followPolicy.toFollowPolicy(),
                // As the AppView keeps them, so the overlay matches its view once indexed and is dropped.
                sports = ProfileSports.clean(pending.record.sports).takeUnless { it.isEmpty() },
                // Always the AppView's: it clamps a record dated a little ahead and drops one further ahead, so the overlay can still
                // match.
                createdAt = view.createdAt,
                details = if (pending.details == null) view.details else pending.details.takeUnless { it == ProfileDetails() },
                avatar =
                    if (avatarCid == view.avatar?.substringAfterLast('/')) view.avatar
                    else avatarCid?.let { ownBlobUrl(clients.pdsUrl, did, it) },
            )
        if (shown == view) saves.lastSent = null
        return shown
    }

    /** The athlete's own [ProfileView] with their queued saves laid over it: a picture not yet uploaded shows the old one until it is. */
    private fun ProfileView.withQueued(queued: List<ProfileSavePayload>): ProfileView {
        val shownRecord =
            ProfileRecord(
                    displayName = displayName,
                    description = description,
                    descriptionFacets = descriptionFacets,
                    sports = sports.orEmpty(),
                    followPolicy = followPolicy,
                )
                .withQueued(queued, clock) ?: return this
        val details = OwnDetails(details ?: ProfileDetails(), DetailsVisibility()).withQueued(queued).details
        // The last save that touches the picture decides: a removal hides it, a reused blob shows at once, a new one shows the old until
        // it's uploaded.
        val lastPicture = queued.lastOrNull { it.avatar != null || it.changes.any { change -> change.path == AVATAR } }
        val reused =
            lastPicture
                ?.changes
                ?.lastOrNull { it.path == AVATAR }
                ?.value
                ?.takeUnless { it is JsonNull }
                ?.let {
                    runCatching { AtJson.decodeFromJsonElement(BlobRef.serializer(), it) }.getOrNull()
                }
        val removed = lastPicture != null && lastPicture.avatar == null && reused == null
        return copy(
            displayName = shownRecord.displayName,
            description = shownRecord.description,
            descriptionFacets = shownRecord.descriptionFacets,
            followPolicy = shownRecord.followPolicy.toFollowPolicy(),
            sports = ProfileSports.clean(shownRecord.sports).takeUnless { it.isEmpty() },
            details = details.takeUnless { it == ProfileDetails() },
            avatar =
                when {
                    removed -> null
                    reused != null && lastPicture.avatar == null -> ownBlobUrl(clients.pdsUrl, did, reused.ref.link)
                    else -> avatar
                },
        )
    }

    /**
     * [view] with the tier details this athlete may see. Only an effective follower can be one of the athlete's followers, so nobody else's
     * client asks for a credential, a pending follower's included; and only one the athlete effectively follows back
     * ([ProfileViewerState.followedBy]) can be a mutual, so a one-way follower skips the `mutuals` read its PDS would refuse (refusals
     * aren't cached, so each costs an exchange). A refusal, a missing record or a failed read all leave the public details, so a PDS that's
     * down never breaks a profile.
     */
    private suspend fun withHiddenDetails(view: ProfileView): ProfileView {
        val shown = laidUnder(view)
        laidDetails.update { it + (view.did to LaidDetails(shown.details, view.details)) }
        return shown
    }

    private suspend fun laidUnder(view: ProfileView): ProfileView {
        val viewer = view.viewer
        val readable =
            when {
                view.did == did -> AthleteSpaces.TIERS
                viewer?.following == null || viewer.followRequested == true -> return view
                viewer.followedBy != null -> listOf(AthleteSpace.FOLLOWERS, AthleteSpace.MUTUALS)
                else -> listOf(AthleteSpace.FOLLOWERS)
            }
        val hidden =
            readable.fold(ProfileDetails()) { acc, tier ->
                runSuspendCatching { tiers.details(view.did, tier) }
                    .onFailure { e -> logger.w(e) { "Couldn't read the $tier details of ${view.did.value}" } }
                    .map { under(acc, it) }
                    .getOrDefault(acc)
            }
        return view.copy(details = under(view.details ?: ProfileDetails(), hidden).takeUnless { it == ProfileDetails() })
    }

    /** One page of athletes following [actor] (a DID or handle). */
    suspend fun followers(actor: String, cursor: String? = null): GetFollowers.Output =
        clients.appView.query(GetFollowers.method, GetFollowers.Params(actor, cursor = cursor))

    /** One page of athletes [actor] (a DID or handle) follows. */
    suspend fun follows(actor: String, cursor: String? = null): GetFollows.Output =
        clients.appView.query(GetFollows.method, GetFollows.Params(actor, cursor = cursor))

    /** A page of [followers] for a paged list, headed by the actor whose followers they are. */
    suspend fun followersPage(actor: String, cursor: String?): Outcome<Page<ProfileViewBasic, ProfileViewBasic>> = outcomeOf {
        followers(actor, cursor).let { Page(it.followers.map(::withOwnFollows), it.subject, it.cursor) }
    }

    /** A page of [follows] for a paged list, headed by the actor who follows them. */
    suspend fun followsPage(actor: String, cursor: String?): Outcome<Page<ProfileViewBasic, ProfileViewBasic>> = outcomeOf {
        follows(actor, cursor).let { Page(it.follows.map(::withOwnFollows), it.subject, it.cursor) }
    }

    /**
     * The signed-in athlete's own profile record, read from their PDS (not the AppView, which may lag), with their queued saves' fields
     * laid over it; null if they have none.
     */
    suspend fun ownProfileRecord(): ProfileRecord? = clients.ownProfileRecord().withQueued(saves.queued(), clock)

    /**
     * The fields the athlete's queued saves set, laid over an empty record, read from this device alone, so it answers while the PDS can't
     * be reached; null when no save is queued.
     */
    suspend fun queuedProfileRecord(): ProfileRecord? = null.withQueued(saves.queued(), clock)

    /**
     * The signed-in athlete's profile for editing: the record from their PDS (the AppView may lag) and their non-public details from their
     * tier spaces. A session signed in before the `space:` scope can't read those, so it gets the public details and
     * [OwnProfile.needsSignIn].
     */
    suspend fun ownProfile(): OwnProfile {
        val queued = saves.queued()
        val record = clients.ownProfileRecord().withQueued(queued, clock)
        val hidden =
            try {
                tiers.own()
            } catch (e: XrpcException) {
                if (e.error != SpaceErrors.SCOPE_MISSING) throw e
                null
            }
        val (details, visibility) = ownDetails(record, hidden.orEmpty()).withQueued(queued)
        val avatar = record?.avatar
        return OwnProfile(
            record?.displayName,
            record?.description,
            avatar,
            avatar?.let { ownBlobUrl(clients.pdsUrl, did, it.ref.link) },
            details,
            visibility,
            needsSignIn = hidden == null,
            followPolicy = record?.followPolicy.toFollowPolicy(),
            sports = ProfileSports.clean(record?.sports.orEmpty()),
            descriptionFacets = record?.descriptionFacets,
        )
    }

    /**
     * [profile] as a stream ([outcomeFlow]): loading, then [actor]'s profile or why it couldn't be read. Each collection reads it again.
     */
    fun profileOutcome(actor: String): Flow<Outcome<ProfileView>> = outcomeFlow { profile(actor) }

    /** [ownProfile] as a stream: [OwnProfile.needsSignIn] stays on the answer, never a failure. */
    fun ownProfileOutcome(): Flow<Outcome<OwnProfile>> = outcomeFlow { ownProfile() }

    /**
     * Queues setting the profile record's [units] (a `UnitSystem` token, null for none), leaving every other field as the PDS holds it when
     * it's sent.
     */
    suspend fun saveUnits(units: String?) {
        saveField("units", units?.let(::JsonPrimitive))
    }

    /**
     * Queues showing ([shown]) or hiding the athlete's Public activities and posts from people who aren't signed in
     * (profile/signed-out-visibility): the record's `hideWhenSignedOut`, removed when shown, leaving every other field as the PDS holds it
     * when it's sent.
     */
    suspend fun saveSignedOutShown(shown: Boolean) {
        saveField("hideWhenSignedOut", JsonPrimitive(true).takeUnless { shown })
    }

    /**
     * Queues who can mention the athlete (graph/mention-policy): the record's `mentionPolicy`, a `MentionPolicy` value, written even when
     * it is the default, leaving every other field as the PDS holds it when it's sent.
     */
    suspend fun saveMentionPolicy(policy: String) {
        saveField("mentionPolicy", JsonPrimitive(policy))
    }

    /** Queues setting the profile record's [name] to [value] (null removes it), on the record as it is when sent. */
    private suspend fun saveField(name: String, value: JsonPrimitive?) {
        saves.queue(ProfileSavePayload(changes = listOf(FieldChange(listOf(name), value))))
    }

    /**
     * Queues saving [edit] (profile/private-details, data/outbox) and returns once it's queued: the athlete's own profile shows it at once,
     * marked as waiting to upload, and the outbox sends it ([ProfileSaves]). Only the fields [edit] changes from [ProfileEdit.base] (every
     * field it sets, without one) are saved, onto the record as it is when sent. Each detail goes in exactly one place by its visibility:
     * the public record, or the tier space of that visibility; one that moves is written to its new home before its old one is trimmed, so
     * a failure part-way leaves it in both places, seen by the wider of the audience it had and the one it's getting, rather than losing
     * it. Refuses, queueing nothing, a detail this session can't hide: a non-public visibility without spaces.
     */
    suspend fun save(edit: ProfileEdit) {
        val details = queuedDetails(edit.groups, edit.details, edit.visibility)
        val sports = edit.sports?.let(ProfileSports::clean)
        // The record's fields this edit owns: Sports and who may follow only when it sets them.
        val owned =
            listOfNotNull(
                "displayName",
                "sports".takeIf { sports != null },
                "followPolicy".takeIf { edit.followPolicy != null },
            )
        fun fields(displayName: String?, sports: List<String>?, policy: String?) =
            JsonObject(
                buildMap {
                    displayName?.let { put("displayName", JsonPrimitive(it)) }
                    sports?.let { put("sports", JsonArray(it.map(::JsonPrimitive))) }
                    policy?.takeIf { it == FollowPolicy.APPROVE }?.let { put("followPolicy", JsonPrimitive(it)) }
                }
                    .filterKeys { it in owned },
            )
        val mine = fields(edit.displayName.trim().ifEmpty { null }, sports, edit.followPolicy)
        // Without a base every field it owns is sent, set or removed: each reads as differing from an unknown value.
        val was = edit.base?.let { fields(it.displayName, it.sports, it.followPolicy) } ?: JsonObject(owned.associateWith { JsonNull })
        val picture =
            when (val avatar = edit.avatar) {
                AvatarEdit.Remove -> FieldChange(AVATAR, null)
                is AvatarEdit.Reuse -> FieldChange(AVATAR, AtJson.encodeToJsonElement(BlobRef.serializer(), avatar.blob))
                else -> null
            }
        val changes = RecordMerge.diff(was, mine) + bioChanges(edit) + listOfNotNull(picture)
        val replace = edit.avatar as? AvatarEdit.Replace
        val avatar = replace?.let { QueuedAvatar(saves.newAvatarKey(), it.mimeType) }
        saves.queue(ProfileSavePayload(changes, details, avatar), replace?.bytes)
    }

    /**
     * The bio [edit] saves and its mentions, both or neither: a mention's range is true of its own text alone, so one laid onto a bio
     * another device wrote meanwhile would link other words (feed/mentions). None when the edit changes neither.
     */
    private fun bioChanges(edit: ProfileEdit): List<FieldChange> {
        val bio = publishedText(edit.description, edit.descriptionFacets, ProfileRecord.MAX_DESCRIPTION_GRAPHEMES)
        val same =
            edit.base?.let { it.description.orEmpty() == bio?.text.orEmpty() && it.descriptionFacets.orEmpty() == bio?.facets.orEmpty() }
        if (same == true) return emptyList()
        val facets = bio?.facets?.let { AtJson.encodeToJsonElement(ListSerializer(RichTextFacet.serializer()), it) }
        return listOf(
            FieldChange(listOf("description"), bio?.text?.let(::JsonPrimitive)),
            FieldChange(listOf("descriptionFacets"), facets),
        )
    }

    /**
     * Queues saving the details [groups] as [details] at [visibility], leaving the profile's other fields and details as they are when it's
     * sent (training thresholds, [saveTraining]).
     */
    internal suspend fun saveDetails(groups: Set<DetailGroup>, details: ProfileDetails, visibility: DetailsVisibility) {
        saves.queue(ProfileSavePayload(details = queuedDetails(groups, details, visibility)))
    }

    /** [groups] to queue, after refusing a detail placed where this session can't write: a tier space without the `space:` scope. */
    private fun queuedDetails(groups: Set<DetailGroup>, details: ProfileDetails, visibility: DetailsVisibility): QueuedDetails? {
        if (groups.isEmpty()) return null
        for (group in groups) if (group.isSet(details)) clients.requireSpacesFor(group.visibility(visibility) ?: Visibility.SELF)
        return QueuedDetails.of(groups, details, visibility)
    }

    /** Follows [profile]'s athlete, and returns [profile] as it now stands (following, one more follower). */
    suspend fun follow(profile: ProfileView): ProfileView {
        if (profile.viewer?.following != null) return profile
        val rkey = Tid.next(clock)
        saves.queueFollow(rkey, FollowRecord(profile.did, createdAt = clock.now()))
        val requested = profile.followPolicy == FollowPolicy.APPROVE
        pendingFollows.wrote(profile.did, AtUri("at://${clients.did.value}/${Nsid.GRAPH_FOLLOW}/$rkey"), requested)
        return pendingFollows.applyTo(profile)
    }

    /**
     * Follows a listed [account], unfollows them, or cancels the request (graph/people-lists, Following from a row), as the profile's
     * button does: reads their profile from the AppView first, for their follow policy and the follow as it stands now, and returns the
     * viewer state the write left.
     */
    suspend fun toggleFollow(account: ProfileViewBasic): ProfileViewerState {
        val current = pendingFollows.applyTo(clients.appView.query(GetProfile.method, GetProfile.Params(account.did.value)))
        val acted = if (current.viewer?.following == null) follow(current) else unfollow(current)
        return acted.viewer ?: ProfileViewerState()
    }

    /** [account] with the athlete's follows and unfollows of it laid over, until the AppView indexes them. */
    fun withOwnFollows(account: ProfileViewBasic): ProfileViewBasic = pendingFollows.applyTo(account)

    /**
     * Unfollows [profile]'s athlete, or cancels a follow request, and returns [profile] as it now stands (not following, one fewer follower
     * unless the follow was still a request), with only its public details: the tier details a follower may see go with the follow. A view
     * whose details aren't the ones this repository last showed for the athlete (never read here, or read some other way since) keeps its
     * own.
     */
    suspend fun unfollow(profile: ProfileView): ProfileView {
        val rkey = profile.viewer?.following?.rkey ?: return profile
        saves.queueUnfollow(rkey)
        pendingFollows.wrote(profile.did, null)
        val unfollowed = pendingFollows.applyTo(profile)
        // Used once: the next read of the profile lays its details again.
        val laid = laidDetails.value[profile.did]
        laidDetails.update { it - profile.did }
        return if (laid != null && laid.shown == profile.details) unfollowed.copy(details = laid.public) else unfollowed
    }
}

/** A profile record's `followPolicy` as a [FollowPolicy] value: only [FollowPolicy.APPROVE] is kept, anything else is open. */
internal fun String?.toFollowPolicy(): String = if (this == FollowPolicy.APPROVE) FollowPolicy.APPROVE else FollowPolicy.OPEN

/**
 * Every detail the athlete has set, from their [record] and their [tiers]' records, and an effective visibility for each group (see
 * [OwnProfile]). A detail a failed save left in two places shows where it's seen most widely.
 */
internal fun ownDetails(record: ProfileRecord?, tiers: Map<String, ProfileDetails>): OwnDetails {
    val sources = listOf(Visibility.PUBLIC to (record?.details ?: ProfileDetails())) + tiers.toList()
    var details = ProfileDetails()
    var visibility = DetailsVisibility()
    for (group in DetailGroup.entries) {
        val (shownTo, source) = sources.firstOrNull { (_, held) -> group.isSet(held) } ?: (Visibility.SELF to ProfileDetails())
        details = group.copy(source, details)
        visibility = group.withVisibility(visibility, shownTo)
    }
    return OwnDetails(details, visibility)
}

/** An athlete's details as a profile showed them ([shown]) and as the AppView served them ([public]). */
private data class LaidDetails(val shown: ProfileDetails?, val public: ProfileDetails?)

/** [top] with each group it doesn't set taken from [bottom]. */
private fun under(top: ProfileDetails, bottom: ProfileDetails): ProfileDetails =
    DetailGroup.entries.filterNot { it.isSet(top) }.fold(top) { acc, group -> group.copy(bottom, acc) }

/** The path of the profile record's picture. */
private val AVATAR = listOf("avatar")

/** Every profile detail the athlete has set, in [details], and an effective [visibility] for each group (see [OwnProfile]). */
internal data class OwnDetails(val details: ProfileDetails, val visibility: DetailsVisibility)
