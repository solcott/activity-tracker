package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.ownBlob
import io.github.solcott.activitytracker.data.activity.placeOf
import io.github.solcott.activitytracker.data.activity.storedAlt
import io.github.solcott.activitytracker.data.activity.undoingOnFailure
import io.github.solcott.activitytracker.data.activity.upload
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.data.isPendingCid
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.updateAt
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditionTag
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import io.github.solcott.activitytracker.lexicon.app.TrailPhotoView
import io.github.solcott.activitytracker.lexicon.app.TrailReportRecord
import io.github.solcott.activitytracker.lexicon.app.TrailReportView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.app.surface
import io.github.solcott.activitytracker.lexicon.atproto.GetRecord
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The athlete's trail reports (segments/trail-reports): what a segment is like now, as a public `feed.trailReport` in their repo with
 * condition tags, a short note and up to [TrailReportRecord.MAX_IMAGES] photos. A photo is new (picked and re-encoded by the device without
 * its metadata) or shared from one of the athlete's own activities, whose already re-encoded bytes are read from wherever that activity
 * keeps them and uploaded again as a new public blob, so nothing links the copy back to the activity. Writes go through the outbox and show
 * at once through [changes], which [applyTo] lays over the AppView's views until it catches up.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // The writes, the reads with this session's changes laid over them, and the photo uploads they need.
class TrailReports(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val clock: Clock,
    feed: FeedState,
) {
    private val held: HeldPhotos = feed.heldPhotos
    private val mutex = Mutex()

    /** The photo URLs removed this session, by report, held under [mutex]: what [discarded] puts back. */
    private val photosRemoved = mutableMapOf<AtUri, Set<String>>()

    /** What the athlete changed this session, by segment URI. */
    val changes: StateFlow<Map<String, TrailReportChanges>>
        field = MutableStateFlow(emptyMap())

    /** The signed-in athlete, whose own reports they delete rather than report. */
    val self: io.github.solcott.activitytracker.lexicon.Did
        get() = clients.did

    /**
     * Posts a report on [segment] (its URI and CID) with the known [tags], [note] with its mentions (trimmed and cut to
     * [TrailReportRecord.MAX_NOTE_GRAPHEMES] graphemes) and [photos], at most [TrailReportRecord.MAX_IMAGES], and returns its URI. Needs a
     * tag or a photo. [club] posts it for an organization club (clubs/trail-stewards), which the AppView shows while the athlete holds
     * owner, admin or steward there; until it lists the report, it shows as the athlete's own.
     */
    suspend fun post(
        segment: StrongRef,
        tags: Collection<String>,
        note: FacetedText?,
        photos: List<ReportPhoto>,
        club: io.github.solcott.activitytracker.lexicon.Did? = null,
    ): AtUri {
        val known = TrailCondition.known(tags)
        require(known.isNotEmpty() || photos.isNotEmpty()) { "Nothing to report" }
        require(photos.size <= TrailReportRecord.MAX_IMAGES) { "At most ${TrailReportRecord.MAX_IMAGES} photos" }
        val images = photos.map { uploadPhoto(it) }
        val rkey = Tid.next(clock)
        val uri = AtUri.of(clients.did, Nsid.FEED_TRAIL_REPORT, rkey)
        val now = clock.now()
        val text = publishedText(note?.text, note?.facets, TrailReportRecord.MAX_NOTE_GRAPHEMES)
        val record =
            TrailReportRecord(
                segment,
                conditions = known,
                note = text?.text,
                noteFacets = text?.facets,
                images = images,
                club = club,
                createdAt = now,
            )
        val view =
            TrailReportView(
                uri = uri,
                cid = Cid(PENDING_CID),
                segment = segment.uri,
                author = ProfileViewBasic(did = clients.did, handle = clients.handle),
                conditions = known,
                note = text?.text,
                noteFacets = text?.facets,
                images =
                    images.map { ActivityMediaView.Image(HeldPhotos.url(it.image.ref.link), alt = it.alt, aspectRatio = it.aspectRatio) },
                indexedAt = now,
                current = true,
            )
        write(segment.uri, { it.copy(posted = it.posted + view) }) {
            writer.put(Nsid.FEED_TRAIL_REPORT, rkey, TrailReportRecord.serializer(), record)
        }
        return uri
    }

    /** Deletes the athlete's own [report]. */
    suspend fun delete(report: TrailReportView) = delete(report.uri, report.segment)

    /** Deletes the athlete's own report [report] on [segment]. */
    suspend fun delete(report: AtUri, segment: AtUri) {
        val rkey = requireNotNull(report.rkey)
        write(segment, { it.copy(deleted = it.deleted + report.value, posted = it.posted.filterNot { p -> p.uri == report }) }) {
            writer.delete(Nsid.FEED_TRAIL_REPORT, rkey)
        }
    }

    /** Removes the athlete's own [photo] from its report, read fresh from their PDS; its report's last photo, with no tags, deletes it. */
    suspend fun removePhoto(photo: TrailPhotoView) {
        val record = recordOf(photo.report)
        val kept = record.images.filterIndexed { index, _ -> index != photo.position - 1 }
        if (kept.isEmpty() && TrailCondition.known(record.conditions).isEmpty()) return delete(photo.report, photo.segment)
        writeWithoutPhoto(photo.segment, photo.report, photo.image.fullsize) {
            writer.put(
                Nsid.FEED_TRAIL_REPORT,
                requireNotNull(photo.report.rkey),
                TrailReportRecord.serializer(),
                record.copy(images = kept),
            )
        }
    }

    /**
     * Removes the photo at [position] (from 1) from the athlete's own [report], whose [record] it rewrites; the last photo of a report with
     * no tags deletes it.
     */
    suspend fun removePhoto(report: TrailReportView, record: TrailReportRecord, position: Int) {
        val kept = record.images.filterIndexed { index, _ -> index != position - 1 }
        if (kept.isEmpty() && TrailCondition.known(record.conditions).isEmpty()) return delete(report)
        val rkey = requireNotNull(report.uri.rkey)
        val removed = report.images.getOrNull(position - 1)?.fullsize
        writeWithoutPhoto(report.segment, report.uri, removed) {
            writer.put(Nsid.FEED_TRAIL_REPORT, rkey, TrailReportRecord.serializer(), record.copy(images = kept))
        }
    }

    /** [report]'s record as the athlete's PDS holds it, for [removePhoto]. */
    suspend fun recordOf(report: TrailReportView): TrailReportRecord = recordOf(report.uri)

    private suspend fun recordOf(report: AtUri): TrailReportRecord =
        AtJson.decodeFromJsonElement(
            TrailReportRecord.serializer(),
            clients.pds
                .query(GetRecord.method, GetRecord.Params(clients.did.value, Nsid.FEED_TRAIL_REPORT, requireNotNull(report.rkey)))
                .value,
        )

    /** A page of [segment]'s reports, newest first, with this session's changes laid over it. */
    suspend fun reportsPage(segment: AtUri, cursor: String? = null): GetTrailReports.Output =
        clients.appView.query(GetTrailReports.method, GetTrailReports.Params(segment, cursor = cursor)).let {
            it.copy(
                reports = applyTo(segment, it.reports).let { r -> if (cursor == null) r else r.filter { v -> !isPendingCid(v.cid.value) } },
            )
        }

    /** [reportsPage] as an [Outcome], for a paged list. */
    suspend fun reportsPaged(segment: AtUri, cursor: String?): Outcome<Page<TrailReportView, Unit>> = outcomeOf {
        reportsPage(segment, cursor).let { pageOf(it.reports, it.cursor) }
    }

    /** A page of photos, as [photosPage], with a trail's official photo as the first page's header (segments/path-media). */
    suspend fun photosPaged(segment: AtUri?, path: AtUri?, cursor: String?): Outcome<Page<TrailPhotoView, OfficialPhotoView?>> = outcomeOf {
        photosPage(segment, path, cursor).let { Page(it.photos, it.official, it.cursor) }
    }

    /**
     * A page of photos of [segment]'s reports, or of [path]'s, with this session's deletes and removals left out. A segment's first page
     * starts with the photos of the reports posted this session that the AppView hasn't listed yet, as [applyTo] lists those reports first,
     * so a photo's place among them is the same in the list, on the page's strip and here.
     */
    suspend fun photosPage(segment: AtUri? = null, path: AtUri? = null, cursor: String? = null): GetTrailPhotos.Output =
        clients.appView.query(GetTrailPhotos.method, GetTrailPhotos.Params(segment, path = path, cursor = cursor)).let {
            val pending = if (segment != null && path == null && cursor == null) pendingPhotos(segment, it.photos) else emptyList()
            it.copy(photos = applyTo(pending + it.photos))
        }

    /** The photos of [segment]'s reports posted this session that aren't among [served] yet, newest report first. */
    private fun pendingPhotos(segment: AtUri, served: List<TrailPhotoView>): List<TrailPhotoView> {
        val listed = served.map { it.report }.toSet()
        return pendingPosts(segment) { it.uri in listed }.flatMap { it.photoViews() }
    }

    /** This session's posts on [segment] that [served] doesn't say are listed already, newest first. */
    private fun pendingPosts(segment: AtUri, served: (TrailReportView) -> Boolean): List<TrailReportView> =
        changes.value[segment.value]?.posted.orEmpty().filterNot(served).sortedByDescending { it.indexedAt }

    /** [path]'s conditions rolled up from its segments, with this session's deletes and removed photos left out of its strip. */
    suspend fun pathConditions(path: AtUri): GetPathConditions.Output =
        clients.appView.query(GetPathConditions.method, GetPathConditions.Params(path)).let { it.copy(photos = applyTo(it.photos)) }

    /** [view] with this session's reports laid over its conditions. */
    fun applyTo(view: SegmentView): SegmentView =
        changes.value[view.uri.value]?.let { view.copy(conditions = applyReportChanges(view.conditions, it, clock.now())) } ?: view

    /** [reports] of one segment with this session's posts first (newest first) and its deletes and removed photos left out. */
    fun applyTo(segment: AtUri, reports: List<TrailReportView>): List<TrailReportView> {
        val change = changes.value[segment.value] ?: return reports
        val pending = pendingPosts(segment) { p -> reports.any { it.uri == p.uri } }
        return (pending + reports)
            .filterNot { it.uri.value in change.deleted }
            .map { r -> r.copy(images = r.images.filterNot { it.fullsize in change.removedPhotos }) }
    }

    /** [photos] with this session's deleted reports' and removed photos left out. */
    fun applyTo(photos: List<TrailPhotoView>): List<TrailPhotoView> {
        val all = changes.value.values
        val deleted = all.flatMap { it.deleted }.toSet()
        val removed = all.flatMap { it.removedPhotos }.toSet()
        return photos.filterNot { it.report.value in deleted || it.image.fullsize in removed }
    }

    private suspend fun uploadPhoto(photo: ReportPhoto): ActivityMedia.Image = clients.uploadReportPhoto(photo, held)

    /** Forgets what this session did to the athlete's report at [report], since its refused write was discarded. */
    suspend fun discarded(report: AtUri) {
        mutex.withLock {
            val photos = photosRemoved.remove(report).orEmpty()
            changes.update { all ->
                all.mapValues { (_, change) ->
                    change.copy(
                        posted = change.posted.filterNot { it.uri == report },
                        deleted = change.deleted - report.value,
                        removedPhotos = change.removedPhotos - photos,
                    )
                }
            }
        }
    }

    /** Lays the photo at [url] of [report] on [segment] over as removed, and [queue]s the rewrite. */
    private suspend fun writeWithoutPhoto(segment: AtUri, report: AtUri, url: String?, queue: suspend () -> Unit) {
        write(segment, { it.copy(removedPhotos = it.removedPhotos + listOfNotNull(url)) }) {
            queue()
            if (url != null) photosRemoved[report] = photosRemoved[report].orEmpty() + url
        }
    }

    private suspend fun write(segment: AtUri, change: (TrailReportChanges) -> TrailReportChanges, queue: suspend () -> Unit) {
        mutex.withLock {
            val previous = changes.value
            changes.updateAt(segment.value, TrailReportChanges(), change)
            undoingOnFailure({ changes.value = previous }) { queue() }
        }
        outbox.drain()
    }
}

/** Uploads a report's [photo] as a new public blob: a new one as picked, a shared one's bytes read from where its activity keeps them. */
internal suspend fun SessionClients.uploadReportPhoto(photo: ReportPhoto, held: HeldPhotos): ActivityMedia.Image =
    when (photo) {
        is ReportPhoto.New -> upload(photo.photo, held).copy(alt = storedAlt(photo.alt ?: photo.photo.alt))
        is ReportPhoto.Shared -> {
            val image = photo.image
            val place = placeOf(photo.visibility)
            val bytes = requireNotNull(ownBlob(Cid(image.image.ref.link), place)) { "That photo isn't there any more" }
            val ratio = image.aspectRatio
            upload(NewPhoto(bytes, image.image.mimeType, ratio?.width ?: 1, ratio?.height ?: 1), held)
                .copy(alt = storedAlt(photo.alt ?: image.alt))
        }
    }

/** A photo for a report: a new one picked on the device, or one of the athlete's own activity photos and that activity's visibility. */
sealed interface ReportPhoto {
    val alt: String?

    data class New(val photo: NewPhoto, override val alt: String? = null) : ReportPhoto

    data class Shared(val image: ActivityMedia.Image, val visibility: String, override val alt: String? = null) : ReportPhoto {
        /** Sharing makes a public copy of a photo from a ride that isn't public, so the athlete is asked first. */
        val fromNonPublic: Boolean
            get() = visibility != Visibility.PUBLIC
    }
}

/** The athlete's changes to one segment's reports this session: what they posted, deleted, and the photo URLs they removed. */
data class TrailReportChanges(
    val posted: List<TrailReportView> = emptyList(),
    val deleted: Set<String> = emptySet(),
    val removedPhotos: Set<String> = emptySet(),
)

/**
 * [served] conditions with [changes] laid over them at [now]. A report the AppView hasn't counted yet ([postedReports]) shows at once, as
 * the AppView would count it: the athlete is one more rider unless a report of theirs from this session is counted already, its tags add to
 * their riders, closed leads when it names it and otherwise the surface tag the most riders name does (its own breaking a tie), its note
 * becomes the latest, and its photos go first. Deleted reports' and removed photos leave the strip; their counts catch up when the AppView
 * does. A report of theirs from an earlier session isn't known here, so a second report then may show one rider too many until the AppView
 * counts it.
 */
internal fun applyReportChanges(served: TrailConditions?, changes: TrailReportChanges, now: Instant): TrailConditions? {
    val posted =
        postedReports(changes.posted, changes.deleted, served?.latestAt, now, { it.indexedAt }, { it.uri.value }) {
            it.conditions.isNotEmpty()
        }
    if (served == null && posted.pending.isEmpty()) return null
    val start = served ?: TrailConditions(riders = 0, tags = emptyList(), photoCount = 0)
    var counted = posted.authorCounted
    val conditions =
        posted.pending.fold(start) { shown, report ->
            shown.withPosted(report, riderCounted = counted).also { if (report.conditions.isNotEmpty()) counted = true }
        }
    val photos = conditions.photos.filterNot { it.report.value in changes.deleted || it.image.fullsize in changes.removedPhotos }
    return conditions.copy(
        photos = photos,
        latestNote = conditions.latestNote?.takeUnless { it.uri.value in changes.deleted },
    )
}

/**
 * These conditions with the posted [report] counted as the newest: a tagged one adds a rider and its tags' riders unless the athlete is
 * [riderCounted] already, and decides the lead ([leadAfter]); any adds its note and photos.
 */
private fun TrailConditions.withPosted(report: TrailReportView, riderCounted: Boolean): TrailConditions {
    val reported = report.conditions
    val posted = report.photoViews()
    val withMedia =
        copy(
            latestNote = if (report.note != null) report else latestNote,
            photoCount = photoCount + posted.size,
            photos = (posted + photos).take(PHOTOS_SHOWN),
        )
    if (reported.isEmpty()) return withMedia
    val riders = (listOfNotNull(lead?.let { it to (leadRiders ?: 0) }) + tags.map { it.value to it.riders }).toMap().toMutableMap()
    if (!riderCounted) reported.forEach { riders[it] = (riders[it] ?: 0) + 1 }
    val newLead = leadAfter(reported, riders)
    return withMedia.copy(
        lead = newLead,
        leadRiders = newLead?.let(riders::get),
        riders = this.riders + if (riderCounted) 0 else 1,
        latestAt = report.indexedAt,
        tags =
            riders
                .filter { (tag, count) -> tag != newLead && count > 0 }
                .map { (tag, count) -> TrailConditionTag(tag, riders = count) }
                .sortedWith(compareByDescending<TrailConditionTag> { it.riders }.thenBy { TrailCondition.all.indexOf(it.value) }),
    )
}

/**
 * What leads once a report with [reported] tags is the newest, given each tag's [riders]: closed when it names it, else the surface tag the
 * most riders name, one it names winning a tie and then the current lead, as the AppView decides (`summarizeConditions`).
 */
private fun TrailConditions.leadAfter(reported: List<String>, riders: Map<String, Int>): String? =
    if (TrailCondition.CLOSED in reported) {
        TrailCondition.CLOSED
    } else {
        TrailCondition.surface
            .filter { (riders[it] ?: 0) > 0 }
            .maxWithOrNull(
                compareBy<String> { riders.getValue(it) }.thenBy { it in reported }.thenBy { it == lead },
            )
    }

/** This report's photos as the photo viewer lists them, in order. */
private fun TrailReportView.photoViews(): List<TrailPhotoView> = images.mapIndexed { index, image ->
    TrailPhotoView(
        image,
        report = uri,
        cid = cid,
        position = index + 1,
        segment = segment,
        author = author,
        conditions = conditions,
        indexedAt = indexedAt,
    )
}

/** How many photos a segment's conditions show. */
internal const val PHOTOS_SHOWN = 4
