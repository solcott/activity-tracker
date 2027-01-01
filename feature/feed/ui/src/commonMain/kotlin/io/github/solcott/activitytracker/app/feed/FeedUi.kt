package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterOuterEvent
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.QuoteSheetHost
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ReportDrawnWhen
import io.github.solcott.activitytracker.app.ui.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.SidePlacement
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemBand
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppPullToRefresh
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTile
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsTabSky
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.shellAddItems
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_body
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_title
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_body
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_not_now
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_title
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_turn_on
import io.github.solcott.activitytracker.composeApp.resources.settings_groups_anyone
import io.github.solcott.activitytracker.composeApp.resources.settings_groups_connected
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.isLoading
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

/**
 * The timeline. Phones pull to refresh and pointer platforms get a Refresh button. New activities come from the "+" menu, except that
 * Android records from a floating action button, its own idiom.
 */
@CircuitInject(FeedScreen::class, SessionScope::class)
@Composable
fun FeedUi(state: FeedState, modifier: Modifier = Modifier) {
    val platform = LocalUiPlatform.current
    // One scroll position per scope and filter, so a new one opens at its top rather than wherever the last list was.
    val listState = key(state.scope, state.filter) { rememberLazyListState() }
    val scrollBehavior = rememberAppTopBarScrollBehavior(tabSky = true)
    val showsRecord = state.canRecord && platform == UiPlatform.Android && LocalShellAdd.current == null
    // The window's width decides the apps' side pane before the scaffold lays out, so Record can stand over the list rather than the pane.
    BoxWithConstraints(modifier) {
        val appSide = LocalWebChrome.current == null && WindowWidth.of(maxWidth, maxHeight) == WindowWidth.Expanded
        AppScaffold(
            modifier = Modifier.fillMaxSize(),
            // Desktop's large title stands over the list's column, left of the side pane (its bar is only that title).
            topBar = {
                val besidePane = appSide && LocalDesktopChrome.current != null
                FeedTopBar(state, scrollBehavior, if (besidePane) Modifier.padding(end = SidePaneWidth) else Modifier)
            },
            floatingActionButton = { if (showsRecord && !appSide) RecordButton(state) },
        ) { padding ->
            FeedBody(state, listState, padding, scrollBehavior, appSide = appSide, showsRecord = showsRecord)
        }
    }
    ReportingHost(state.reporting)
    QuoteSheetHost(state.quote)
}

/**
 * The filter, then the timeline. The filter stays put above the list rather than scrolling in it: a lazy item that scrolls off is disposed,
 * and the control's state with it. [listModifier] goes on the list, inside pull to refresh, so a pull at the top expands a collapsed title
 * before it refreshes.
 */
// Not the composable's own modifier: it goes on the list inside, never on the column.
@Suppress("ModifierNaming", "ModifierWithoutDefault")
@Composable
internal fun FeedList(
    state: FeedState,
    listState: LazyListState,
    padding: FeedListPadding,
    filterWidth: Dp,
    reserve: Dp,
    side: SidePlacement?,
    listModifier: Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    val listPadding = padding.list
    Column(Modifier.fillMaxSize()) {
        SubCircuitContent(
            state.filterScreen,
            outerEventSink = { event ->
                if (event is FeedFilterOuterEvent.Changed) state.eventSink(FeedEvent.FilterChanged(event.filter))
            },
            // Not the list's padding, whose bottom would open a gap under the control.
            modifier =
                Modifier.padding(
                        start = listPadding.calculateStartPadding(layoutDirection),
                        top = padding.scaffold.calculateTopPadding(),
                        end = listPadding.calculateEndPadding(layoutDirection),
                    )
                    // As wide as the cards under it, beside the web's side column.
                    .readableWidth(filterWidth, inset = PageRhythm.Gutter)
                    // Nothing under it: the list's own 12dp parts it from the first heading or card (feed/feed-cards).
                    .padding(top = 8.dp),
        )
        val refresh = { state.eventSink(FeedEvent.Refresh) }
        // The app is up once the feed has loaded, not at its first frame: Android's startup time and the startup benchmark run to here.
        ReportDrawnWhen { state.content.hasLoaded }
        ContentStateLayout(state.content, UiError.Kind.LoadFeed, onRetry = refresh, contentPadding = listPadding) {
            if (LocalUiPlatform.current.isMobile) {
                AppPullToRefresh(
                    isRefreshing = state.content.isLoading,
                    onRefresh = refresh,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = listPadding,
                ) {
                    Timeline(state, listState, listPadding, showRefreshProgress = false, listModifier, reserve, side)
                }
            } else {
                Timeline(state, listState, listPadding, showRefreshProgress = true, listModifier, reserve, side)
            }
        }
    }
}

@Composable
private fun Timeline(
    state: FeedState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    showRefreshProgress: Boolean,
    modifier: Modifier = Modifier,
    reserve: Dp = 0.dp,
    side: SidePlacement? = null,
) {
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val days = remember(state.items, now.toLocalDateTime(zone).date, zone) { state.days(now, zone) }
    // The athlete's week heads their feed on desktop (ui/app-shell); Android's is in its sky (ui/phone-sky), and the web keeps its week
    // for its side column.
    val inSky = showsTabSky()
    val week = state.week?.takeIf { LocalWebChrome.current == null && !inSky }
    // On the web the site footer closes the page, so no gap under the list (ui/web-shell).
    val footer = showsWebFooter()
    ReadableList(listState, modifier.fillMaxSize(), contentPadding, reserve = reserve) { listPadding ->
        LazyColumn(
            state = listState,
            contentPadding = listPadding + PaddingValues(top = 12.dp, bottom = if (footer) 0.dp else 16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            week?.let { yourWeek(it) }
            uploadRow(state)
            item {
                RefreshStatus(
                    state.content,
                    UiError.Kind.LoadFeed,
                    onRetry = { state.eventSink(FeedEvent.Refresh) },
                    // Its own row, clear of the card under it.
                    Modifier.padding(bottom = 12.dp),
                    showProgress = showRefreshProgress,
                )
            }
            goalTiles(state, underWeek = week != null)
            leadingItems(state, underWeek = week != null)
            timelineItems(state, days, firstDayTop = state.firstDayTop(underWeek = week != null))
            emptyFeed(state)
            if (footer) webFooterItem(listState, 16.dp, listPadding, side)
        }
    }
}

/**
 * What failed and the feed's one-time questions, over the timeline. A question that opens the list, with neither Your week ([underWeek])
 * nor anything else over it, has the list's own gap over it.
 */
private fun LazyListScope.leadingItems(state: FeedState, underWeek: Boolean) {
    state.error?.let { item { ErrorText(it, Modifier.padding(top = 12.dp)) } }
    val above = underWeek || state.showsUploads || state.goals.showsAny || state.error != null
    if (state.askSegments) item { SegmentsPrompt(state, Modifier.padding(top = if (above) 12.dp else 0.dp)) }
    if (state.askGroups) item { GroupsPrompt(state, Modifier.padding(top = if (above || state.askSegments) 12.dp else 0.dp)) }
}

private val FeedState.showsUploads: Boolean
    get() = FeedUploadTexts.refused(uploads) != null || FeedUploadTexts.uploading(uploads) != null

/**
 * The gap over the timeline's first day: a band's right under the goals, a group's under anything else that leads it, Your week
 * ([underWeek]) included, and none when nothing does, since the filter is over it.
 */
private fun FeedState.firstDayTop(underWeek: Boolean): Dp {
    val asks = error != null || askSegments || askGroups
    return when {
        asks -> DAY_TOP
        goals.showsAny -> DAY_UNDER_BAND
        underWeek || showsUploads -> DAY_TOP
        else -> 0.dp
    }
}

/** Asks once whether to turn segment matching on; either answer is saved, so it isn't asked again. */
@Composable
private fun SegmentsPrompt(state: FeedState, modifier: Modifier = Modifier) {
    AppTile(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.feed_segments_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.feed_segments_body), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                AppTextButton(onClick = { state.eventSink(FeedEvent.AnswerSegments(on = false)) }) {
                    Text(stringResource(Res.string.feed_segments_not_now))
                }
                AppButton(onClick = { state.eventSink(FeedEvent.AnswerSegments(on = true)) }) {
                    Text(stringResource(Res.string.feed_segments_turn_on))
                }
            }
        }
    }
}

/** Asks once whose activities the athlete's may be grouped with; any answer is saved, so it isn't asked again. */
@Composable
private fun GroupsPrompt(state: FeedState, modifier: Modifier = Modifier) {
    AppTile(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.feed_groups_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.feed_groups_body), style = MaterialTheme.typography.bodyMedium)
            FlexBox(
                Modifier.fillMaxWidth(),
                config = {
                    wrap(FlexWrap.Wrap)
                    gap(8.dp)
                    justifyContent(FlexJustifyContent.End)
                },
            ) {
                AppTextButton(onClick = { state.eventSink(FeedEvent.AnswerGroups(GroupChoice.OFF)) }) {
                    Text(stringResource(Res.string.feed_segments_not_now))
                }
                AppSecondaryButton(onClick = { state.eventSink(FeedEvent.AnswerGroups(GroupChoice.CONNECTED)) }) {
                    Text(stringResource(Res.string.settings_groups_connected))
                }
                AppButton(onClick = { state.eventSink(FeedEvent.AnswerGroups(GroupChoice.ANYONE)) }) {
                    Text(stringResource(Res.string.settings_groups_anyone))
                }
            }
        }
    }
}

/** "+": add an activity by hand, or import a file (Android records from its button, and desktop and web can't). */
@Composable
internal fun AddActivityMenu(state: FeedState, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val items = shellAddItems(canRecord = false) { state.eventSink(FeedEvent.Add(it)) }
    Box(modifier) {
        AppIconButton(AppIcon.Add, FeedTexts.add().string(), onClick = { open = true })
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

/**
 * The timeline's activities, import cards, posts and reposted posts, in their order, each day's first under its day ([days]): the heading
 * and that item one lazy item. A grey band ([AppItemBand]) splits an item, or a day, from the item before it, and none comes under a
 * heading. The first day's heading has [firstDayTop] over it, by what leads the list.
 */
private fun LazyListScope.timelineItems(state: FeedState, days: FeedDayPlan, firstDayTop: Dp) {
    state.items.forEachIndexed { index, item ->
        val key = state.keyOf(item)
        val day = days.header(key)
        if (day == null) {
            item(key = key, contentType = item.cardType) { TimelineCard(state, item, days.isUnderOwnDay(key), divider = index > 0) }
        } else {
            item(key = key, contentType = "day-${item.cardType}") {
                Column {
                    if (index > 0) AppItemBand()
                    DayHeader(day.string(), top = if (index > 0) DAY_UNDER_BAND else firstDayTop)
                    TimelineCard(state, item, days.isUnderOwnDay(key), divider = false)
                }
            }
        }
    }
}

/** Which card [TimelineCard] draws an item as, so a scrolled-off card is reused only for one like it. */
private val TimelineItem.cardType: String
    get() =
        when (this) {
            is ActivityView -> "activity"
            is ImportCardView -> "import"
            is PostView,
            is RepostedPostView -> "post"
            is TimelineItem.Unknown -> "unknown"
        }

/** Over the first day's heading, under what leads the feed: a group's gap, less what an action row keeps under its icons. */
private val DAY_TOP = PageRhythm.SectionGap - 12.dp

/** Over a day's heading under a band, which has already split it from the day before. */
private val DAY_UNDER_BAND = 16.dp

/** A day's header over its first item (feed/feed-cards), in line with the items' text and a heading for screen readers. */
@Composable
private fun DayHeader(text: String, top: Dp, modifier: Modifier = Modifier) {
    AppGroupHeader(text, modifier, top = top, inset = 0.dp, gap = 0.dp)
}

@Composable
private fun TimelineCard(state: FeedState, item: TimelineItem, underItsDay: Boolean, divider: Boolean) {
    when (item) {
        is ActivityView ->
            ActivityListCard(
                item,
                state.viewerDid,
                authorClickable = true,
                state.revealed,
                onEvent = { state.eventSink(FeedEvent.Activity(it)) },
                underItsDay = underItsDay,
                divider = divider,
            )
        is ImportCardView -> ImportCard(item, onClick = { state.eventSink(FeedEvent.OpenImportBatch(item)) }, divider = divider)
        is PostView ->
            PostCard(
                item,
                state.viewerDid,
                state.reporting.available,
                onEvent = { state.eventSink(FeedEvent.Post(it)) },
                underItsDay = underItsDay,
                divider = divider,
            )
        is RepostedPostView ->
            PostCard(
                item.post,
                state.viewerDid,
                state.reporting.available,
                onEvent = { state.eventSink(FeedEvent.Post(it)) },
                reason = item.reason,
                divider = divider,
            )
        is TimelineItem.Unknown -> Unit
    }
}
