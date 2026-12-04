package io.github.solcott.activitytracker.app.club

import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.divesites.DiveSiteRepository
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Where the New thread sheet's choices come from (clubs/club-discussions "Writing a thread"): the athlete's own activities of the last 30
 * days, the segments they starred (their `feed.segmentStar`s in `self`, [SegmentStars]) and the dive sites the AppView matched their recent
 * dives to (`ActivityView.diveSite`). Segments and dive sites are looked up for their current name and CID, since an embed is a strong ref;
 * one that can't be looked up is left out.
 */
@Inject
class ClubThreadEmbedSources(
    private val feed: FeedRepository,
    private val stars: SegmentStars,
    private val segments: SegmentRepository,
    private val diveSites: DiveSiteRepository,
) {
    /** The athlete's own activities that started in the last 30 days before [now], newest first, members of a combined one left out. */
    suspend fun activities(now: Instant): List<ClubThreadEmbedChoice.Activity> =
        feed.ownViewsStartedBetween(now - RECENT, now).filter { it.combinedInto == null }.asReversed().map(ClubThreadEmbedChoice::Activity)

    /** The athlete's starred segments, newest starred first, up to [MAX_CHOICES]; none when this session can't use stars. */
    suspend fun segments(): List<ClubThreadEmbedChoice.Segment> {
        if (!stars.canUse) return emptyList()
        val starred = (stars.starredOutcome() as? Outcome.Data)?.data.orEmpty().take(MAX_CHOICES)
        return lookUp(starred) { segments.segmentLookup(it.segment.uri).dataOrNull() }
            .distinctBy { it.uri }
            .map(ClubThreadEmbedChoice::Segment)
    }

    /** The dive sites of [activities] (newest first), each once, up to [MAX_CHOICES]. */
    suspend fun diveSites(activities: List<ActivityView>): List<ClubThreadEmbedChoice.DiveSite> {
        val sites = activities.mapNotNull { it.diveSite }.distinctBy { it.uri }.take(MAX_CHOICES)
        return lookUp(sites) { diveSites.site(it.uri) }.distinctBy { it.uri }.map(ClubThreadEmbedChoice::DiveSite)
    }

    /** [lookup] of each of [items], a few at a time and in order, dropping those that fail or find nothing. */
    private suspend fun <T, R : Any> lookUp(items: List<T>, lookup: suspend (T) -> R?): List<R> = coroutineScope {
        val permits = Semaphore(CONCURRENT_LOOKUPS)
        items.map { async { permits.withPermit { runSuspendCatching { lookup(it) }.getOrNull() } } }.awaitAll().filterNotNull()
    }

    private companion object {
        val RECENT = 30.days
        const val MAX_CHOICES = 20
        const val CONCURRENT_LOOKUPS = 4
    }
}

/** What a thread sharing [this] carries: a strong ref to the activity, segment or dive site. */
internal fun ClubThreadEmbedChoice.toEmbed(): ClubThreadEmbed =
    when (this) {
        is ClubThreadEmbedChoice.Activity -> ClubThreadEmbed.Activity(StrongRef(activity.uri, activity.cid))
        is ClubThreadEmbedChoice.Segment -> ClubThreadEmbed.Segment(StrongRef(segment.uri, segment.cid))
        is ClubThreadEmbedChoice.DiveSite -> ClubThreadEmbed.DiveSite(StrongRef(site.uri, site.cid))
    }
