package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.PublishCheck
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.checkThenPublish
import io.github.solcott.activitytracker.app.rememberPublishChecks
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(CreateRouteScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // Loading the crag, the form's choices, the check and publishing.
fun CreateRoutePresenter(
    screen: CreateRouteScreen,
    navigator: Navigator,
    routes: RouteRepository,
    sites: SiteRepository,
    picks: RoutePicks,
    unitsRepository: UnitsRepository,
): CreateRouteState {
    val cragUri = AtUri(screen.crag)
    val reload = rememberReload()
    val content = produceRetainedContentState<SiteView?>(null, reload.key) { sites.siteOutcome(cragUri) }
    val crag = content.data

    // What the athlete searched for starts the name.
    val name = rememberTextFieldState(screen.name.trim())
    val length = rememberTextFieldState()
    val pitches = rememberTextFieldState()
    var chosenStyle by rememberRetained { mutableStateOf<String?>(null) }
    var chosenSystem by rememberRetained { mutableStateOf<String?>(null) }
    var grade by rememberRetained { mutableStateOf<String?>(null) }
    var openStrip by rememberRetained { mutableStateOf<CreateRouteStrip?>(CreateRouteStrip.Name) }
    // The normalized name the last check found duplicates for: they show, and Publish waits, until the name differs.
    var checkedName by rememberRetained { mutableStateOf<String?>(null) }
    val checks = rememberPublishChecks<RouteView>()
    val flights = rememberSingleFlight()

    val styles = CreateRouteState.stylesOf(crag)
    val style = chosenStyle ?: styles.first()
    val system = chosenSystem ?: CreateRouteState.systemOf(crag)
    // Read here so typing gives a new state.
    val title = name.text.toString().trim()
    val normalized = RouteRecord.normalizedName(title)
    val duplicates = if (normalized == checkedName) checks.duplicates else persistentListOf()
    // Typed in the athlete's units, saved in whole metres.
    val units by unitsRepository.units.collectAsState()
    val lengthValue = RouteTexts.metersOf(length.text.toString(), units)
    val pitchValue = pitches.text.toString().toIntOrNull()?.takeIf { it in 1..RouteViewBasic.MAX_PITCHES }
    val named = normalized.isNotEmpty() && title.length <= RouteViewBasic.MAX_NAME_GRAPHEMES

    return CreateRouteState(
        content = content,
        cragName = CreateRouteState.nameOf(crag, screen.cragName),
        name = name,
        named = named,
        style = style,
        styles = styles.toImmutableList(),
        gradeSystem = system,
        grade = grade,
        grades = GradeScale.grades(system).toImmutableList(),
        length = length,
        units = units,
        pitches = pitches,
        duplicates = duplicates,
        limitReached = checks.limitReached,
        publishing = flights.isRunning(CreateRouteEvent.Publish),
        actionError = checks.error,
        openStrip = openStrip,
    ) { event ->
        when (event) {
            CreateRouteEvent.Back -> navigator.pop()
            CreateRouteEvent.Retry -> reload.retry()
            is CreateRouteEvent.ToggleStrip -> openStrip = event.strip.takeIf { it != openStrip }
            is CreateRouteEvent.StyleChosen -> chosenStyle = event.style
            is CreateRouteEvent.SystemChosen -> {
                chosenSystem = event.system
                grade = grade?.takeIf { GradeScale.index(event.system, it) != null }?.let { GradeScale.canonical(event.system, it) }
            }
            is CreateRouteEvent.GradeChosen -> grade = event.grade
            is CreateRouteEvent.OpenRoute -> navigator.goTo(RouteScreen(event.route.uri.value, event.route.crag.name))
            is CreateRouteEvent.TickInstead -> {
                picks.pick(
                    PickedRoute(screen.crag, StrongRef(event.route.uri, event.route.cid), RouteTexts.basic(event.route), added = false),
                )
                navigator.pop()
            }
            CreateRouteEvent.Publish -> {
                val site = crag ?: return@CreateRouteState
                if (!named) return@CreateRouteState
                checkedName = normalized
                flights.checkThenPublish(
                    key = CreateRouteEvent.Publish,
                    checks = checks,
                    check = { routes.check(site.uri, title).let { PublishCheck(it.duplicates, it.remaining) } },
                    checkError = UiError.Kind.CheckRoute,
                    publish = {
                        val added =
                            routes.publish(
                                crag =
                                    SiteViewBasic(
                                        site.uri,
                                        kind = site.kind,
                                        name = site.currentName,
                                        status = site.status,
                                        climbing = site.record.climbing,
                                    ),
                                cragCid = site.cid,
                                name = title,
                                style = style,
                                grade = grade,
                                gradeSystem = system,
                                length = lengthValue,
                                pitches = pitchValue,
                            )
                        picks.pick(PickedRoute(screen.crag, added.ref, added.view, added = true))
                    },
                    publishError = UiError.Kind.PublishRoute,
                    onPublished = { navigator.pop() },
                )
            }
        }
    }
}
