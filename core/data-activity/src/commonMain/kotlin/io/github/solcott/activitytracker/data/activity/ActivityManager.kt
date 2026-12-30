package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.trim.ActivityTrimmer
import io.github.solcott.activitytracker.data.activity.trim.KeptSpan
import io.github.solcott.activitytracker.data.activity.trim.TrimInput
import io.github.solcott.activitytracker.data.activity.trim.TrimRules
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.OutboxEntity
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ChannelSource
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.MIN_MEMBERS
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.publishedTitle
import io.github.solcott.activitytracker.lexicon.app.rank
import io.github.solcott.activitytracker.lexicon.app.sourcesOf
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow

/**
 * Edits, deletes and ungroups the signed-in athlete's activities, through the outbox like every write, at the place each one's visibility
 * says, and changes who may see them ([setVisibility], a queued move). The feed shows what changed at once ([FeedState.rewrites],
 * [FeedState.deletes]), since the AppView serves it as it was until it catches up.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("LongParameterList", "TooManyFunctions") // Injected collaborators; every change to an activity already published.
class ActivityManager(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val outbox: OutboxProcessor,
    private val writer: OutboxWriter,
    private val streams: ActivityStreamsStore,
    private val tracks: ActivityTrackStore,
    private val sources: ActivitySourceStore,
    private val devices: ActivityDevicesStore,
    private val moves: ActivityMoves,
    private val places: ActivityPlaces,
    private val feed: FeedState,
    private val activityViews: ActivityViews,
    private val privacy: PrivacyZones,
    private val clock: Clock,
    private val activities: ActivityRepository,
    private val segmentTracks: SegmentTrackWrites,
    private val formy: FormyMirror,
    private val blueskyPosts: BlueskyPostOperation,
) {
    /**
     * Deletes [activity], its streams, its track and its original file. A main activity's other recordings go too [withRecordings], or else
     * are split off first, each to stand as an activity of its own, so none is left pointing at one that's gone.
     */
    /** Another app's copy of [activity] that deleting it removes too (feed/formy-mirror); null for none or ours. Reads the PDS. */
    suspend fun otherAppCopy(activity: ActivityView): OtherAppCopy? = formy.otherAppCopy(activity.uri)

    suspend fun delete(activity: ActivityView, withRecordings: Boolean) {
        val recordings = activity.recordings.orEmpty().map { it.uri }
        // A primary's recordings, and a combined activity's members, share its visibility, and so its place.
        val visibility = activity.visibilityOrPublic
        val members = activity.record.combined?.members.orEmpty()
        if (withRecordings) {
            recordings.forEach { queueDelete(it, visibility) }
            members.forEach { queueDelete(it, visibility) }
        } else {
            recordings.forEach { queueUngroup(it, from = activity.uri, visibility) }
            members.forEach { formy.queueSync(it) }
            feed.deletes.release(members)
        }
        queueDelete(activity.uri, visibility, recordingOf = activity.record.recordingOf)
        outbox.drain()
        // A member deleted on its own leaves its combined activity rebuilt without it, or split when one member would be left.
        activity.combinedInto?.let { combined -> without(activityViews.activity(combined), activity.uri) }
    }

    /**
     * Rewrites [activity]'s title, description, dive site, photos and sport ([edit]), leaving the rest of its record as the PDS has it, its
     * zones included. New photos upload first, so this needs a connection; media kinds this client doesn't know stay, after the photos. A
     * new sport has the AppView match the activity's segment efforts and groups again.
     */
    suspend fun edit(activity: ActivityView, edit: ActivityEdit) {
        queueRewrite(activity.uri, activity.visibilityOrPublic) { current ->
            val have = current.media.orEmpty()
            val photos =
                edit.media.take(ActivityRecord.MAX_MEDIA).mapNotNull { change ->
                    when (change) {
                        is MediaEdit.Keep ->
                            have
                                .firstOrNull { it.cid == change.cid }
                                ?.let { kept ->
                                    (kept as? ActivityMedia.Image)?.copy(alt = storedAlt(change.alt)) ?: kept
                                }
                        is MediaEdit.Add -> clients.upload(change.photo, feed.heldPhotos)
                    }
                }
            val unknown = have.filterIsInstance<ActivityMedia.Unknown>()
            val description = publishedText(edit.description, edit.descriptionFacets, ActivityRecord.MAX_DESCRIPTION_GRAPHEMES)
            current.copy(
                title = ActivityRecord.publishedTitle(edit.title),
                description = description?.text,
                descriptionFacets = description?.facets,
                dive = if (edit.diveSite == null) current.dive else current.dive.withSite(edit.diveSite),
                media = (photos + unknown).take(ActivityRecord.MAX_MEDIA).ifEmpty { null },
                cardPreview = edit.cardPreview,
                sport = edit.type?.sport ?: current.sport,
                subSport = if (edit.type != null) edit.type.subSport else current.subSport,
                clubsHidden = if (edit.clubsHidden != null) edit.clubsHidden.takeIf { it } else current.clubsHidden,
            )
        }
        outbox.drain()
    }

    /**
     * Leaves the group on [activity], the athlete's copy of another's activity accepted from an invite (feed/activity-invites): its record
     * is rewritten without `copyOf`, so the AppView drops the pair. Queued and logged like any edit; only a new invite undoes it.
     */
    suspend fun leaveCopyGroup(activity: ActivityView) {
        queueRewrite(activity.uri, activity.visibilityOrPublic) { current -> current.takeIf { it.copyOf != null }?.copy(copyOf = null) }
        outbox.drain()
    }

    /**
     * Queues [uri]'s record at [visibility] as [change] makes it from its last queued put (else as the PDS has it), with the last queued
     * visibility change laid over it ([ActivityMoves.laidOver]), lists it in the upload queue as an edit (data/upload-queue) and shows it
     * at once; nothing when [change] gives null. For the athlete's own changes only: route re-trims and migrations aren't logged.
     */
    private suspend fun queueRewrite(uri: AtUri, visibility: String, change: suspend (ActivityRecord) -> ActivityRecord?) {
        val rkey = requireNotNull(uri.rkey)
        val current = moves.laidOver(uri, db.queuedActivityRecord(clients, rkey) ?: clients.ownActivityRecord(rkey, visibility))
        val record = change(current) ?: return
        UploadLog.queued(db, clients.did.value, rkey, UploadItemEntity.KIND_EDIT, record, batchId = null, clock.now())
        writer.put(Nsid.FEED_ACTIVITY, rkey, ActivityRecord.serializer(), record, space = clients.placeOf(visibility))
        moves.keepNewTicksLast(uri)
        blueskyPosts.relinkAfterRewrite(rkey)
        formy.queueSync(uri, record.title)
        feed.rewrites.set(uri, record)
        feed.updateCached(uri) { feed.rewrites.rewritten(it, record) }
    }

    /** Whether a visibility change of [uri] is waiting to upload (feed/activity-visibility): true until its last write is sent. */
    fun visibilityWaiting(uri: AtUri): Flow<Boolean> = moves.waiting(uri)

    /** The gear [uri]'s last queued edit gives it, or null when none queued changes it. */
    suspend fun queuedGear(uri: AtUri): List<AtUri>? = moves.queuedGear(uri)

    /** The sets [uri]'s last queued edit leaves it, or null when none queued changes them (feed/set-editor). */
    suspend fun queuedSets(uri: AtUri): List<WorkoutSet>? = moves.queuedSets(uri)

    /** The figures [uri]'s queued edits change, or null when none does (record/manual-entry). */
    suspend fun queuedFigures(uri: AtUri): FiguresChange? = moves.queuedFigures(uri)

    /**
     * Reads what rebuilding the combined activity [entry] is a member of needs, for a change of [entry]'s figures ([setVisibility]): every
     * queued write of them sent first, then each read from the PDS. Null when it's in none. Throws, having changed nothing, when any of it
     * can't be sent or read: call it before queueing the edit, so the two never disagree.
     */
    @Suppress("ReturnCount") // An entry in no combined activity needs nothing read.
    suspend fun readForRebuild(entry: ActivityView): CombinedRebuild? {
        val uri = entry.combinedInto ?: return null
        drainBeforeReading(listOf(uri, entry.uri))
        val current = places.read(uri)
        val combined = current.full?.combined ?: throw XrpcException(NOT_FOUND_STATUS, "RecordNotFound", "No combined activity $uri")
        if (entry.uri !in combined.members) return null
        drainBeforeReading(combined.members)
        val members = combined.members.map { read(it) }
        val own = members.first { it.member.uri == entry.uri }.member
        // Anything recorded can only have figures typed into it that its device left out, so what it holds must be known.
        if (!ManualEntries.isManual(own.record, sources.info(own.uri) != null, own.track != null, own.streams)) {
            if (places.read(own.uri).unreadable || (own.track == null && tracks.has(own.uri))) throw FiguresUnreadableException()
        }
        val built = ActivityCombiner.combine(combined.members.first(), members.map { it.member }, clock.now(), combined.sources)
        return CombinedRebuild(entry.uri, uri, members, BuildReads(current, privacy.forPublish(), zonesOf(built.record, members)))
    }

    /**
     * Shows [activity] and each of its detail categories to [choice]'s viewers, each category capped at the activity, through the outbox
     * ([ActivityMoves]): its other recordings and combined members move with it, keeping their categories unless now wider. Returns once
     * it's queued, the athlete's views showing the change at once; throws, queueing nothing, what the session can't write. [gear], when
     * given, replaces [activity]'s gear, placed by its Gear category like any other summary field, and [crag], when given, its crag pick,
     * placed by its Map category (sites/crags), and [ticks], when given, its ticks, placed by its Ticks category (climbing/route-ticks),
     * and [venue], when given, its venue pick, placed by its Map category (sites/venues), and [sets], when given, its sets, placed by its
     * Sets category (feed/set-editor), and [figures], when given, those of a manual entry, each placed by its own category
     * (record/manual-entry), or, with [recording], those typed into a recording (feed/figure-corrections), with the combined activity it's
     * in rebuilt from [rebuild] ([readForRebuild]). Without [widenCoreCharts] (the athlete couldn't be asked, [coreChartsWiden]), core
     * charts stored narrower than the activity stay where they are rather than widen.
     */
    suspend fun setVisibility(
        activity: ActivityView,
        choice: VisibilityChoice,
        gear: List<AtUri>? = null,
        widenCoreCharts: Boolean = true,
        crag: CragChange? = null,
        ticks: TicksChange? = null,
        venue: VenueChange? = null,
        sets: SetsChange? = null,
        figures: FiguresChange? = null,
        rebuild: CombinedRebuild? = null,
        recording: RecordingCharts? = null,
    ) {
        val queue = suspend { moves.queue(activity, choice, gear, widenCoreCharts, crag, ticks, venue, sets, figures, recording) }
        if (figures == null || rebuild == null) return queue()
        val shown = feed.rewrites.current(activity.uri)
        val members =
            rebuild.members.map { data ->
                if (data.member.uri != rebuild.entry) return@map data
                val stored = data.member.record
                // The sport may have changed in the same save.
                val typed =
                    stored.copy(sport = shown?.sport ?: stored.sport, subSport = if (shown != null) shown.subSport else stored.subSport)
                val corrected =
                    if (recording == null) null else typed.corrected(figures, hasTrack = data.member.track != null, data.member.streams)
                val record = (corrected?.record ?: typed.withFigures(figures)).withGear(gear).withSetsChange(sets)
                val charts = if (corrected != null) corrected.data else data.member.streams
                val streams = if (sets == null) charts else sets.over(charts, combined = false)
                // Its track, read on the clock it had, goes with its start (feed/time-correction).
                val moved = record.startedAt - stored.startedAt
                val track = data.member.track?.map { if (moved == Duration.ZERO) it else it.copy(time = it.time + moved) }
                MemberData(data.member.copy(record = record, streams = streams, track = track), choice.capped().tiers)
            }
        val visibility = rebuild.reads.current?.recordTiers?.lastOrNull() ?: activity.visibilityOrPublic
        build(rebuild.combined, base = members.first().member.uri, members, visibility, reads = rebuild.reads, beforeWrites = queue)
    }

    /**
     * Combines [other] with [into], two of the athlete's own activities (`feed/combined-activities`). When [into] is already a combined
     * activity, [other] becomes another of its members and it's rebuilt; otherwise a new combined activity of the two starts from [into]'s
     * title, description, photos, sport and visibility, each detail category at the narrowest either has. [other] moves to [into]'s
     * visibility first. Members are never rewritten otherwise. Returns the combined activity's URI.
     *
     * Refuses [other] when it's a combined activity or another one's member, and an eleventh member.
     */
    suspend fun combine(into: ActivityView, other: ActivityView): AtUri {
        require(other.record.combined == null) { "A combined activity can't be a member" }
        require(other.combinedInto == null || other.combinedInto == into.uri) { "Already part of a combined activity" }
        require(into.combinedInto == null) { "Combine with the combined activity, not its member" }
        require(other.uri != into.uri) { "An activity can't be combined with itself" }
        val existing = into.record.combined
        val members = existing?.members.orEmpty().ifEmpty { listOf(into.uri) } + other.uri
        require(members.size <= CombinedActivity.MAX_MEMBERS) { "At most ${CombinedActivity.MAX_MEMBERS} members" }
        val visibility = into.visibilityOrPublic
        drainBeforeReading(listOf(into.uri) + members)
        if (other.visibilityOrPublic != visibility) moves.queueFollow(other.uri, visibility, other.record.title)
        val uri = if (existing != null) into.uri else AtUri.of(clients.did, Nsid.FEED_ACTIVITY, Tid.next(clock))
        build(
            uri,
            base = if (existing != null) into.record.combined?.members?.firstOrNull() ?: into.uri else into.uri,
            members.map { read(it) },
            visibility,
        )
        hideMembers(members, uri)
        return uri
    }

    /**
     * Saves [draft], another device's recording of what the athlete's own [into] recorded, as an activity of its own, and combines it with
     * [into] (`feed/import-duplicates`). See the list form.
     */
    suspend fun combine(into: OwnActivity, draft: ActivityDraft): AtUri = combine(into, listOf(draft))

    /**
     * Saves [drafts], other recordings of what the athlete's own [into] recorded, each as an activity of its own at [into]'s visibility,
     * and combines them with it: added to its combined activity when [into] is one, or a member of one, and otherwise into a new combined
     * activity starting from [into]'s title, description, photos, sport and visibility. The drafts' part is built from their own data, so
     * nothing waits for the AppView to index them; [into]'s is read as stored, so it must be sent ([OwnActivity.cid]). A new combined
     * activity is saved under [rkey] when given, so saving again rewrites it (a batch save resumed). Returns the combined activity's URI.
     *
     * The outbox drains before and after when [drain]; otherwise (a batch save, whose [drafts] have no photos) the session's [OutboxPacer]
     * sends what's queued, and only the queued writes of the activities read here are sent first. Throws [PendingWritesException], with
     * nothing saved, while one of those can't be sent: rebuilt without it, the combined activity would lose it.
     */
    suspend fun combine(into: OwnActivity, drafts: List<ActivityDraft>, rkey: String? = null, drain: Boolean = true): AtUri {
        require(drafts.isNotEmpty()) { "Nothing to combine" }
        requireNotNull(into.cid) { "The activity is still uploading" }
        if (drain) outbox.drain()
        sendQueuedOf(listOfNotNull(into.uri, into.combinedInto))
        val target = targetOf(into, drafts, rkey)
        val visibility = target?.visibility ?: into.visibility
        // Without what a run that stopped saved.
        val stored = target?.members?.minusDrafts(drafts) ?: listOf(into.uri)
        sendQueuedOf(stored)
        require(stored.size + drafts.size <= CombinedActivity.MAX_MEMBERS) { "At most ${CombinedActivity.MAX_MEMBERS} members" }
        val uri = target?.uri ?: AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey ?: Tid.next(clock))
        val placed = drafts.map { it.atVisibility(visibility) }
        val saved = publish(placed, drain)
        build(
            uri,
            base = stored.first(),
            stored.map { read(it) } + placed.zip(saved) { draft, at -> draft.member(at) },
            visibility,
            batchId = drafts.first().importBatch,
            mayBeStored = drain || target != null || queuedBefore(uri, drafts),
        )
        hideMembers(stored + saved, uri, drain)
        return uri
    }

    /**
     * Saves [drafts], one activity recorded more than once in a file (two dive computers, say), each as an activity of its own, and
     * combines them into a new combined activity starting from the first one's title, description, sport and visibility, which the rest
     * take. Built from the drafts' own data, so nothing waits for the AppView. Saved under [rkey] when given, so saving again rewrites it.
     * Returns the combined activity's URI. The outbox drains when [drain]; otherwise (a batch save, whose [drafts] have no photos) the
     * session's [OutboxPacer] sends what's queued, so it needs no connection.
     */
    suspend fun combine(drafts: List<ActivityDraft>, rkey: String? = null, drain: Boolean = true): AtUri {
        require(drafts.size in CombinedActivity.MIN_MEMBERS..CombinedActivity.MAX_MEMBERS) {
            "A combined activity has ${CombinedActivity.MIN_MEMBERS} to ${CombinedActivity.MAX_MEMBERS} members"
        }
        val visibility = drafts.first().visibility
        val placed = drafts.map { it.atVisibility(visibility) }
        val saved = publish(placed, drain)
        val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey ?: Tid.next(clock))
        build(
            uri,
            base = saved.first(),
            placed.zip(saved) { draft, at -> draft.member(at) },
            visibility,
            batchId = drafts.first().importBatch,
            mayBeStored = drain || queuedBefore(uri, drafts),
        )
        hideMembers(saved, uri, drain)
        return uri
    }

    /**
     * Turns a legacy group, [primary] and its [recordings] (`recordingOf`, which share its visibility), into a new combined activity of
     * them all, starting from [primary]'s title, description, photos, sport and visibility ([LegacyGroupMigration]). The recordings keep
     * their `recordingOf` until [clearRecordingOf]: hidden by both rules meanwhile. Returns the combined activity's URI.
     */
    suspend fun combineGroup(primary: ActivityView, recordings: List<AtUri>): AtUri {
        require(primary.record.combined == null && primary.combinedInto == null) { "Already combined" }
        val members = (listOf(primary.uri) + recordings).distinct()
        require(members.size in CombinedActivity.MIN_MEMBERS..CombinedActivity.MAX_MEMBERS) {
            "A combined activity has ${CombinedActivity.MIN_MEMBERS} to ${CombinedActivity.MAX_MEMBERS} members"
        }
        outbox.drain()
        val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, Tid.next(clock))
        // A migration the athlete didn't ask for: not listed in the upload queue.
        build(uri, base = primary.uri, members.map { read(it) }, primary.visibilityOrPublic, logged = false)
        hideMembers(members, uri)
        return uri
    }

    /**
     * Rewrites [recording], stored at [visibility], without its legacy `recordingOf`, leaving the rest of its record as it is; nothing when
     * it has none. Unlike [ungroup], the feed shows no change: the recording is a combined activity's member by now.
     */
    suspend fun clearRecordingOf(recording: AtUri, visibility: String) {
        // A migration (LegacyGroupMigration), so not logged as an edit like [queueRewrite]'s.
        val rkey = requireNotNull(recording.rkey)
        val current = db.queuedActivityRecord(clients, rkey) ?: clients.ownActivityRecord(rkey, visibility)
        if (current.recordingOf != null) {
            val record = current.copy(recordingOf = null)
            writer.put(Nsid.FEED_ACTIVITY, rkey, ActivityRecord.serializer(), record, space = clients.placeOf(visibility))
            blueskyPosts.relinkAfterRewrite(rkey)
        }
        formy.queueSync(recording)
        outbox.drain()
    }

    /** Publishes [drafts], one with its photos, several as a batch; without [drain] they're only queued, photos left out. */
    private suspend fun publish(drafts: List<ActivityDraft>, drain: Boolean): List<AtUri> =
        when {
            !drain -> activities.publishBatch(drafts.asFlow(), drain = false)
            drafts.size == 1 -> listOf(activities.publish(drafts.single()))
            else -> activities.publishAll(drafts)
        }

    /**
     * Sends the queued writes of [uris], if any, and no others, then throws [PendingWritesException] if what a combine reads of them from
     * the PDS is still queued: imports are paused, say, or another browser tab uploads them.
     */
    private suspend fun sendQueuedOf(uris: List<AtUri>) {
        val rkeys = uris.mapNotNullTo(mutableSetOf()) { it.rkey }
        suspend fun queued() = rkeys.flatMap { db.outbox().pending(clients.did.value, it) }
        if (queued().isEmpty()) return
        outbox.drain { it.rkey in rkeys }
        val left = queued().count { it.placesActivity }
        if (left > 0) throw PendingWritesException(left)
    }

    /** The combined activity recordings join: its [members] as stored now, and where it is. */
    private class CombineTarget(val uri: AtUri, val members: List<AtUri>, val visibility: String)

    /**
     * The combined activity [drafts] join when combined with [into]: [into] itself, the one it's a member of, or one this device made of it
     * that the AppView didn't serve yet when [into] was read. Null when they start a new one, at [rkey] if given.
     */
    private suspend fun targetOf(into: OwnActivity, drafts: List<ActivityDraft>, rkey: String?): CombineTarget? {
        val served = into.combinedInto?.let { activityViews.activity(it) }
        val combined = served?.record?.combined ?: into.record.combined ?: return madeHere(into, drafts, rkey)
        val uri = served?.uri ?: into.uri
        // As stored now: another recording may have joined it since [into] was read.
        val members = places.read(uri).full?.combined?.members ?: combined.members
        return CombineTarget(uri, members, served?.visibilityOrPublic ?: into.visibility)
    }

    /**
     * The combined activity of [into] in this device's upload log, as stored now, with room for [drafts]; not the one at [rkey], which
     * saving again rewrites. Throws [PendingWritesException] while it can't be sent.
     */
    private suspend fun madeHere(into: OwnActivity, drafts: List<ActivityDraft>, rkey: String?): CombineTarget? {
        fun List<AtUri>.takes() = into.uri in this && minusDrafts(drafts).size + drafts.size <= CombinedActivity.MAX_MEMBERS
        val around = into.record.startedAt
        val uri =
            db.uploads()
                .loggedRecords(clients.did.value, (around - 1.days).toEpochMilliseconds(), (around + 1.days).toEpochMilliseconds())
                .filter { it.rkey != rkey && into.uri.value in it.recordJson }
                .lastOrNull { AtJson.decodeOrNull(ActivityRecord.serializer(), it.recordJson)?.combined?.members?.takes() == true }
                ?.let { AtUri.of(clients.did, Nsid.FEED_ACTIVITY, it.rkey) } ?: return null
        sendQueuedOf(listOf(uri))
        val stored = places.read(uri)
        return stored.full?.combined?.members?.takeIf { it.takes() }?.let { CombineTarget(uri, it, stored.recordTiers.last()) }
    }

    private fun List<AtUri>.minusDrafts(drafts: List<ActivityDraft>): List<AtUri> = filterNot { member ->
        drafts.any { it.rkey != null && it.rkey == member.rkey }
    }

    /**
     * Whether the batch [drafts] come from queued the combined activity at [uri] before, in a run that stopped before marking them saved:
     * the PDS may then hold it, which [build] must read. A new one isn't anywhere yet.
     */
    private suspend fun queuedBefore(uri: AtUri, drafts: List<ActivityDraft>): Boolean {
        val batchId = drafts.first().importBatch ?: return true
        return db.uploads().ofBatch(clients.did.value, batchId, requireNotNull(uri.rkey)) != null
    }

    /**
     * Hides [members] from lists until the AppView catches up with their combined activity, [combined], withdraws their for-my records (the
     * combined activity stands for them), then sends what's queued when [drain].
     */
    private suspend fun hideMembers(members: List<AtUri>, combined: AtUri, drain: Boolean = true) {
        for (member in members) formy.queueSync(member, combined = combined)
        feed.deletes.combine(members)
        members.forEach { db.feed().deleteByUri(it.value) }
        if (drain) outbox.drain()
    }

    /**
     * Each kind of data [combined]'s members recorded and where it comes from ([DataKinds.of]), from the members as stored and the ranking
     * [combined] has (`feed/combined-sources`).
     */
    suspend fun sources(combined: ActivityView): CombinedSources {
        val members = requireNotNull(combined.record.combined) { "Not a combined activity" }.members.map { read(it).member }
        val stored = places.read(combined.uri).full?.combined?.sources ?: combined.record.combined?.sources.orEmpty()
        return CombinedSources(DataKinds.of(members, stored), DataKinds.views(members))
    }

    /**
     * Takes [kind] of [combined]'s data from [choice]: a member first, left out, or ranked by default again (`feed/combined-sources`). The
     * combined activity is rebuilt from the new ranking and written like any other change to it, keeping its title, photos and categories;
     * its members are never rewritten. Returns the kinds as they now stand.
     */
    suspend fun setSources(combined: ActivityView, kind: DataKind, choice: SourceChoice): CombinedSources {
        val members = requireNotNull(combined.record.combined) { "Not a combined activity" }.members
        if (choice is SourceChoice.Member) require(choice.uri in members) { "Not a member" }
        outbox.drain()
        val data = members.map { read(it) }
        val stored = places.read(combined.uri).full?.combined?.sources ?: combined.record.combined?.sources.orEmpty()
        val sources = DataKinds.choose(data.map { it.member }, stored, kind, choice)
        build(combined.uri, base = members.first(), data, combined.visibilityOrPublic, sources)
        outbox.drain()
        return CombinedSources(DataKinds.of(data.map { it.member }, sources), DataKinds.views(data.map { it.member }))
    }

    /** Takes [member] out of [combined], which is rebuilt without it, or split when only one member would be left. */
    suspend fun removeMember(combined: ActivityView, member: AtUri) {
        outbox.drain()
        without(combined, member)
    }

    /** Splits [combined] back into its members: it's deleted, with its streams and track, and every member stands on its own again. */
    suspend fun split(combined: ActivityView) {
        val members = requireNotNull(combined.record.combined) { "Not a combined activity" }.members
        queueDelete(combined.uri, combined.visibilityOrPublic)
        for (member in members) formy.queueSync(member)
        feed.deletes.release(members)
        outbox.drain()
    }

    private suspend fun without(combined: ActivityView, member: AtUri) {
        val members = combined.record.combined?.members.orEmpty() - member
        formy.queueSync(member)
        feed.deletes.release(listOf(member))
        if (members.size < CombinedActivity.MIN_MEMBERS) {
            split(combined)
        } else {
            build(combined.uri, base = members.first(), members.map { read(it) }, combined.visibilityOrPublic)
            outbox.drain()
        }
    }

    /** A member as stored, read from every place, with its track. */
    private suspend fun read(uri: AtUri): MemberData {
        val stored = places.read(uri)
        val record = stored.full ?: throw XrpcException(NOT_FOUND_STATUS, "RecordNotFound", "No activity $uri")
        val (summary, channels) = stored.narrowestTiers()
        return MemberData(CombineMember(uri, record, stored.data, tracks.read(uri)?.on(record)), summary + channels)
    }

    /** This draft, just queued at [uri], as a member: its own data, not yet readable anywhere else. */
    private fun ActivityDraft.member(uri: AtUri): MemberData =
        MemberData(
            CombineMember(uri, toRecord(clock.now()), streams, route.ifEmpty { null }),
            tiers,
            LocalZones(heartRateZones, powerZones, trainingLoad),
        )

    /**
     * Queues the combined activity at [uri] built from [members] ([ActivityCombiner]): its record and details at [visibility], its streams
     * and zones, and its track. A rebuild keeps the ranking (unless given [sources]), title, description, photos and categories it has, and
     * its sets once the athlete edited them (feed/combined-activities); a new one starts from [base].
     */
    private suspend fun build(
        uri: AtUri,
        base: AtUri,
        members: List<MemberData>,
        visibility: String,
        sources: List<ChannelSource>? = null,
        batchId: String? = null,
        logged: Boolean = true,
        /** False when [uri] was only just chosen, so there's nothing at it to read. */
        mayBeStored: Boolean = true,
        /** What it reads, when that was read ahead ([readForRebuild]). */
        reads: BuildReads? = null,
        /** Queued with it, once nothing is left that could fail or be refused. */
        beforeWrites: suspend () -> Unit = {},
    ) {
        val current = if (reads != null) reads.current else if (mayBeStored) places.read(uri).takeIf { it.full != null } else null
        val ranking = sources ?: current?.full?.combined?.sources.orEmpty()
        val built = ActivityCombiner.combine(base, members.map { it.member }, clock.now(), ranking)
        val trim = reads?.trim ?: privacy.forPublish()
        val sets = current?.let { editedSets(it, built.record) }
        val data = if (sets == null) built.streams else sets.over(built.streams, combined = true)
        val record = keptFrom(current?.full, built.record, trim.trim.segmentedPolylineOf(built.route)).withSetsChange(sets)
        // Data it had none of before comes from its members, never wider than the narrowest of theirs.
        val fromMembers = ActivityCombiner.narrowestTiers(visibility, members.map { it.tiers })
        val categories =
            current?.narrowestTiers()?.let { (summary, channels) -> DetailCategory.tiers(visibility, fromMembers + summary + channels) }
                ?: fromMembers
        val layout = ActivityLayout.split(record, null, uri, visibility, categories)
        if (layout.details.isNotEmpty()) clients.requireSpacesFor(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS)
        beforeWrites()
        if (logged) logBuilt(uri, rebuilt = current != null, layout.record.copy(startedAt = record.startedAt), batchId)
        rewrite(
            uri,
            layout,
            visibility,
            categories,
            built.route,
            CombinedRoute.segments(built.route),
            trim,
            combined = true,
            replacing = current != null,
            data,
            stored = current,
        ) {
            if (reads != null) reads.zones else zonesOf(built.record, members)
        }
    }

    /**
     * Zones from the member whose heart rate [built], a combined activity of [members], takes (its power's, when heart rate is left out): a
     * draft's own, else as the AppView serves them.
     */
    private suspend fun zonesOf(built: ActivityRecord, members: List<MemberData>): LocalZones? {
        val combined = built.combined
        val source = combined?.sourcesOf(StreamChannel.HEART_RATE)?.firstOrNull() ?: combined?.sourcesOf(StreamChannel.POWER)?.firstOrNull()
        if (source == null) return null
        return members.firstOrNull { it.member.uri == source }?.zones
            ?: activityViews.streams(source)?.let { LocalZones(it.heartRateZones, it.powerZones, it.trainingLoad) }
    }

    /**
     * The sets [current], a combined activity, keeps when it's rebuilt as [built], its recorded starts moved with it; null if never edited.
     */
    private fun editedSets(current: StoredActivity, built: ActivityRecord): SetsChange? {
        val sets = current.data?.takeIf { it.setsEdited == true }?.sets ?: return null
        val offset = (requireNotNull(current.full).startedAt - built.startedAt).inWholeSeconds.toInt()
        // The athlete's own list by now: one from before a later start stays, at 0.
        return SetsChange(sets.map { set -> set.copy(start = set.start?.let { (it + offset).coerceAtLeast(0) }) })
    }

    /**
     * Reads [activity] for a trim (feed/activity-trim): every place it's stored, its full track and its zones, straight from the PDS. The
     * outbox drains first, and it throws [PendingWritesException] while any write for the activity is still queued, since what's read would
     * miss it. Throws when the activity can't be trimmed ([TrimRules]) or read.
     */
    suspend fun loadForTrim(activity: ActivityView): TrimSource {
        val uri = activity.uri
        drainBeforeTrim(uri)
        val stored = places.read(uri)
        val record = stored.full ?: throw XrpcException(NOT_FOUND_STATUS, "RecordNotFound", "No activity $uri")
        val route = tracks.readOrThrow(uri)?.on(record).orEmpty()
        val isMember = activity.combinedInto != null
        require(TrimRules.canTrim(record, isOwner = true, isMember, stored.data, hasTrack = route.isNotEmpty())) {
            "This activity can't be trimmed"
        }
        val load = runSuspendCatching { activityViews.streams(uri) }.getOrNull()
        val zones = load?.let { LocalZones(it.heartRateZones, it.powerZones, it.trainingLoad) }
        return TrimSource(activity, stored, record, route, zones, segmentTracks.marks(uri))
    }

    /**
     * Queues [source]'s activity cut to [span] and rewritten in place: the same record key, visibility and categories, its record, details,
     * streams, track and segment track rebuilt from what's kept ([ActivityTrimmer]). Needs no connection: the writes go through the outbox.
     * Throws [PendingWritesException] if a write for the activity was queued since it was read.
     */
    suspend fun trim(source: TrimSource, span: KeptSpan) {
        val activity = source.activity
        val uri = activity.uri
        val rkey = requireNotNull(uri.rkey)
        val left = db.outbox().pending(clients.did.value, rkey).size
        if (left > 0) throw PendingWritesException(left)
        val input = source.input
        require(!span.isWhole(input)) { "A trim keeps less than the whole activity" }
        val visibility = activity.visibilityOrPublic
        val record = source.record
        val keptRoute = ActivityTrimmer.route(source.route, record.startedAt, span)
        val trim = privacy.forPublish()
        val cut =
            ActivityTrimmer.record(record, input, span).let { if (source.stored.coreIsNarrower) CardPreviewData.withoutCore(it) else it }
        // Without a stored track there's nothing to draw the kept part from, so the polyline stays as published rather than going.
        val trimmed =
            if (source.route.isEmpty()) {
                cut
            } else {
                val line = trim.trim.polylineOf(keptRoute)
                cut.copy(polyline = line?.polyline, polylineGaps = line?.gaps)
            }
        val categories = source.stored.narrowestTiers().let { (summary, channels) -> DetailCategory.tiers(visibility, summary + channels) }
        val layout = ActivityLayout.split(trimmed, null, uri, visibility, categories)
        logBuilt(uri, rebuilt = true, layout.record.copy(startedAt = trimmed.startedAt), batchId = null)
        rewrite(
            uri,
            layout,
            visibility,
            categories,
            keptRoute,
            // Stored on the clock it was recorded by, as the whole one was (feed/time-correction).
            listOf(RecordedTrack.stored(keptRoute, trimmed)),
            trim,
            combined = false,
            replacing = true,
            input.streams?.let { ActivityTrimmer.streams(it, span) },
            marks = source.marks,
            stored = source.stored,
        ) {
            // The zones stay as stored, unless the device's training load needs scaling to what's kept.
            source.zones?.let { zones ->
                LocalZones(
                    zones.heartRate,
                    zones.power,
                    zones.trainingLoad?.let { ActivityTrimmer.trainingLoad(it, input, span, record.movingTime) },
                )
            }
        }
        outbox.drain()
    }

    /**
     * Queues [layout] at [uri] with what goes with it: its details narrowest first and its record at [visibility]; its full [route] as the
     * track (one `trkseg` per [trackSegments]) with its segment track trimmed by [trim], or, with no route, deletes of both when
     * [replacing]; and [data] as its streams with the [zones] it takes. The feed shows it at once.
     */
    @Suppress("LongParameterList") // Everything a rebuilt activity is written as.
    private suspend fun rewrite(
        uri: AtUri,
        layout: ActivityLayout,
        visibility: String,
        categories: Map<String, String>,
        route: List<LocationSample>,
        trackSegments: List<List<LocationSample>>,
        trim: PublishTrim,
        combined: Boolean,
        replacing: Boolean,
        data: ActivityStreamData?,
        marks: SegmentTrackMarks = SegmentTrackMarks(),
        stored: StoredActivity? = null,
        zones: suspend () -> LocalZones?,
    ) {
        val record = layout.record
        queueLayout(layout, uri, visibility, stored)
        val mapTier = DetailCategory.tiers(visibility, categories).getValue(DetailCategory.MAP)
        val published = privacy.published(uri, visibility, mapTier, route, trim)
        if (route.isNotEmpty()) {
            tracks.put(uri, Gpx.writeSegments(record.title ?: record.sport, record.sport, trackSegments).encodeToByteArray())
            segmentTracks.put(uri, route, published, combined = combined, replacing = replacing, marks = marks)
        } else if (replacing) {
            tracks.delete(uri)
            segmentTracks.delete(uri)
        }
        data?.let {
            val local = zones()
            val rebuilt = ActivityStreams(it, visibility, categories, local?.heartRate, local?.power, local?.trainingLoad)
            streams.put(uri, rebuilt)
            // The detail page's charts show these at once, as its figures show the record, until the AppView indexes them.
            rebuilt.servedAs(uri)?.let { served -> feed.localStreams.set(uri, served) }
        }
        formy.queueSync(uri, record.title)
        feed.rewrites.set(uri, record)
        feed.updateCached(uri) { feed.rewrites.rewritten(it, record) }
    }

    /**
     * Lists the combined activity at [uri] in the upload queue: a new one, or an edit when [rebuilt] (data/upload-queue). [record] holds
     * the exact start even of a hidden one: the log stays on this device, and the duplicate check reads it.
     */
    private suspend fun logBuilt(uri: AtUri, rebuilt: Boolean, record: ActivityRecord, batchId: String?) {
        val kind = if (rebuilt) UploadItemEntity.KIND_EDIT else UploadItemEntity.KIND_NEW
        UploadLog.queued(db, clients.did.value, requireNotNull(uri.rkey), kind, record, batchId, clock.now())
    }

    /**
     * [layout]'s details records, narrowest first, then its activity record at [visibility]. Each keeps the fields the record [stored] at
     * its place holds that this version doesn't know (data/outbox), so a rebuild drops none and none moves to another tier.
     */
    private suspend fun queueLayout(layout: ActivityLayout, uri: AtUri, visibility: String, stored: StoredActivity? = null) {
        val rkey = requireNotNull(uri.rkey)
        if (layout.details.isNotEmpty()) clients.requireSpacesFor(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS)
        for (tier in layout.tiersNarrowestFirst) {
            val built = layout.details[tier] ?: continue
            val details = AtJson.keepingUnknown(ActivityDetailsRecord.serializer(), built, stored?.places?.get(tier)?.details)
            writer.put(Nsid.FEED_ACTIVITY_DETAILS, rkey, ActivityDetailsRecord.serializer(), details, space = clients.placeOf(tier))
        }
        val record = AtJson.keepingUnknown(ActivityRecord.serializer(), layout.record, stored?.places?.get(visibility)?.activity)
        writer.put(Nsid.FEED_ACTIVITY, rkey, ActivityRecord.serializer(), record, space = clients.placeOf(visibility))
        blueskyPosts.relinkAfterRewrite(rkey)
    }

    /**
     * Whether saving [activity] with [choice] would make its core charts (elevation, distance and the like) more visible than they are: it
     * was published before detail categories, with its one streams record narrower than the activity is to be, and core charts always go
     * with the activity. The athlete is asked first. Null when the PDS can't be read now (offline): the save is then queued with
     * `widenCoreCharts = false` ([setVisibility]), which keeps them where they are if it would widen them.
     */
    suspend fun coreChartsWiden(activity: ActivityView, choice: VisibilityChoice): Boolean? {
        val stored = runSuspendCatching { places.read(activity.uri) }.getOrNull() ?: return null
        val core = stored.coreTier
        return core != null && !stored.isSplit && Visibility.rank(Visibility.known(choice.capped().activity)) < Visibility.rank(core)
    }

    /** Splits [recording] off the activity it records, [from], at [visibility] (both's), to stand as an activity of its own. */
    suspend fun ungroup(recording: AtUri, from: AtUri, visibility: String = Visibility.PUBLIC) {
        queueUngroup(recording, from, visibility)
        outbox.drain()
    }

    /**
     * Sends every queued write, then throws [PendingWritesException] if an activity, details or streams write of [uris] is still queued
     * (unsent or rejected): a combine reads its members from every place, so each must be published as last saved.
     */
    private suspend fun drainBeforeReading(uris: List<AtUri>) {
        outbox.drain()
        val rkeys = uris.mapNotNullTo(mutableSetOf()) { it.rkey }
        val left = outbox.drain { it.rkey in rkeys && it.placesActivity }
        if (left > 0) throw PendingWritesException(left)
    }

    /**
     * Sends every queued write, then throws [PendingWritesException] if any write for [uri] is still queued: a trim reads the activity, its
     * streams and its track back from the PDS, and rewrites them all.
     */
    private suspend fun drainBeforeTrim(uri: AtUri) {
        outbox.drain()
        val rkey = requireNotNull(uri.rkey)
        val left = outbox.drain { it.rkey == rkey }
        if (left > 0) throw PendingWritesException(left)
    }

    private suspend fun queueDelete(uri: AtUri, visibility: String, recordingOf: AtUri? = null) {
        val rkey = requireNotNull(uri.rkey)
        // Its delete counts with other changes (data/upload-queue).
        UploadLog.removed(db, clients.did.value, rkey)
        moves.dropNewTicks(uri)
        writer.delete(Nsid.FEED_ACTIVITY, rkey, clients.placeOf(visibility))
        streams.delete(uri)
        tracks.delete(uri)
        segmentTracks.delete(uri)
        sources.delete(uri)
        devices.delete(uri)
        // Its copy shared with other apps (feed/formy-mirror), whichever app wrote it: the activity it stood for is gone.
        writer.delete(Nsid.FORMY_ACTIVITY, rkey, null)
        // A copy an interrupted move left at another place goes too, last, so a refusal can't hold back the rest. Deleting what isn't
        // there counts as done, and a session that can't write activities to spaces never put one there.
        for (other in Visibility.all - Visibility.known(visibility)) {
            if (other == Visibility.PUBLIC || clients.canWriteToSpaces(Nsid.FEED_ACTIVITY)) {
                writer.delete(Nsid.FEED_ACTIVITY, rkey, clients.placeOf(other))
            }
        }
        feed.deletes.delete(uri)
        db.feed().deleteByUri(uri.value)
        recordingOf?.let { feed.updateCached(it, feed.deletes::applyTo) }
    }

    private suspend fun queueUngroup(recording: AtUri, from: AtUri, visibility: String) {
        queueRewrite(recording, visibility) { it.copy(recordingOf = null) }
        feed.deletes.ungroup(recording)
        feed.updateCached(from, feed.deletes::applyTo)
    }
}

/** A member to combine, with each detail category's narrowest tier, and, for a draft, its zones. */
internal class MemberData(val member: CombineMember, val tiers: Map<String, String>, val zones: LocalZones? = null)

/** What a rebuild reads besides its members: the combined activity as stored, how to trim its route, and the zones it takes. */
internal class BuildReads(val current: StoredActivity?, val trim: PublishTrim, val zones: LocalZones?)

/** The combined activity [entry] is a member of, read for a rebuild with [entry]'s figures changed ([ActivityManager.readForRebuild]). */
class CombinedRebuild
internal constructor(
    internal val entry: AtUri,
    internal val combined: AtUri,
    internal val members: List<MemberData>,
    internal val reads: BuildReads,
)

internal class LocalZones(val heartRate: ZoneSnapshot?, val power: ZoneSnapshot?, val trainingLoad: TrainingLoad?)

/**
 * The athlete's own activity as read for a trim ([ActivityManager.loadForTrim]): its record as stored, its full-resolution route (empty
 * without GPS) and its streams, which the trim screen previews and [ActivityManager.trim] cuts.
 */
class TrimSource
internal constructor(
    val activity: ActivityView,
    internal val stored: StoredActivity,
    val record: ActivityRecord,
    val route: List<LocationSample>,
    internal val zones: LocalZones?,
    internal val marks: SegmentTrackMarks,
) {
    /** What the trim works over. */
    val input: TrimInput = TrimInput(record.startedAt, record.elapsedTime.toInt(), stored.data, route)
}

/**
 * [built] with [line] as its polyline, and what the athlete gave the combined activity so far ([kept], when it's rebuilt): its title,
 * description, photos, type, ticks, crag and venue picks and Bluesky post.
 */
private fun keptFrom(kept: ActivityRecord?, built: ActivityRecord, line: SegmentedPolyline?): ActivityRecord =
    built.copy(
        polyline = line?.polyline,
        polylineGaps = line?.gaps,
        title = kept?.title ?: built.title,
        // With its mentions, which are true of that text alone (feed/mentions).
        description = kept?.description ?: built.description,
        descriptionFacets = if (kept?.description != null) kept.descriptionFacets else built.descriptionFacets,
        media = kept?.media ?: built.media,
        sport = kept?.sport ?: built.sport,
        subSport = kept?.subSport ?: built.subSport,
        // Its own, which the athlete may have cleared, never the members' again (climbing/route-ticks, sites/crags, sites/venues).
        ticks = if (kept != null) kept.ticks else built.ticks,
        crag = if (kept != null) kept.crag else built.crag,
        venue = if (kept != null) kept.venue else built.venue,
        // Its own Bluesky post, never a member's (feed/bluesky-cross-post).
        blueskyPost = kept?.blueskyPost,
        // Kept off club feeds when the rebuilt activity was or a member is (clubs/club-feed).
        clubsHidden = true.takeIf { kept?.clubsHidden == true || built.clubsHidden == true },
        // And the fields another version or app wrote, which this one doesn't know (data/outbox).
        unknownFields = kept?.unknownFields ?: built.unknownFields,
    )

private const val NOT_FOUND_STATUS = 400

/** The collections an activity keeps by tier, so a queued write of one names a place. */
private val PLACED_COLLECTIONS = setOf(Nsid.FEED_ACTIVITY, Nsid.FEED_ACTIVITY_DETAILS, Nsid.FEED_ACTIVITY_STREAMS)

/** Whether this write changes what the places hold of an activity: its record, details or streams, or where they are. */
private val OutboxEntity.placesActivity: Boolean
    get() = collection in PLACED_COLLECTIONS || operation == ActivityMoves.KIND
