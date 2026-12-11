package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.PublishCheck
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.checkThenPublish
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.rememberActivityRouteLoad
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberPublishChecks
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.visibility.mapIsPublic
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PrivacySettings
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.sites.SitePublisher
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.siteOutline
import io.github.solcott.activitytracker.location.toE7
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd

@CircuitInject(CreateSiteScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Loading the dive, its position and zones, then the form and publishing.
fun CreateSitePresenter(
    screen: CreateSiteScreen,
    navigator: Navigator,
    feed: FeedRepository,
    activities: ActivityRepository,
    privacy: PrivacyZones,
    sites: SiteRepository,
    publisher: SitePublisher,
): CreateSiteState {
    val uri = AtUri(screen.diveUri)
    // The zones are read fresh, since they decide whether a position that will be public may be.
    val load = rememberActivityRouteLoad(uri, feed, activities, privacy)
    val name = rememberTextFieldState()
    // The logbook's own site name, when it has one, starts the name.
    val seed = rememberFormSeed(load.content) { it.activity.effectiveRecord().dive?.site?.let(name::setTextAndPlaceCursorAtEnd) }
    var radius by rememberRetained { mutableIntStateOf(SiteKind.boundsOf(SiteKind.DIVE).default) }
    val checks = rememberPublishChecks<SiteView>()
    // Retained but not saved, as the dive site page's strips: Radius open at first.
    var openStrip by rememberRetained { mutableStateOf<CreateSiteStrip?>(CreateSiteStrip.Radius) }
    val flights = rememberSingleFlight()

    val activity = seed?.activity
    // The site's centre is the dive's entry: its track's first position.
    val entry = seed?.track?.firstOrNull()
    val unavailable = seed?.let { unavailableFor(it.activity, entry, it.zones) }
    val latE7 = entry?.latitude?.toE7()
    val lngE7 = entry?.longitude?.toE7()
    val outline =
        remember(unavailable, latE7, lngE7, radius) {
            if (unavailable == null && latE7 != null && lngE7 != null) siteOutline(latE7, lngE7, radius) else null
        }
    val namesDive = remember(activity) { activity?.let(::mapIsPublic) == true }
    // Read here so typing a name gives a new state.
    val title = name.text.toString().trim()

    return CreateSiteState(
        content = load.content.formContent(seeded = seed != null),
        loadErrorKind = load.loadErrorKind(UiError.Kind.LoadDivePosition),
        unavailable = unavailable,
        outline = outline,
        name = name,
        named = title.isNotEmpty() && title.length <= SiteRecord.MAX_NAME_GRAPHEMES,
        radius = radius,
        namesDive = namesDive,
        duplicates = checks.duplicates,
        limitReached = checks.limitReached,
        publishing = flights.isRunning(CreateSiteEvent.Publish),
        actionError = checks.error,
        openStrip = openStrip,
    ) { event ->
        when (event) {
            CreateSiteEvent.Back -> navigator.pop()
            CreateSiteEvent.Retry -> load.retry()
            is CreateSiteEvent.RadiusChanged -> radius = SiteKind.boundsOf(SiteKind.DIVE).let { event.meters.coerceIn(it.min, it.max) }
            is CreateSiteEvent.OpenSite -> navigator.goTo(SiteScreen(event.uri.value))
            is CreateSiteEvent.ToggleStrip -> openStrip = event.strip.takeIf { it != openStrip }
            CreateSiteEvent.Publish -> {
                val dive = activity ?: return@CreateSiteState
                if (unavailable != null || latE7 == null || lngE7 == null) return@CreateSiteState
                if (title.isEmpty() || title.length > SiteRecord.MAX_NAME_GRAPHEMES) return@CreateSiteState
                val source = StrongRef(dive.uri, dive.cid).takeIf { namesDive }
                flights.checkThenPublish(
                    key = CreateSiteEvent.Publish,
                    checks = checks,
                    check = { sites.check(latE7, lngE7).let { PublishCheck(it.duplicates, it.remaining) } },
                    checkError = UiError.Kind.CheckDiveSite,
                    publish = { publisher.create(uri, title, latE7, lngE7, radius, source) },
                    publishError = UiError.Kind.PublishDiveSite,
                    onPublished = { navigator.pop() },
                )
            }
        }
    }
}

/**
 * Why [dive] can't give a site, if it can't: it already visits a live one, it has no [entry], or the entry is one the athlete's privacy
 * settings hide (inside a zone, or at the start of the track, which their hidden start distance always covers).
 */
private fun unavailableFor(dive: ActivityView, entry: LocationSample?, zones: PrivacySettings): CreateSiteUnavailable? =
    when {
        dive.site?.let { SegmentStatus.of(it.status) in LIVE } == true -> CreateSiteUnavailable.AtSite
        entry == null -> CreateSiteUnavailable.NoPosition
        zones.hides(entry.latitude, entry.longitude) -> CreateSiteUnavailable.InsideZone
        zones.hideEndsMeters > 0 -> CreateSiteUnavailable.HiddenStart
        else -> null
    }

private val LIVE = setOf(SegmentStatus.PROPOSED, SegmentStatus.ACTIVE)
