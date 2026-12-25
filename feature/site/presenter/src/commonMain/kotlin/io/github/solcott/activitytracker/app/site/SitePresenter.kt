package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.amenity.AmenityPlace
import io.github.solcott.activitytracker.app.amenity.rememberAmenityPicks
import io.github.solcott.activitytracker.app.amenity.rememberAmenityRows
import io.github.solcott.activitytracker.app.amenity.rememberPlaceAmenities
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.names.rememberPlaceNames
import io.github.solcott.activitytracker.app.names.sharedPlaceOf
import io.github.solcott.activitytracker.app.rememberBoardSummary
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.dataresult.dataOrNull
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

@CircuitInject(SiteScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "LongParameterList") // An event per action on the site and its dives; a crag's reports and steward status.
fun SitePresenter(
    screen: SiteScreen,
    navigator: Navigator,
    sites: SiteRepository,
    names: SegmentNames,
    reports: SiteReports,
    clubs: ClubRepository,
    clubTrails: ClubTrailRepository,
    clubSignIn: ClubSignIn,
    routes: RouteRepository,
    units: UnitsRepository,
    amenities: AmenityRepository,
    clock: Clock,
    photoReminder: PhotoReminderSetting,
    mentions: OwnTextMentions,
): SiteState {
    val uri = AtUri(screen.uri)
    val reload = rememberReload()

    // Retained, so coming back from a dive shows the site at once; the viewer's own name changes show over each read.
    val content =
        produceRetainedContentState<SiteView?>(null, reload.key) {
            combine(sites.siteOutcome(uri), names.changes, reports.changes) { outcome, _, _ ->
                outcome.mapData { site -> reports.applyTo(names.applyTo(site)) }
            }
        }
    val site = content.data
    val outline = remember(site?.record) { site?.record?.let { siteOutline(it.lat, it.lng, it.radius) } }
    // A venue's sport choice (sites/venues) narrows Regulars and Activities: each sport is its own list, read again when chosen.
    var sport by rememberRetained { mutableStateOf<String?>(null) }
    val dives =
        rememberRetainedPaging(listOf(uri, sport), idOf = { dive: ActivityView -> dive.uri }) { cursor ->
            flow { emit(sites.divesPage(uri, cursor, sport)) }
        }
    val active = site?.let { SegmentStatus.of(it.status) == SegmentStatus.ACTIVE } == true

    // Conditions and the top Regular are extra: a failed read leaves the last shown, or none, and never an error.
    val conditions = rememberRetainedExtra(reload.key) { sites.conditions(uri).dataOrNull() }
    val regulars =
        rememberBoardSummary(reload.key, sport, enabled = active, viewerOf = { it.viewer }, summary = ::RegularsSummary) {
            sites.regularsPage(uri, RegularsPeriod.ALL_TIME, LeaderboardScope.EVERYONE, limit = 1, sport = sport)
        }

    // The URI the AppView answered with: an old feed.diveSite URI (a /dive-site/ link) answers as its feed.site, and the viewer's name
    // changes must be recorded under the URI applyTo looks them up by.
    val placeNames =
        rememberPlaceNames(
            place = site?.uri ?: uri,
            currentName = site?.currentName.orEmpty(),
            proposals = remember(site?.nameProposals) { site?.nameProposals.orEmpty().toImmutableList() },
            canPropose = site?.viewer?.canProposeName == true,
            canVote = site?.viewer?.canVoteOnNames == true,
            sharedPlace = site?.let(::sharedPlaceOf),
            names = names,
        )

    // A crag's reports and its steward's status (sites/crags); nothing for any other kind of site.
    val flights = rememberSingleFlight()
    val reminder = rememberPhotoReminder(photoReminder)
    val cragStatus = rememberCragStatus(site, clubs, clubTrails, clubSignIn, flights, clock, reminder)
    val cragReports =
        rememberCragReportFields(
            site,
            reports,
            clock,
            mentions,
            navigator,
            offersStatus = cragStatus.club != null,
            openStatus = cragStatus.open,
            reminder = reminder,
        )

    // A crag's Routes card (sites/crags): its first routes of the chosen style; none at a crag without routes, and never an error.
    // A new choice each time, so a chip whose read failed (the card keeps the last style) asks again when chosen again.
    var styleChoice by rememberRetained { mutableStateOf(StyleChoice(null)) }
    val routeStyle = styleChoice.style
    val isCrag = site?.kind == SiteKind.CRAG
    val routesCard =
        rememberRetainedExtra(reload.key, site?.uri, styleChoice, enabled = isCrag) {
            val crag = site ?: return@rememberRetainedExtra null
            runSuspendCatching { routes.cragRoutes(crag.uri, routeStyle, limit = RouteTexts.CARD_ROUTES) }
                .getOrNull()
                ?.let { page ->
                    CragRoutesCard(
                        crag = crag.uri,
                        routes = page.routes.toImmutableList(),
                        summary = CragRoutesSummary(page.styleCounts.toImmutableList(), page.total),
                        climbing = crag.record.climbing,
                        style = routeStyle,
                    )
                }
        }

    // Retained but not saved: a return from a dive keeps what was open, and a new visit starts with every strip closed.
    var openStrip by rememberRetained { mutableStateOf<SiteStrip?>(null) }
    // A failed vote or proposal opens Names, where the failure shows.
    @Suppress("UnnecessaryLaunchedEffect") // Once per new failure: a SideEffect would reopen Names on every state after it.
    LaunchedEffect(placeNames.error) { if (placeNames.error != null) openStrip = SiteStrip.Names }

    // What's near the site, nearest first (places/amenities): extra, so no card and no error until it loads or when it fails. Asked by
    // the URI the AppView answered with, once the site has loaded. Its map has no camera of its own, so the card's focus frames a mark.
    val unitSystem by units.units.collectAsState()
    val nearFound = rememberPlaceAmenities(amenities, site?.uri, reload.key)
    val amenityRows = rememberAmenityRows(nearFound, AmenityPlace.Site, unitSystem)
    val amenityList = rememberAmenityPicks().list(amenityRows, AmenityCard.Nearby)

    return SiteState(
        content = content,
        outline = outline,
        conditions = conditions,
        regulars = regulars,
        dives = dives.state,
        names = placeNames,
        viewerDid = names.self.value,
        revealed = rememberRevealed(),
        openStrip = openStrip,
        reports = cragReports,
        status = cragStatus.sheet,
        routes = routesCard?.takeIf { it.summary.all > 0 || it.routes.isNotEmpty() },
        closed = remember(site) { site?.let { it.kind == SiteKind.CRAG && CragPageTexts.closed(it, clock.now()) } == true },
        sport = sport,
        amenities = amenityList,
    ) { event ->
        when (event) {
            SiteEvent.Back -> navigator.pop()
            SiteEvent.Retry -> {
                reload.retry()
                dives.retry()
            }
            is SiteEvent.OpenDive -> navigator.goTo(ActivityDetailScreen(event.uri.value))
            SiteEvent.LoadMoreDives -> dives.loadMore()
            SiteEvent.RetryDives -> dives.retry()
            SiteEvent.OpenOriginal -> site?.duplicateOf?.let { navigator.goTo(SiteScreen(it.value)) }
            SiteEvent.OpenRegulars ->
                site?.takeIf { active }?.let { navigator.goTo(SiteRegularsScreen(it.uri.value, it.currentName, it.kind, sport)) }
            is SiteEvent.OpenPhoto -> navigator.goTo(MediaGalleryScreen(event.photo.dive.value, event.photo.index))
            is SiteEvent.ToggleStrip -> openStrip = event.strip.takeIf { it != openStrip }
            is SiteEvent.OpenRoute -> navigator.goTo(RouteScreen(event.route.uri.value, event.route.crag.name))
            SiteEvent.OpenCragRoutes -> site?.let { navigator.goTo(CragRoutesScreen(it.uri.value, it.currentName)) }
            is SiteEvent.RouteStyleChosen -> styleChoice = StyleChoice(event.style)
            is SiteEvent.SportChosen -> sport = VenuePageTexts.chosenSport(site, event.sport, sport)
        }
    }
}

/** A Routes card style chosen by a chip, each choice its own (compared by identity), so choosing a style again reads it again. */
private class StyleChoice(val style: String?)
