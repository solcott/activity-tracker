package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Adding a missing route at the crag [crag] (climbing/route-records), from the tick editor's route search: its name (starting at [name],
 * what the athlete searched for), style, grade, length and pitches, checked for duplicates before it's published. It hands the route back
 * through [RoutePicks] and pops; [cragName] titles the form until the crag loads.
 */
@CircuitSerializable(SessionScope::class)
data class CreateRouteScreen(val crag: String, val cragName: String = "", val name: String = "") : Screen

@Immutable
data class CreateRouteState(
    /** The crag (ui/content-loading), whose styles and grade system the form starts from; null until it first loads. */
    val content: ContentState<SiteView?> = ContentState(null),
    /** The crag's name: the loaded crag's, or the one the screen was opened with. */
    val cragName: String = "",
    val name: TextFieldState = textFieldStateOf(),
    /** [name] has more than spaces and isn't too long. */
    val named: Boolean = false,
    /** The route's style: the crag's first style at first. */
    val style: String = ClimbingStyle.SPORT,
    /** The styles offered: the crag's first, then the rest. */
    val styles: ImmutableList<String> = persistentListOf(),
    /** The grade system: the crag's at first. */
    val gradeSystem: String = GradeSystem.YDS,
    /** The route's grade in [gradeSystem], or null for none. */
    val grade: String? = null,
    /** The grades [gradeSystem]'s scale offers, easiest first. */
    val grades: ImmutableList<String> = persistentListOf(),
    /** Its length in the athlete's [units] (metres, or feet), digits only; blank for none. Saved in whole metres ([lengthMeters]). */
    val length: TextFieldState = textFieldStateOf(),
    /** The athlete's units, which [length] is typed in. */
    val units: UnitSystem = UnitSystem.Metric,
    /** Its pitch count, digits only; blank for none. */
    val pitches: TextFieldState = textFieldStateOf(),
    /** Routes at the crag the name duplicates, found by the last check while the name still matches it; Publish waits for another name. */
    val duplicates: ImmutableList<RouteView> = persistentListOf(),
    /** The athlete has added as many routes as they may today. */
    val limitReached: Boolean = false,
    override val publishing: Boolean = false,
    /** Why the last check or publish failed; never a loading failure, which is [content]'s. */
    val actionError: UiError? = null,
    /** The one strip open (Name at first); null with all closed. */
    val openStrip: CreateRouteStrip? = CreateRouteStrip.Name,
    val eventSink: (CreateRouteEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    override val publishTitle: AppText
        get() = AppText.named("route_create_publishes")

    /** The parts it publishes: "Crack Attack · Trad · 5.9 · 30 m"; the crag's public note while unnamed. */
    override val publishLine: AppText
        get() =
            AppText.dotted(
                listOfNotNull(
                    name.text.toString().trim().takeIf { it.isNotEmpty() }?.let(AppText::written),
                    RouteTexts.style(style),
                    grade?.let(AppText::written),
                    lengthText,
                ),
            ) ?: AppText.named("route_create_public")

    override val publishLabel: AppText
        get() = CreatePlaceTexts.publish(publishing)

    /** A loaded crag, a name no duplicate holds, today's allowance left, and nothing pending. */
    override val canPublish: Boolean
        get() = content.data != null && named && duplicates.isEmpty() && !limitReached && !publishing

    /** Whether [strip] is the one open. */
    fun isOpen(strip: CreateRouteStrip): Boolean = openStrip == strip

    /** The Name strip's summary: the name, or Unnamed. */
    val nameSummary: AppText
        get() = CreatePlaceTexts.nameSummary(name.text.toString())

    /** The Style strip's summary ("Sport"); a style this app doesn't know as written. */
    val styleSummary: AppText
        get() = styleLabel(style)

    /** The Grade strip's summary: "5.10a · YDS", or "No grade given · YDS". */
    val gradeSummary: AppText
        get() = AppText.dotted(grade?.let(AppText::written) ?: AppText.named("route_grade_not_given"), RouteTexts.system(gradeSystem))

    /** The Length strip's summary: "30 m · 2 pitches", or none. */
    val lengthSummary: AppText?
        get() = AppText.dotted(listOfNotNull(lengthText, RouteTexts.pitches(pitches.text.toString().toIntOrNull())))

    /** A style's label in the Style strip's choices. */
    fun styleLabel(style: String): AppText = RouteTexts.style(style) ?: AppText.written(style)

    /** The Style strip's choices, as a list of described choices draws them: each style's label, with no line. */
    val styleOptions: List<ChoiceOption>
        get() = styles.map { ChoiceOption(it, styleLabel(it)) }

    /** The grade systems offered: the chosen one first, then the rest. */
    val systems: ImmutableList<String>
        get() = (listOf(gradeSystem) + GradeSystem.all).distinct().toImmutableList()

    /** The crag's URI, for a duplicate's or the crag's link. */
    val cragUri: AtUri?
        get() = content.data?.uri

    /** The length field's label, naming its unit: "Length (m)", "Length (ft)". */
    val lengthLabel: AppText
        get() =
            AppText.named("route_create_length_in", AppText.named(if (units == UnitSystem.Imperial) "unit_symbol_ft" else "unit_symbol_m"))

    /** [length] as the whole metres it is saved in; null when blank or out of range. */
    val lengthMeters: Int?
        get() = RouteTexts.metersOf(length.text.toString(), units)

    private val lengthText: AppText?
        get() = RouteTexts.length(lengthMeters, units)

    companion object {
        /** The styles a crag's routes may have, its own first. */
        fun stylesOf(crag: SiteView?): List<String> = (crag?.record?.climbing?.styles.orEmpty() + ClimbingStyle.all).distinct()

        /** The crag's grade system, or YDS (or the V-scale at a boulder field) when it names none. */
        fun systemOf(crag: SiteView?): String =
            crag?.record?.climbing?.gradeSystem?.takeIf { GradeScale.isKnown(it) }
                ?: if (stylesOf(crag).first() == ClimbingStyle.BOULDER) GradeSystem.V_SCALE else GradeSystem.YDS

        /** The crag's name for the form's title. */
        fun nameOf(crag: SiteView?, fallback: String): String = crag?.currentName ?: fallback
    }
}

/** The Add route form's strips, which open one at a time. */
enum class CreateRouteStrip {
    Name,
    Style,
    Grade,
    Length,
}

sealed interface CreateRouteEvent {
    data object Back : CreateRouteEvent

    /** Loads the crag again after it failed to load. */
    data object Retry : CreateRouteEvent

    /** Opens [strip], closing the one open, or closes it when it's the one open. */
    data class ToggleStrip(val strip: CreateRouteStrip) : CreateRouteEvent

    data class StyleChosen(val style: String) : CreateRouteEvent

    /** A grade system was chosen; a grade its scale doesn't hold is cleared. */
    data class SystemChosen(val system: String) : CreateRouteEvent

    /** A grade of [CreateRouteState.grades] was chosen, or null for none. */
    data class GradeChosen(val grade: String?) : CreateRouteEvent

    /** Checks the name for duplicates and today's allowance, then publishes the route and hands it back. */
    data object Publish : CreateRouteEvent

    /** Hands back [route], an existing route the name duplicates, in place of a new one ("Tick this instead"). */
    data class TickInstead(val route: RouteView) : CreateRouteEvent

    /** Opens [route]'s page. */
    data class OpenRoute(val route: RouteView) : CreateRouteEvent
}
