package io.github.solcott.activitytracker.app.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.bringToTop
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The section bar ([SectionBar]), shown under the top bar once the logbook panel has scrolled out of view ([shown]). Choosing a section
 * scrolls to its item, opening the strip it names; the bar names the section at the top.
 */
@Composable
internal fun StickyJumps(
    state: ActivityDetailPage,
    listState: LazyListState,
    shown: Boolean,
    positionOf: (PageJump) -> JumpPosition?,
    modifier: Modifier = Modifier,
) {
    val jumps = ActivityPageTexts.jumps(state).mapNotNull { jump -> positionOf(jump)?.let { jump to it } }
    if (!shown || jumps.size < 2) return
    val scope = rememberCoroutineScope()
    val jumper = rememberSectionJump(state, listState, cardsItem = -1, positionOf)
    val chosen = rememberChosenSection(listState)
    val top = JumpPosition(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset + 1)
    val selected = chosen.index?.takeIf { it in jumps.indices } ?: jumps.indexOfLast { (_, at) -> at <= top }
    ReadableList(rememberLazyListState(), modifier.fillMaxWidth()) { padding ->
        SectionBar(
            jumps.map { it.first.label }.toImmutableList(),
            current = selected.coerceAtLeast(0),
            onChoose = { i ->
                scope.launch { chosen.jump(i) { jumper.open(jumps[i].first) } }
            },
            modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(padding),
        )
    }
}

/** Scrolls a page's list to a section, opening the strip it names: what the section bar and a tap on the effort picture do. */
@Stable
internal class SectionJump(
    private val listState: LazyListState,
    private val state: () -> ActivityDetailPage,
    private val positionOf: () -> (PageJump) -> JumpPosition?,
    private val cardsItem: () -> Int,
    private val reduced: () -> Boolean,
) {
    suspend fun open(jump: PageJump) {
        val card = jump.card?.let { section -> state().page.cards.firstOrNull { it.section == section } }
        val opening = card?.takeUnless { state().isOpen(it) }
        if (opening != null) {
            state().eventSink(ActivityDetailEvent.ToggleCard(opening.section))
            // Opening a strip moves it to a row of its own and the cards after it down, so its place is read once the open card has been
            // laid out.
            withTimeoutOrNull(OPEN_WAIT_MS) {
                snapshotFlow { state().isOpen(opening) }.first { it }
                withFrameNanos {}
            }
        }
        val at = positionOf()(jump) ?: measured(jump) ?: return
        listState.bringToTop(at.index, at.offset, reduced = reduced())
    }

    /** Where [jump] is once the cards' item, still below the screen and so not laid out, has been scrolled to. */
    private suspend fun measured(jump: PageJump): JumpPosition? {
        val item = cardsItem().takeIf { it >= 0 && jump.card != null } ?: return null
        listState.bringToTop(item, reduced = reduced())
        withFrameNanos {}
        return positionOf()(jump)
    }
}

/** A [SectionJump] over [listState] that always reads the page's latest [state] and places; [cardsItem] is the cards' item in the list. */
@Composable
internal fun rememberSectionJump(
    state: ActivityDetailPage,
    listState: LazyListState,
    cardsItem: Int,
    positionOf: (PageJump) -> JumpPosition?,
): SectionJump {
    val latest = rememberUpdatedState(state)
    val latestPositionOf = rememberUpdatedState(positionOf)
    val latestCardsItem = rememberUpdatedState(cardsItem)
    val reduced = rememberUpdatedState(reducesMotion())
    return remember(listState) {
        SectionJump(listState, { latest.value }, { latestPositionOf.value }, { latestCardsItem.value }, { reduced.value })
    }
}

/** Where a section scrolls to: its item, and how far into the item (a card's place in the card grid). */
internal data class JumpPosition(val index: Int, val offset: Int = 0) : Comparable<JumpPosition> {
    override fun compareTo(other: JumpPosition): Int = compareValuesBy(this, other, { it.index }, { it.offset })
}

/** All data's title in the side pane, with the close button that brings the page's summary back. */
@Composable
internal fun PaneDataHeader(state: ActivityDetailPage) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(AppIcon.Close, ActivityDataTexts.close.string(), onClick = { state.eventSink(ActivityDetailEvent.CloseAllData) })
        Text(ActivityDataTexts.title.string(), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    }
}

/** The page's last row, opening All data: in the side pane on a wide window ([inPane]), else as its own page. */
@Composable
internal fun AllDataRow(state: ActivityDetailPage, inPane: Boolean) {
    AppCard {
        AppListRow(
            ActivityDataTexts.rowTitle.string(),
            Modifier.padding(horizontal = CARD_PADDING),
            summary = ActivityDataTexts.rowSummary(state.data).string(),
            onClick = { state.eventSink(ActivityDetailEvent.OpenAllData(null, inPane)) },
            placement = HighlightPlacement.Fill,
            trailing = { PlatformIcon(AppIcon.Chevron, null) },
        )
    }
}

/** The page's cards as [ActivityPageCards.rows], [columns] strips to a row; none until the charts load. */
internal fun cardRows(state: ActivityDetailPage, columns: Int): ImmutableList<CardRow> =
    if (state.page.charts == null) persistentListOf() else ActivityPageCards.rows(state.page, columns, state::isOpen)

/** Where each card's row starts in a [CardGrid], by its jump key ([PageJump.card]), in pixels from the grid's top, for the section bar. */
@Stable
internal class CardTops {
    /** Snapshot state, so the chips follow a card that moves without the list scrolling. */
    private val tops = mutableStateMapOf<String, Int>()

    fun of(key: String): Int? = tops[key]

    internal fun set(key: String, top: Int) {
        tops[key] = top
    }
}

/**
 * The page's cards as [rows] in one layout, each card keyed by its section so it keeps its state when it changes rows
 * (feed/activity-page-layout): opening or closing one grows or folds its body under its first row, which stays put, and the cards after it
 * follow its height. A card whose place or width changes (a strip opening to a row of its own, its neighbours widening to fill theirs)
 * moves and resizes there rather than jumping. "More charts" fades in over the first strips after an open card.
 */
@Composable
internal fun CardGrid(
    state: ActivityDetailPage,
    rows: ImmutableList<CardRow>,
    inPane: Boolean,
    tops: CardTops,
    modifier: Modifier = Modifier,
) {
    val charts = state.page.charts ?: return
    val scope = rememberCoroutineScope()
    val motions = remember { mutableMapOf<DetailSection, CellMotion>() }
    Layout(
        content = {
            rows.forEach { row ->
                if (row.heading) {
                    key(MORE_CHARTS) {
                        AnimatedVisibility(visibleState = remember { MutableTransitionState(false) }.apply { targetState = true }) {
                            AppSectionHeader(ActivityPageTexts.moreCharts.string(), Modifier.padding(top = 4.dp))
                        }
                    }
                }
                row.cards.forEach { card -> key(card.section) { GridCard(state, card, charts, open = row.open, inPane) } }
            }
        },
        modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = ITEM_GAP.roundToPx()
        val placed = mutableListOf<Placed>()
        var next = 0
        var y = 0
        motions.keys.retainAll(rows.flatMap { row -> row.cards.map { it.section } }.toSet())
        rows.forEach { row ->
            if (row.heading) {
                val heading = measurables[next++].measure(Constraints.fixedWidth(width))
                placed += Placed(heading, 0, y)
                if (heading.height > 0) y += heading.height + gap
            }
            val count = row.cards.size
            val cell = (width - gap * (count - 1)) / count
            var x = 0
            var height = 0
            row.cards.forEachIndexed { i, card ->
                // The last cell takes what rounding left, so a row is exactly as wide as the grid.
                val w = if (i == count - 1) width - x else cell
                val motion = motions.getOrPut(card.section) { CellMotion() }
                motion.follow(row.key, x, y, w, scope)
                val placeable = measurables[next++].measure(Constraints.fixedWidth(motion.width()))
                placed += Placed(placeable, x + motion.dx(), y + motion.dy())
                tops.set(PageJump.card(card.section), y)
                height = maxOf(height, placeable.height)
                x += w + gap
            }
            y += height + gap
        }
        layout(width, (y - gap).coerceAtLeast(0)) { placed.forEach { it.placeable.place(it.x, it.y) } }
    }
}

private class Placed(val placeable: Placeable, val x: Int, val y: Int)

/**
 * How one card of a [CardGrid] moves to a new place: its width eases to its cell's, and it slides from where it was shown as offsets from
 * its new place, which ease to none. It follows its row's top while it stays in the row, since that moves as cards above it grow.
 */
private class CellMotion {
    private val width = Animatable(0f)
    private val dx = Animatable(0f)
    private val dy = Animatable(0f)
    private var row: String? = null
    private var x = 0
    private var y = 0
    private var w = 0

    fun follow(row: String, x: Int, y: Int, w: Int, scope: CoroutineScope) {
        val first = this.row == null
        val moved = !first && (row != this.row || x != this.x)
        val resized = !first && w != this.w
        if (moved) {
            val fromX = this.x + dx.value
            val fromY = this.y + dy.value
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                dx.snapTo(fromX - x)
                dx.animateTo(0f, CELL_MOTION)
            }
            if (row != this.row) {
                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    dy.snapTo(fromY - y)
                    dy.animateTo(0f, CELL_MOTION)
                }
            }
        }
        when {
            first -> scope.launch(start = CoroutineStart.UNDISPATCHED) { width.snapTo(w.toFloat()) }
            resized -> scope.launch(start = CoroutineStart.UNDISPATCHED) { width.animateTo(w.toFloat(), CELL_MOTION) }
        }
        this.row = row
        this.x = x
        this.y = y
        this.w = w
    }

    fun width(): Int = width.value.roundToInt().coerceAtLeast(0)

    fun dx(): Int = dx.value.roundToInt()

    fun dy(): Int = dy.value.roundToInt()
}

/** How fast a card moves and resizes in the grid: as its body grows and folds, quickly to start and settling without overshoot. */
private val CELL_MOTION = spring<Float>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

/** One card of the grid, open or closed to its strip. */
@Composable
private fun GridCard(state: ActivityDetailPage, card: MetricCard, charts: ActivityCharts, open: Boolean, inPane: Boolean) {
    val table = card.section.isTable
    PageCardUi(
        card,
        charts,
        open = open,
        onToggle = if (table) null else ({ state.eventSink(ActivityDetailEvent.ToggleCard(card.section)) }),
        missingZones = state.chartsMissingZones,
        onSetThresholds = { state.eventSink(ActivityDetailEvent.OpenTrainingZones) },
        sources = state.chartSources.firstOrNull { it.section == card.section }?.members,
        maxRows = if (table) TABLE_PREVIEW_ROWS else Int.MAX_VALUE,
        showAll = if (table) ActivityDataTexts.showAll(card.section, charts) else null,
        onShowAll = { state.eventSink(ActivityDetailEvent.OpenAllData(DataSection.of(card.section), inPane)) },
    )
}

private const val MORE_CHARTS = "moreCharts"

/** The cards' item in a page's list. */
internal const val CARDS_KEY = "cards"

/** The keys of a one-column page's items, in order, as its list lays them out. */
internal fun pageKeys(state: ActivityDetailPage, rows: List<CardRow>, medium: Boolean, offersData: Boolean): List<String> = buildList {
    add(PageJump.OVERVIEW)
    if (!medium) add(PANEL_KEY)
    addAll(afterPanelKeys(state))
    if (rows.isNotEmpty()) add(CARDS_KEY)
    if (state.segments.isNotEmpty()) add(PageJump.SEGMENTS)
    addAll(sitesReachedKeys(state))
    if (state.lifts.isNotEmpty()) add(LIFTS_KEY)
    if (state.tracks.isNotEmpty()) add(TRACKS_KEY)
    if (offersData) add(PageJump.ALL_DATA)
}

/** How long a chip waits for the strip it opened to be laid out open before it scrolls to where the strip was. */
private const val OPEN_WAIT_MS = 500L
