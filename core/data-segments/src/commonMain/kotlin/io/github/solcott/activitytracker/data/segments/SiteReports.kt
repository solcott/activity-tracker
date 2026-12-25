package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.data.isPendingCid
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.CragConditionTag
import io.github.solcott.activitytracker.lexicon.app.CragConditions
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.WATER_TEMPS
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.StateFlow

/**
 * The athlete's crag and spot reports (sites/crags, sites/water-spots): what the rock or the water is like now, as a public
 * `feed.siteReport` in their repo with condition tags, a short note and up to [SiteReportRecord.MAX_IMAGES] photos, uploaded as trail
 * reports' are. Writes go through the outbox and show at once through [changes], which [applyTo] lays over the AppView's views until it
 * catches up.
 */
@SingleIn(SessionScope::class)
@Inject
class SiteReports(
    private val clients: SessionClients,
    private val writer: OutboxWriter,
    outbox: OutboxProcessor,
    private val clock: Clock,
    feed: FeedState,
) {
    private val held: HeldPhotos = feed.heldPhotos
    private val writes = ReportWrites(SiteReportChanges(), outbox)

    /** What the athlete changed this session, by site URI. */
    val changes: StateFlow<Map<String, SiteReportChanges>>
        get() = writes.changes

    /** The signed-in athlete, whose own reports they delete rather than report. */
    val self: Did
        get() = clients.did

    /**
     * Posts a report on [site] (its URI and CID) with the known [tags], a spot's [waterTemp] in tenths of a degree Celsius
     * ([SiteReportRecord.WATER_TEMPS]), [note] with its mentions (trimmed and cut to [SiteReportRecord.MAX_NOTE_GRAPHEMES] graphemes) and
     * [photos], at most [SiteReportRecord.MAX_IMAGES], and returns its URI. Needs a tag, a temperature or a photo.
     */
    suspend fun post(
        site: StrongRef,
        tags: Collection<String>,
        note: FacetedText?,
        photos: List<ReportPhoto>,
        waterTemp: Int? = null,
    ): AtUri {
        val known = SiteCondition.all.filter { it in tags }
        val temp = waterTemp?.takeIf { it in SiteReportRecord.WATER_TEMPS }
        require(known.isNotEmpty() || temp != null || photos.isNotEmpty()) { "Nothing to report" }
        require(photos.size <= SiteReportRecord.MAX_IMAGES) { "At most ${SiteReportRecord.MAX_IMAGES} photos" }
        val images = photos.map { clients.uploadReportPhoto(it, held) }
        val rkey = Tid.next(clock)
        val uri = AtUri.of(clients.did, Nsid.FEED_SITE_REPORT, rkey)
        val now = clock.now()
        val text = publishedText(note?.text, note?.facets, SiteReportRecord.MAX_NOTE_GRAPHEMES)
        val record =
            SiteReportRecord(
                site,
                createdAt = now,
                conditions = known,
                note = text?.text,
                noteFacets = text?.facets,
                images = images,
                waterTemp = temp,
            )
        val view =
            SiteReportView(
                uri = uri,
                cid = Cid(PENDING_CID),
                site = site.uri,
                author = ProfileViewBasic(did = clients.did, handle = clients.handle),
                conditions = known,
                images =
                    images.map { ActivityMediaView.Image(HeldPhotos.url(it.image.ref.link), alt = it.alt, aspectRatio = it.aspectRatio) },
                indexedAt = now,
                current = true,
                note = text?.text,
                noteFacets = text?.facets,
                waterTemp = temp,
            )
        writes.write(site.uri, { it.copy(posted = it.posted + view) }) {
            writer.put(Nsid.FEED_SITE_REPORT, rkey, SiteReportRecord.serializer(), record)
        }
        return uri
    }

    /** Deletes the athlete's own [report] on [site], whose [photos] (their URLs) leave the site's strip with it. */
    suspend fun delete(report: AtUri, site: AtUri, photos: List<String> = emptyList()) {
        val rkey = requireNotNull(report.rkey)
        writes.write(
            site,
            {
                it.copy(
                    posted = it.posted.filterNot { p -> p.uri == report },
                    deleted = it.deleted + report.value,
                    deletedPhotos = it.deletedPhotos + (report.value to photos.map(::blobOf).toSet()),
                )
            },
        ) {
            writer.delete(Nsid.FEED_SITE_REPORT, rkey)
        }
    }

    /** A page of [site]'s reports, newest first, with this session's changes laid over it, as an [Outcome] for a paged list. */
    suspend fun reportsPaged(site: AtUri, cursor: String?): Outcome<Page<SiteReportView, Unit>> = outcomeOf {
        clients.appView.query(GetSiteReports.method, GetSiteReports.Params(site, cursor = cursor)).let {
            val reports = applyTo(site, it.reports).let { r -> if (cursor == null) r else r.filter { v -> !isPendingCid(v.cid.value) } }
            pageOf(reports, it.cursor)
        }
    }

    /** [reports] of one site with this session's posts first (newest first) and its deletes left out. */
    fun applyTo(site: AtUri, reports: List<SiteReportView>): List<SiteReportView> {
        val change = changes.value[site.value] ?: return reports
        val pending = change.posted.filterNot { p -> reports.any { it.uri == p.uri } }.sortedByDescending { it.indexedAt }
        return (pending + reports).filterNot { it.uri.value in change.deleted }
    }

    /** [view] with this session's reports laid over its crag or spot conditions ([applySiteReportChanges], [applySpotReportChanges]). */
    fun applyTo(view: SiteView): SiteView =
        changes.value[view.uri.value]?.let {
            if (SiteKind.isWater(view.kind)) {
                view.copy(spotConditions = applySpotReportChanges(view.spotConditions, it, clock.now()))
            } else {
                view.copy(cragConditions = applySiteReportChanges(view.cragConditions, it, clock.now()))
            }
        } ?: view

    /** Forgets what this session did to the athlete's report at [report], since its refused write was discarded. */
    suspend fun discarded(report: AtUri) {
        writes.forget {
            { change ->
                change.copy(
                    posted = change.posted.filterNot { it.uri == report },
                    deleted = change.deleted - report.value,
                    deletedPhotos = change.deletedPhotos - report.value,
                )
            }
        }
    }
}

/** The athlete's changes to one site's reports this session: what they posted and deleted, and the deleted reports' photos ([blobOf]). */
data class SiteReportChanges(
    val posted: List<SiteReportView> = emptyList(),
    val deleted: Set<String> = emptySet(),
    val deletedPhotos: Map<String, Set<String>> = emptyMap(),
) {
    /** [photos] of a site's strip, which don't say whose they are, less the deleted reports'; one posted again since stays. */
    internal fun withoutDeleted(photos: List<ActivityMediaView.Image>?): List<ActivityMediaView.Image>? {
        val gone = deletedPhotos.values.flatten().toSet() - posted.flatMap { it.images }.map { blobOf(it.fullsize) }.toSet()
        return if (gone.isEmpty()) photos else photos?.filterNot { blobOf(it.fullsize) in gone }
    }
}

/** The blob a photo's [url] ends with, the same for one held on this device and as the AppView serves it. */
private fun blobOf(url: String): String = url.substringAfterLast('/')

/**
 * [served] crag conditions with [changes] laid over them at [now]: a report the AppView hasn't counted yet ([postedReports]) adds the
 * athlete as a climber unless a report of theirs from this session is counted already, its tags to their climbers and the lead to the tag
 * most climbers name (its own breaking a tie), its note as the latest, and its photos first. A deleted report's note and photos leave;
 * counts catch up with the AppView.
 */
internal fun applySiteReportChanges(served: CragConditions?, changes: SiteReportChanges, now: Instant): CragConditions? {
    val posted =
        postedReports(changes.posted, changes.deleted, served?.latestAt, now, { it.indexedAt }, { it.uri.value }) {
            it.conditions.isNotEmpty()
        }
    if (served == null && posted.pending.isEmpty()) return null
    var shown = served ?: CragConditions(climbers = 0, tags = emptyList(), photoCount = 0)
    var counted = posted.authorCounted
    for (report in posted.pending) {
        shown = shown.withReport(report, counted)
        if (report.conditions.isNotEmpty()) counted = true
    }
    return shown.copy(
        latestNote = shown.latestNote?.takeUnless { it.uri.value in changes.deleted },
        photos = changes.withoutDeleted(shown.photos),
    )
}

/** These conditions with [report] laid over them: its note and photos, and its tags counted once for its athlete unless [counted]. */
private fun CragConditions.withReport(report: SiteReportView, counted: Boolean): CragConditions {
    val photos = report.images
    val shown =
        copy(
            latestNote = if (report.note != null) report else latestNote,
            photoCount = photoCount + photos.size,
            photos = (photos + this.photos.orEmpty()).take(PHOTOS_SHOWN),
        )
    if (report.conditions.isEmpty()) return shown
    val climbers =
        (listOfNotNull(shown.lead?.let { it to (shown.leadClimbers ?: 0) }) + shown.tags.map { it.value to it.climbers })
            .toMap()
            .toMutableMap()
    if (!counted) report.conditions.forEach { climbers[it] = (climbers[it] ?: 0) + 1 }
    val lead = climbers.entries.maxWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key in report.conditions }).key
    return shown.copy(
        climbers = shown.climbers + if (counted) 0 else 1,
        lead = lead,
        leadClimbers = climbers[lead],
        tags =
            climbers
                .filterKeys { it != lead }
                .map { (value, n) -> CragConditionTag(value, climbers = n) }
                .sortedByDescending { it.climbers },
        latestAt = report.indexedAt,
    )
}
