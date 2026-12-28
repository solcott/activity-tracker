package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.ResultChoice
import io.github.solcott.activitytracker.app.segment.RouteBand
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.RouteTick
import io.github.solcott.activitytracker.app.segment.TrailReportTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.textFits
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The activity form's Routes strip (climbing/route-ticks), offered for an outdoor climb: the activity's [ticks] in the order climbed (shown
 * hardest first, [shown]), the Add route list while the athlete is adding one ([add]), and the tick sheet while one is open ([sheet]).
 * Everything goes to [eventSink], which the strip's holder fills.
 */
@Immutable
data class TicksField(
    val ticks: ImmutableList<TickRow> = persistentListOf(),
    /** The Add route list, while it's open; null otherwise. */
    val add: AddRouteList? = null,
    /** The tick sheet, while it's open; null otherwise. */
    val sheet: TickSheet? = null,
    val eventSink: (TicksEvent) -> Unit = {},
) {
    /** Whether another tick may be added: an activity holds at most [MAX_TICKS]. */
    val canAdd: Boolean
        get() = ticks.size < MAX_TICKS

    fun tickAt(index: Int): TickRow = ticks[index]

    /** The strip's rows hardest first, as the activity's Routes card lists them, each with its [ShownTick.index] in [ticks]. */
    val shown: List<ShownTick>
        get() = RouteTexts.hardestFirst(ticks.map { RouteTick(it.route, it.tick.result) }).map { ShownTick(it, ticks[it]) }

    val tickCount: Int
        get() = ticks.size

    companion object {
        /** The most ticks an activity holds. */
        const val MAX_TICKS: Int = 100
    }
}

/** A [row] of the open strip as it's shown, with its [index] in [TicksField.ticks], which [TicksEvent.OpenTick] opens. */
@Immutable data class ShownTick(val index: Int, val row: TickRow)

/**
 * One tick in the open strip: the [tick] as it will be saved and its [route] as the AppView (or the route just added) names it. A tick
 * whose route isn't indexed yet isn't [listed]: it's kept, and its [route] holds only its URI.
 */
@Immutable
data class TickRow(val tick: Tick, val route: RouteViewBasic, val listed: Boolean = true) {
    /** The row's name: the route's, or "Route not listed yet". */
    val name: AppText
        get() = if (listed) AppText.written(route.name) else TicksTexts.unlisted

    /** The row's line: its result and felt grade ("Redpoint · felt 5.11b"). */
    val line: AppText
        get() = RouteTexts.tickLine(route, tick)

    val boulder: Boolean
        get() = RouteTexts.isBoulder(route)
}

/**
 * The Add route list: the routes at the activity's crag ([cragName], [cragRoutes] easiest first, graded in [cragSystem] mostly; empty with
 * no crag or while [loading]), a search over every crag's routes ([query], answered in [results]), and Add a missing route at its foot
 * ([offersMissing]: with a crag to add it at, or a search typed).
 */
@Immutable
data class AddRouteList(
    val cragName: String? = null,
    val cragRoutes: ImmutableList<RouteViewBasic> = persistentListOf(),
    val cragSystem: String? = null,
    val loading: Boolean = false,
    val query: TextFieldState = textFieldStateOf(""),
    val results: ImmutableList<RouteViewBasic> = persistentListOf(),
    /** The search has a query and found nothing. */
    val noResults: Boolean = false,
    val offersMissing: Boolean = false,
    /** The routes this activity already ticks, with their results: one tick per route, so picking one opens its tick. */
    val ticked: ImmutableList<RouteTick> = persistentListOf(),
) {
    /** The result of this activity's tick of the route at [uri], which its row shows; null when it isn't ticked yet. */
    fun tickedResult(uri: String): String? = ticked.firstOrNull { it.route.uri.value == uri }?.result

    /** The crag's routes under a heading per grade band, easiest first. */
    val bands: List<RouteBand>
        get() = RouteTexts.bands(cragRoutes, cragSystem)

    /** Whether the list shows the search's answers rather than the crag's routes: [typed], the field's text, isn't blank. */
    fun searching(typed: String): Boolean = typed.isNotBlank()

    /** "Routes at Left Flank"; null with no crag. */
    val cragTitle: AppText?
        get() = cragName?.let { AppText.named("ticks_add_crag_routes", AppText.written(it)) }
}

/**
 * The tick sheet over one route ([route], not [listed] when the AppView hasn't indexed it): a new tick ([existing] false) or one already in
 * the strip. [result] is the result chosen (null until one is), with More… opened ([moreOpen]) to the rarer route results; [felt] the grade
 * Felt like shows (null for a route without a known grade); and the optional [note].
 */
@Immutable
data class TickSheet(
    val route: RouteViewBasic,
    val existing: Boolean,
    val result: String? = null,
    val moreOpen: Boolean = false,
    val felt: String? = null,
    val note: TextFieldState = textFieldStateOf(""),
    val listed: Boolean = true,
) {
    /** The header's title: the route's name. */
    val title: AppText
        get() = if (listed) AppText.written(route.name) else TicksTexts.unlisted

    /** Under the title: "5.11c · Sport · 25 m · Left Flank", the length in [units]; null for a route that isn't listed. */
    fun line(units: UnitSystem): AppText? = if (listed) RouteTexts.sheetLine(route, units) else null

    val boulder: Boolean
        get() = RouteTexts.isBoulder(route)

    /** The header's confirming action: Add for a new tick, Done for one being changed. */
    val confirmLabel: AppText
        get() = AppText.named(if (existing) "action_done" else "ticks_sheet_add")

    /**
     * Result's choices: Onsight, Flash and Redpoint then More…, or with More… opened every route result; a boulder problem's four. A result
     * this app doesn't know, already on the tick, is listed as written.
     */
    val choices: List<ResultChoice>
        get() {
            val first = RouteTexts.firstChoices(boulder)
            val more = RouteTexts.moreChoices(boulder)
            val listed = if (more.isEmpty()) first else if (moreOpen) first + more else first + RouteTexts.more
            val unknown =
                result
                    ?.takeIf { r -> (first + more).none { it.result == r } }
                    ?.let { ResultChoice(it, RouteTexts.result(it), AppText.written("")) }
            return listed + listOfNotNull(unknown)
        }

    /** Result's [choices] as described choices: each result's label, with its meaning under it when it has one. */
    val options: List<ChoiceOption>
        get() = choices.map { ChoiceOption(it.result, it.label, it.meaning.takeUnless { m -> m == NO_MEANING }) }

    /** Whether Felt like shows: only for a route graded in a known system. */
    val offersFelt: Boolean
        get() = felt != null && RouteTexts.offersFelt(route)

    /** Felt like's caption: "Given 5.11c". */
    val feltGiven: AppText?
        get() = RouteTexts.feltGiven(route)

    /** Whether Felt like can step down or up: not past the scale's ends. */
    val canFeltEasier: Boolean
        get() = (GradeScale.index(route.gradeSystem, felt) ?: 0) > 0

    val canFeltHarder: Boolean
        get() = (GradeScale.index(route.gradeSystem, felt) ?: Int.MAX_VALUE) < GradeScale.grades(route.gradeSystem).lastIndex

    /** Whether the note fits [Tick.MAX_NOTE_GRAPHEMES]. */
    val noteFits: Boolean
        get() = TicksTexts.noteFits(note.text.toString())

    /** Add or Done may be pressed: a result is chosen and the note fits. */
    val canConfirm: Boolean
        get() = result != null && noteFits

    private companion object {
        /** The meaning of a result this app doesn't know ([RouteTexts]' unknown result), which says nothing. */
        val NO_MEANING: AppText = AppText.written("")
    }
}

sealed interface TicksEvent {
    /** Opens the Add route list. */
    data object OpenAdd : TicksEvent

    /** Closes the Add route list. */
    data object CloseAdd : TicksEvent

    /** Opens the tick sheet on the route at [uri], from the crag's routes or the search: its tick when it has one, else a new tick. */
    data class PickRoute(val uri: String) : TicksEvent

    /** Opens the tick sheet for the tick at [index]. */
    data class OpenTick(val index: Int) : TicksEvent

    /** Opens Add a missing route at the activity's crag, named as typed in the search. */
    data object AddMissing : TicksEvent

    /** Chooses a [result] on the sheet, or opens More… for the empty result ([RouteTexts.more]). */
    data class ChooseResult(val result: String) : TicksEvent

    /** Steps Felt like [delta] grades (−1 easier, +1 harder). */
    data class StepFelt(val delta: Int) : TicksEvent

    /** Adds the sheet's tick, or keeps the changes to an existing one, and closes the sheet. */
    data object Confirm : TicksEvent

    /** Closes the sheet without changing anything. */
    data object Cancel : TicksEvent

    /** Removes the sheet's existing tick and closes the sheet. */
    data object Remove : TicksEvent
}

/** What the Routes strip and its sheet say (climbing/route-ticks), for the shared and the native strip. */
object TicksTexts {
    val title: AppText = AppText.named("ticks_strip_title")
    val add: AppText = AppText.named("ticks_strip_add")
    val addTitle: AppText = AppText.named("ticks_add_title")
    val search: AppText = AppText.named("ticks_add_search")
    val searchHint: AppText = AppText.named("route_crag_search_hint")
    val noResults: AppText = AppText.named("route_crag_no_results")
    val missing: AppText = AppText.named("route_create_missing")
    val result: AppText = AppText.named("ticks_sheet_result")
    val felt: AppText = AppText.named("ticks_sheet_felt")
    val feltEasier: AppText = AppText.named("ticks_sheet_felt_easier")
    val feltHarder: AppText = AppText.named("ticks_sheet_felt_harder")
    val note: AppText = AppText.named("ticks_sheet_note")
    val remove: AppText = AppText.named("ticks_sheet_remove")

    /** A tick whose route the AppView hasn't indexed yet. */
    val unlisted: AppText = AppText.named("ticks_route_unlisted")

    /** The closed strip's line: "3 routes · hardest 5.11c", "2 routes", or "None". */
    fun summary(field: TicksField): AppText = RouteTexts.stripSummary(field.ticks.map { RouteTick(it.route, it.tick.result) })

    /** "82 / 280" under the note, against a tick's limit, as a trail report's counter reads. */
    fun noteCount(note: String): AppText = TrailReportTexts.noteCount(TrailReportTexts.noteLength(note), Tick.MAX_NOTE_GRAPHEMES)

    /** Whether [note] fits a tick's limit. */
    fun noteFits(note: String): Boolean = ActivityRecord.textFits(note.trim(), Tick.MAX_NOTE_GRAPHEMES)
}
