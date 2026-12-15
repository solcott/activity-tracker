package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.record.AddRouteList
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.TickRow
import io.github.solcott.activitytracker.app.record.TickSheet
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.TicksTexts
import io.github.solcott.activitytracker.app.rememberSearchResults
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.RouteTick
import io.github.solcott.activitytracker.app.site.RoutePicks
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.takesTicks
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlinx.collections.immutable.toImmutableList

/**
 * Edit activity's Routes strip (climbing/route-ticks): the field it shows, the ticks to save when the athlete changed them ([change]), and
 * whether the form lists any ([listsTicks]), which offers the Ticks category under Who sees it.
 */
internal class EditTicks(val field: TicksField?, val change: TicksChange?, val listsTicks: Boolean)

/** A route the athlete may tick: as rows show it, and the ref a tick names it by. */
internal class TickableRoute(val view: RouteViewBasic, val ref: StrongRef)

/**
 * The Routes strip's edits, kept while the screen is: the ticks as edited (null until the athlete changes them), whether Add route is open,
 * and the tick sheet's draft. The sheet's note is the presenter's, handed to each call that fills or reads it.
 */
@Stable
internal class TickEdits {
    var edited by mutableStateOf<List<TickRow>?>(null)
    var adding by mutableStateOf(false)
    var sheet by mutableStateOf<SheetDraft?>(null)

    /** Routes picked from the lists or added this session, by URI, so a pick keeps its ref once the lists move on. */
    val known = mutableStateMapOf<String, TickableRoute>()

    /** Ticks [route] as a new tick: opens the sheet on it, Felt like at the route's grade. */
    fun open(route: TickableRoute, note: TextFieldState) {
        note.clearText()
        sheet = SheetDraft(route.view, route.ref, listed = true, index = null, result = null, moreOpen = false, felt = given(route.view))
    }

    /** One tick per route: a route this activity already ticks opens that tick, any other a new one. */
    fun pick(uri: String, rows: List<TickRow>, note: TextFieldState) {
        val ticked = rows.indexOfFirst { it.listed && it.route.uri.value == uri }
        if (ticked >= 0) open(rows, ticked, note) else known[uri]?.let { open(it, note) }
    }

    /** Opens the sheet on [rows]' tick at [index], as it was saved. */
    fun open(rows: List<TickRow>, index: Int, note: TextFieldState) {
        val row = rows.getOrNull(index) ?: return
        note.setTextAndPlaceCursorAtEnd(row.tick.note.orEmpty())
        val more = RouteTexts.moreChoices(row.boulder).any { it.result == row.tick.result }
        sheet =
            SheetDraft(
                row.route,
                row.tick.route,
                listed = row.listed,
                index = index,
                result = row.tick.result,
                moreOpen = more,
                felt = row.tick.feltGrade?.let { GradeScale.canonical(row.route.gradeSystem, it) } ?: given(row.route),
            )
    }

    fun onSheetEvent(event: TicksEvent, rows: List<TickRow>, note: TextFieldState) {
        val draft = sheet ?: return
        when (event) {
            is TicksEvent.ChooseResult ->
                sheet = if (event.result.isEmpty()) draft.copy(moreOpen = true) else draft.copy(result = event.result)

            is TicksEvent.StepFelt ->
                sheet = draft.copy(felt = GradeScale.step(draft.route.gradeSystem, draft.felt, event.delta) ?: draft.felt)

            TicksEvent.Confirm -> confirm(draft, rows, note.text.toString().trim())

            TicksEvent.Cancel -> sheet = null

            TicksEvent.Remove -> {
                draft.index?.let { i -> edited = rows.filterIndexed { at, _ -> at != i } }
                sheet = null
            }

            else -> Unit
        }
    }

    private fun confirm(draft: SheetDraft, rows: List<TickRow>, written: String) {
        val result = draft.result ?: return
        if (!TicksTexts.noteFits(written)) return
        val feltIndex = GradeScale.index(draft.route.gradeSystem, draft.felt)
        val givenIndex = GradeScale.index(draft.route.gradeSystem, draft.route.grade)
        val tick =
            Tick(
                route = draft.ref,
                result = result,
                // A felt grade the same as the given one says nothing more: the route's grade counts for it.
                feltGrade = draft.felt.takeIf { feltIndex != null && feltIndex != givenIndex },
                note = written.ifEmpty { null },
            )
        val row = TickRow(tick, draft.route, draft.listed)
        // One tick per route: a new tick of a route already ticked (a duplicate handed back by Tick this instead) replaces that tick.
        val replaces = draft.index ?: rows.indexOfFirst { it.listed && it.route.uri == draft.route.uri }.takeIf { it >= 0 }
        edited = replaces?.let { i -> rows.mapIndexed { at, kept -> if (at == i) row else kept } } ?: (rows + row)
        sheet = null
        adding = false
    }

    private fun given(route: RouteViewBasic): String? =
        route.grade?.takeIf { RouteTexts.offersFelt(route) }?.let { GradeScale.canonical(route.gradeSystem, it) }
}

/**
 * The tick sheet as the athlete has it: on [route] (named by [ref]), a new tick or the one at [index], its result, More… and felt grade.
 */
internal data class SheetDraft(
    val route: RouteViewBasic,
    val ref: StrongRef,
    val listed: Boolean,
    val index: Int?,
    val result: String?,
    val moreOpen: Boolean,
    val felt: String?,
)

/**
 * The Routes strip of [shown], offered while the activity takes ticks ([type]: an outdoor climb): the activity's ticks as saved or as
 * edited, Add route over the routes at the crag the Crag strip shows ([crag]) and a search over every crag's routes, and the tick sheet.
 * [onAddMissing] opens Add a missing route with the crag and the typed name, which hands its route back through [picks].
 */
@Composable
internal fun rememberEditTicks(
    shown: ActivityView?,
    type: ActivityType,
    crag: CragField?,
    routes: RouteRepository,
    picks: RoutePicks,
    onAddMissing: (crag: String, cragName: String, name: String) -> Unit,
): EditTicks {
    val uri = shown?.uri
    val offered = shown != null && ActivityRecord.takesTicks(type.sport, type.subSport)
    val note = rememberTextFieldState()
    val edits = rememberRetained(uri) { TickEdits() }
    val query = rememberTextFieldState()
    val trimmed = query.text.trim().toString()
    val chosenCrag = crag?.chosen
    val cragUri = chosenCrag?.uri
    val adding = offered && edits.adding
    val cragRoutes = rememberCragRoutes(cragUri?.takeIf { adding }, routes)
    val results = rememberSearchResults(trimmed.takeIf { adding }.orEmpty(), cragUri) { routes.search(it, cragUri?.let(::AtUri)) }
    // Read in composition, so typing a note publishes a new state (Add follows its limit).
    note.text.toString()
    TakePickedRoute(picks, cragUri?.takeIf { offered }, edits, note)
    if (!offered || shown == null) return remember { EditTicks(null, null, listsTicks = false) }

    val seeded = seededRows(shown)
    val rows = edits.edited ?: seeded
    (cragRoutes.orEmpty() + results.orEmpty()).forEach { edits.known[it.uri.value] = it.tickable() }
    val change =
        edits.edited
            ?.takeIf { edited -> edited.map { it.tick } != seeded.map { row -> row.tick } }
            ?.let { edited -> TicksChange(edited.map { it.tick }, routes = edited.associate { it.route.uri.value to it.route }) }
    val field =
        TicksField(
            ticks = rows.toImmutableList(),
            add =
                if (adding) {
                    addRouteList(chosenCrag?.name, cragUri != null, cragRoutes, query, results, rows)
                } else {
                    null
                },
            sheet = edits.sheet?.let { it.sheet(note) },
        ) { event ->
            when (event) {
                TicksEvent.OpenAdd -> if (rows.size < TicksField.MAX_TICKS) edits.adding = true
                TicksEvent.CloseAdd -> {
                    edits.adding = false
                    query.clearText()
                }
                is TicksEvent.PickRoute -> edits.pick(event.uri, rows, note)
                is TicksEvent.OpenTick -> edits.open(rows, event.index, note)
                TicksEvent.AddMissing -> chosenCrag?.let { onAddMissing(it.uri, it.name, trimmed) }
                else -> edits.onSheetEvent(event, rows, note)
            }
        }
    return EditTicks(field, change, listsTicks = rows.isNotEmpty())
}

/**
 * [shown]'s ticks as saved, each with its route as `getActivity` serves it; a tick whose route isn't served (not indexed yet) is kept, not
 * listed.
 */
private fun seededRows(shown: ActivityView): List<TickRow> {
    val views = shown.ticks.orEmpty()
    return shown.effectiveRecord().ticks.orEmpty().map { tick ->
        val view = views.firstOrNull { it.tick == tick } ?: views.firstOrNull { it.tick.route.uri == tick.route.uri }
        if (view != null) TickRow(tick, view.route) else TickRow(tick, unlistedRoute(tick.route.uri), listed = false)
    }
}

/** A stand-in for a route the AppView hasn't indexed: only its URI is known. */
private fun unlistedRoute(uri: AtUri): RouteViewBasic =
    RouteViewBasic(uri = uri, crag = SiteViewBasic(uri = uri, kind = SiteKind.CRAG, name = ""), name = "", style = "")

/**
 * Opens the sheet on a route Add a missing route published (or offered instead) for [crag], a new tick, and takes it, once the composition
 * that read it applies; taking it clears [RoutePicks.pending], so it opens once.
 */
@Composable
private fun TakePickedRoute(picks: RoutePicks, crag: String?, edits: TickEdits, note: TextFieldState) {
    val picked = picks.pending?.takeIf { crag != null && it.crag == crag }
    SideEffect {
        val route = picked ?: return@SideEffect
        val tickable = TickableRoute(route.view, route.ref)
        edits.known[route.view.uri.value] = tickable
        edits.open(tickable, note)
        picks.taken(route)
    }
}

/** Add route's list: [crag]'s routes ([cragRoutes], null while they load) or the search's [results] for [query] (null until it answers). */
@Suppress("LongParameterList") // What the list shows, and the ticks it marks.
private fun addRouteList(
    crag: String?,
    hasCrag: Boolean,
    cragRoutes: List<RouteView>?,
    query: TextFieldState,
    results: List<RouteView>?,
    rows: List<TickRow>,
): AddRouteList {
    val listed = cragRoutes.orEmpty().map { RouteTexts.basic(it) }
    val typed = query.text.trim().isNotEmpty()
    return AddRouteList(
        cragName = crag?.takeIf { it.isNotBlank() },
        cragRoutes = listed.toImmutableList(),
        cragSystem = listed.groupingBy { it.gradeSystem }.eachCount().maxByOrNull { it.value }?.key,
        loading = hasCrag && cragRoutes == null,
        query = query,
        results = results.orEmpty().map { RouteTexts.basic(it) }.toImmutableList(),
        noResults = typed && results?.isEmpty() == true,
        offersMissing = hasCrag,
        ticked = rows.filter { it.listed }.map { RouteTick(it.route, it.tick.result) }.toImmutableList(),
    )
}

private fun RouteView.tickable(): TickableRoute = TickableRoute(RouteTexts.basic(this), StrongRef(uri, cid))

private fun SheetDraft.sheet(note: TextFieldState): TickSheet =
    TickSheet(route, existing = index != null, result = result, moreOpen = moreOpen, felt = felt, note = note, listed = listed)

/** [crag]'s routes easiest first; null while they load or with no crag, none after a failed read. */
@Composable
private fun rememberCragRoutes(crag: String?, routes: RouteRepository): List<RouteView>? {
    val listed by
        produceState<List<RouteView>?>(null, crag) {
            value = null
            if (crag == null) return@produceState
            value = runSuspendCatching { routes.cragRoutes(AtUri(crag)).routes }.getOrNull().orEmpty()
        }
    return listed
}
