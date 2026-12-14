package io.github.solcott.activitytracker.data.sites

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.AREA_CAP
import io.github.solcott.activitytracker.data.AREA_MAX_REQUESTS
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.readArea
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityCragView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CheckSite
import io.github.solcott.activitytracker.lexicon.app.DiveSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetActivityCrags
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.GetSiteConditions
import io.github.solcott.activitytracker.lexicon.app.GetSiteRegulars
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * The AppView's site queries (sites): a site of any kind, its visits, a dive site's conditions, its Regulars, and the check before one is
 * published. Browse and search ask for the kinds the apps show, dive by default (sites/site-kinds); Edit activity's Crag strip asks for
 * crags by name explicitly ([searchCrags], sites/crags).
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One read per thing a site page, browse, search or a form asks of the AppView.
class SiteRepository(private val clients: SessionClients) {
    /** The dives the signed-in athlete published a site from this session ([SitePublisher]), so their pages can say so. */
    val createdFrom: StateFlow<Set<AtUri>>
        field = MutableStateFlow(emptySet())

    /** Notes that a site was published from [dive]. */
    fun markCreated(dive: AtUri) = createdFrom.update { it + dive }

    /** Forgets [dive]'s note, once its page has said so. */
    fun dismissCreated(dive: AtUri) = createdFrom.update { it - dive }

    /** The site at [uri], with its names and the viewer's naming flags. */
    suspend fun site(uri: AtUri): SiteView = clients.appView.query(GetSite.method, GetSite.Params(uri)).site

    /** [site] as a stream: loading, then the site or why it couldn't be read. Each collection reads it again. */
    fun siteOutcome(uri: AtUri): Flow<Outcome<SiteView>> = outcomeFlow { site(uri) }

    /**
     * One page of the visits to [site] the viewer may see (dives, for a dive site), newest first; a venue's narrowed to [sport] when given
     * (sites/venues).
     */
    suspend fun divesPage(site: AtUri, cursor: String? = null, sport: String? = null): Outcome<Page<ActivityView, Unit>> = outcomeOf {
        val output = clients.appView.query(GetSiteVisits.method, GetSiteVisits.Params(site, cursor = cursor, sport = sport))
        Page(output.visits, Unit, output.cursor)
    }

    /** The site's conditions over the dives the viewer may see with their dive data; null when there are none. */
    suspend fun conditions(site: AtUri): Outcome<DiveSiteConditions?> = outcomeOf {
        clients.appView.query(GetSiteConditions.method, GetSiteConditions.Params(site)).conditions
    }

    /**
     * One page of [site]'s Regulars board for [period] (a `RegularsPeriod` value) and [scope], with the viewer's own entry as its meta; a
     * venue's counting only [sport]'s visits when given (sites/venues).
     */
    @Suppress("LongParameterList") // The query's own parameters, each optional but the site and the board.
    suspend fun regularsPage(
        site: AtUri,
        period: String,
        scope: String,
        cursor: String? = null,
        limit: Int? = null,
        sport: String? = null,
    ): Outcome<Page<SiteRegularEntry, RegularsMeta>> = outcomeOf {
        val output =
            clients.appView.query(
                GetSiteRegulars.method,
                GetSiteRegulars.Params(site, period = period, scope = scope, limit = limit, cursor = cursor, sport = sport),
            )
        Page(output.entries, RegularsMeta(output.viewer), output.cursor)
    }

    /**
     * The sites whose centre lies in [box] that the viewer may see, following `searchSites` cursors until there are none, or until [cap]
     * sites or [maxRequests] requests, which marks the result [AreaSites.capped] (sites/site-browse).
     */
    suspend fun areaSites(box: SearchSites.Params, cap: Int = AREA_CAP, maxRequests: Int = AREA_MAX_REQUESTS): Outcome<AreaSites> =
        outcomeOf {
            val read =
                readArea(cap, maxRequests, keyOf = SiteView::uri) { cursor ->
                    val page =
                        clients.appView.query(
                            SearchSites.method,
                            box.copy(kinds = box.kinds ?: SHOWN_KINDS, limit = Paging.MAX_LIMIT, cursor = cursor),
                        )
                    pageOf(page.sites, page.cursor)
                }
            AreaSites(read.items.take(cap), read.capped)
        }

    /** One page of sites whose current name contains [params]' query, best match first (sites/site-records). */
    suspend fun namesPage(params: SearchSiteNames.Params): Outcome<Page<SiteView, Unit>> = outcomeOf {
        val output = clients.appView.query(SearchSiteNames.method, params.copy(kinds = params.kinds ?: SHOWN_KINDS))
        Page(output.sites, Unit, output.cursor)
    }

    /** The crags near [activity]'s track, nearest first, with the one its time picks (sites/crags); its athlete's alone. */
    suspend fun activityCrags(activity: AtUri): List<ActivityCragView> =
        clients.appView.query(GetActivityCrags.method, GetActivityCrags.Params(activity)).crags

    /** Up to [limit] crags whose name contains [query], best match first (sites/crags). */
    suspend fun searchCrags(query: String, limit: Int = CRAG_SEARCH_LIMIT): List<SiteView> =
        clients.appView.query(SearchSiteNames.method, SearchSiteNames.Params(query, kinds = listOf(SiteKind.CRAG), limit = limit)).sites

    /**
     * The live sites of [kind] near enough to ([lat], [lng]), in 1e-7 degrees, to duplicate it, and how many more sites the athlete may
     * create today.
     */
    suspend fun check(lat: Int, lng: Int, kind: String = SiteKind.DIVE): CheckSite.Output =
        clients.appView.procedure(CheckSite.method, CheckSite.Input(kind, lat = lat, lng = lng))

    companion object {
        /** The kinds browse and name search show by default; a screen that offers another kind asks for it (sites/site-kinds). */
        val SHOWN_KINDS: List<String> = listOf(SiteKind.DIVE)
    }
}

/** The sites in an area, and whether there were more than [SiteRepository.areaSites] read. */
data class AreaSites(val sites: List<SiteView>, val capped: Boolean)

private const val CRAG_SEARCH_LIMIT = 10
