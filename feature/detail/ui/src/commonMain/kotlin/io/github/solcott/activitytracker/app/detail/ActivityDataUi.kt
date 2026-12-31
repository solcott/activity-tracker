package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.bringToTop
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

/** An activity's All data page on a window without a side pane: every figure, the avg/max table, its full tables and its sources. */
@CircuitInject(ActivityDataScreen::class, SessionScope::class)
@Composable
fun ActivityDataUi(state: ActivityDataState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = ActivityDataTexts.title.string(),
                subtitle = state.content.data?.name?.string(),
                onBack = { state.eventSink(ActivityDataEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val retry = { state.eventSink(ActivityDataEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadActivity, retry, contentPadding = padding) { data ->
            data?.let {
                val listState = rememberLazyListState()
                ReadableList(listState, Modifier.fillMaxSize(), padding) { listPadding ->
                    ActivityDataList(
                        it,
                        listState,
                        listPadding,
                        onOpenGear = { uri -> state.eventSink(ActivityDataEvent.OpenGear(uri)) },
                        before = { RefreshStatus(state.content, UiError.Kind.LoadActivity, onRetry = retry) },
                    )
                }
            }
        }
    }
}

/**
 * All data as one list under its section bar, which stays above it from the top: the stats list, the avg/max table, each table in full and
 * the sources, opening at [ActivityData.start]. The All data page and a wide activity page's side pane both draw it.
 */
@Composable
internal fun ActivityDataList(
    data: ActivityData,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onOpenGear: (String) -> Unit,
    modifier: Modifier = Modifier,
    before: (@Composable () -> Unit)? = null,
) {
    val sections = data.sections
    val scope = rememberCoroutineScope()
    // A table's section only shows once the streams load, after the activity, so this waits for the start section to be there, then
    // scrolls to it once.
    var startedAt by rememberSaveable { mutableStateOf(false) }
    val jumpInset = jumpInset()
    val sectionOffset = { i: Int -> if (i == 0) 0 else jumpInset }
    val startIndex = sections.indexOfFirst { it.section == data.start }
    LaunchedEffect(startIndex) {
        if (startIndex >= 0 && !startedAt) {
            listState.scrollToItem(startIndex, sectionOffset(startIndex))
            startedAt = true
        }
    }
    val current by remember(sections, listState) { computedStateOf { sections.getOrNull(listState.firstVisibleItemIndex)?.section } }
    val top = contentPadding.calculateTopPadding()
    val sides =
        PaddingValues(
            start = contentPadding.calculateStartPadding(LayoutDirection.Ltr),
            end = contentPadding.calculateEndPadding(LayoutDirection.Ltr),
        )
    val chosen = rememberChosenSection(listState)
    val scrolled by
        remember(listState) { computedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0 } }
    val reduced = reducesMotion()
    // The bar stays above the list rather than in it, so it shows wherever it opened.
    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(top = top).padding(sides)) {
            before?.invoke()
            SectionBar(
                sections.map { it.label }.toImmutableList(),
                current = chosen.index ?: sections.indexOfFirst { it.section == current }.coerceAtLeast(0),
                onChoose = { i -> scope.launch { chosen.jump(i) { listState.bringToTop(i, sectionOffset(i), reduced = reduced) } } },
                scrolledUnder = scrolled,
            )
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            state = listState,
            contentPadding = sides + PaddingValues(top = 4.dp, bottom = contentPadding.calculateBottomPadding() + CARD_PADDING),
        ) {
            sections.forEachIndexed { i, option ->
                item(key = option.section.name) {
                    DataSectionUi(data, option.section, onOpenGear, top = if (i == 0) FIRST_SECTION_TOP else PageRhythm.SectionGap)
                }
            }
        }
    }
}

@Composable
private fun DataSectionUi(data: ActivityData, section: DataSection, onOpenGear: (String) -> Unit, top: Dp) {
    when (section) {
        DataSection.Stats -> StatsList(data.stats, onOpenGear = onOpenGear, top = top)
        DataSection.AvgMax -> AvgMaxTable(data.avgMax, top = top)
        DataSection.Laps,
        DataSection.Legs,
        DataSection.Lengths,
        DataSection.Sets -> {
            val charts = data.charts ?: return
            val table = DetailSection.entries.first { DataSection.of(it) == section }
            AppGroup(title = ActivityDataTexts.heading(section).string(), top = top, inset = 0.dp) { DetailTableUi(table, charts) }
        }
        DataSection.Sources ->
            AppRowGroup(data.sources, title = ActivityDataTexts.heading(section).string(), top = top, inset = 0.dp) { _, source ->
                LabelValueRow(
                    ActivityDataTexts.sourceLabel(source).string(),
                    ActivityDataTexts.sourceValue(source)?.string().orEmpty(),
                    Modifier.padding(vertical = AppHighlight.CompactVertical),
                )
            }
    }
}

/** Between the section bar and the first section's heading. */
private val FIRST_SECTION_TOP = 12.dp
