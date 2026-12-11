package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.feedfilter.FeedFilterOuterEvent
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.QuoteSheetHost
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppPullToRefresh
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_clear
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_anyone
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_body
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_connected
import io.github.solcott.activitytracker.composeApp.resources.feed_groups_title
import io.github.solcott.activitytracker.composeApp.resources.feed_record
import io.github.solcott.activitytracker.composeApp.resources.feed_refresh
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_body
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_not_now
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_title
import io.github.solcott.activitytracker.composeApp.resources.feed_segments_turn_on
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.uistate.isLoading
import kotlinx.collections.immutable.toImmutableList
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
    val scopeMenu =
        FeedTexts.scopes(state)
            .map { option ->
                AppMenuItem(option.label.string(), checked = option.chosen) { state.eventSink(FeedEvent.SetScope(option.scope)) }
            }
            .toImmutableList()
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier,
        topBar = {
            AppTopBar(
                title = FeedTexts.title(state).string(),
                scrollBehavior = scrollBehavior,
                titleMenu = scopeMenu,
                actions = {
                    if (platform.hasPointer) {
                        AppIconButton(AppIcon.Refresh, stringResource(Res.string.feed_refresh), { state.eventSink(FeedEvent.Refresh) })
                    }
                    // The web shell's bar has Add activity of its own (ui/web-shell).
                    if (LocalWebChrome.current == null) AddActivityMenu(state)
                },
            )
        },
        floatingActionButton = {
            if (state.canRecord && platform == UiPlatform.Android) {
                ExtendedFloatingActionButton(
                    onClick = { state.eventSink(FeedEvent.Record) },
                    icon = { PlatformIcon(AppIcon.Record, null) },
                    text = { Text(stringResource(Res.string.feed_record)) },
                )
            }
        },
    ) { padding ->
        // On the list, inside pull to refresh, so a pull at the top expands a collapsed title before it refreshes.
        val timelineModifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
        val layoutDirection = LocalLayoutDirection.current
        // The filter stays put above the list rather than scrolling in it: a lazy item that scrolls off is disposed, and the control's
        // state with it.
        val listPadding =
            PaddingValues(
                start = padding.calculateStartPadding(layoutDirection),
                end = padding.calculateEndPadding(layoutDirection),
                bottom = padding.calculateBottomPadding(),
            )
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
                            top = padding.calculateTopPadding(),
                            end = listPadding.calculateEndPadding(layoutDirection),
                        )
                        .readableWidth()
                        // Nothing under it: the list's first gap (12) parts it from the first heading or card (feed/feed-cards).
                        .padding(top = 8.dp),
            )
            val refresh = { state.eventSink(FeedEvent.Refresh) }
            ContentStateLayout(state.content, UiError.Kind.LoadFeed, onRetry = refresh, contentPadding = listPadding) {
                if (platform.isMobile) {
                    AppPullToRefresh(
                        isRefreshing = state.content.isLoading,
                        onRefresh = refresh,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = listPadding,
                    ) {
                        Timeline(state, listState, listPadding, showRefreshProgress = false, timelineModifier)
                    }
                } else {
                    Timeline(state, listState, listPadding, showRefreshProgress = true, timelineModifier)
                }
            }
        }
    }
    ReportingHost(state.reporting)
    QuoteSheetHost(state.quote)
}

@Composable
private fun Timeline(
    state: FeedState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    showRefreshProgress: Boolean,
    modifier: Modifier = Modifier,
) {
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val headers = remember(state.items, now.toLocalDateTime(zone).date, zone) { state.dayHeaders(now, zone) }
    ReadableList(listState, modifier.fillMaxSize(), contentPadding) { listPadding ->
        LazyColumn(
            state = listState,
            // No top padding: the always-there refresh status row and its 12dp gap already part the list from the filter.
            contentPadding = listPadding + PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            val uploads = state.uploads
            FeedUploadTexts.refused(uploads)?.let { refused ->
                item(key = "rejected") {
                    AppTextButton(onClick = { state.eventSink(FeedEvent.OpenUploads) }) {
                        Text(refused.string(), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            FeedUploadTexts.uploading(uploads)?.let { uploading ->
                item(key = "uploading") {
                    AppTextButton(onClick = { state.eventSink(FeedEvent.OpenUploads) }) {
                        Column {
                            Text(uploading.string(), style = MaterialTheme.typography.bodySmall)
                            FeedUploadTexts.importsPaused(uploads)?.let { paused ->
                                Text(
                                    paused.string(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FeedUploadTexts.pausedUntil(uploads, LocalClock.current.now(), LocalTimeZone.current)?.let { until ->
                                Text(
                                    until.string(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item {
                RefreshStatus(
                    state.content,
                    UiError.Kind.LoadFeed,
                    onRetry = { state.eventSink(FeedEvent.Refresh) },
                    showProgress = showRefreshProgress,
                )
            }
            goalTiles(state)
            state.error?.let { item { ErrorText(it) } }
            if (state.askSegments) item { SegmentsPrompt(state) }
            if (state.askGroups) item { GroupsPrompt(state) }
            val leading =
                FeedUploadTexts.refused(uploads) != null ||
                    FeedUploadTexts.uploading(uploads) != null ||
                    state.error != null ||
                    state.askSegments ||
                    state.askGroups
            timelineItems(state, headers, leading)
            FeedTexts.empty(state)?.let { empty ->
                item {
                    Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(empty.string())
                        if (FeedTexts.emptyOffersClear(state)) {
                            AppTextButton(onClick = { state.eventSink(FeedEvent.ClearFilters) }) {
                                Text(stringResource(Res.string.feed_filter_clear))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Asks once whether to turn segment matching on; either answer is saved, so it isn't asked again. */
@Composable
private fun SegmentsPrompt(state: FeedState, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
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
    AppCard(modifier.fillMaxWidth()) {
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
                    Text(stringResource(Res.string.feed_groups_connected))
                }
                AppButton(onClick = { state.eventSink(FeedEvent.AnswerGroups(GroupChoice.ANYONE)) }) {
                    Text(stringResource(Res.string.feed_groups_anyone))
                }
            }
        }
    }
}

/** "+": add an activity by hand, or import a file (Android records from its button, and desktop and web can't). */
@Composable
private fun AddActivityMenu(state: FeedState, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val items =
        FeedTexts.addChoices(state, recordInMenu = false)
            .map { choice -> AppMenuItem(choice.label.string(), addIcon(choice.kind)) { state.eventSink(choice.event) } }
            .toImmutableList()
    Box(modifier) {
        AppIconButton(AppIcon.Add, FeedTexts.add().string(), onClick = { open = true })
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

private fun addIcon(kind: FeedAddKind): AppIcon =
    when (kind) {
        FeedAddKind.Record -> AppIcon.Record
        FeedAddKind.Manual -> AppIcon.ManualEntry
        FeedAddKind.Import -> AppIcon.Import
    }

/**
 * The timeline's activities, import cards, posts and reposted posts, in their order, each day's first under its day ([headers]): the
 * heading and that card one item, so the heading sits 8dp over what it names (DESIGN.md "Card pages") while cards stay 12dp apart. A
 * heading takes 8dp more above it, unless it opens the list (nothing [leading] it), where the filter is already over it.
 */
private fun LazyListScope.timelineItems(state: FeedState, headers: Map<String, AppText>, leading: Boolean) {
    state.items.forEachIndexed { index, item ->
        val key = state.keyOf(item)
        val day = headers[key]
        if (day == null) {
            item(key = key) { TimelineCard(state, item) }
        } else {
            item(key = key, contentType = "day") {
                Column(verticalArrangement = Arrangement.spacedBy(HEADING_TO_CARD)) {
                    DayHeader(day.string(), opensList = index == 0 && !leading)
                    TimelineCard(state, item)
                }
            }
        }
    }
}

/** With the header's own 4dp under it, a day's heading sits 8dp over its first card. */
private val HEADING_TO_CARD = 4.dp

/** A day's header over its first item (feed/feed-cards), in line with the cards' text and a heading for screen readers. */
@Composable
private fun DayHeader(text: String, opensList: Boolean, modifier: Modifier = Modifier) {
    AppSectionHeader(text, modifier.padding(top = if (opensList) 0.dp else 8.dp))
}

@Composable
private fun TimelineCard(state: FeedState, item: TimelineItem) {
    when (item) {
        is ActivityView ->
            ActivityListCard(
                item,
                state.viewerDid,
                authorClickable = true,
                state.revealed,
                onEvent = { state.eventSink(FeedEvent.Activity(it)) },
            )
        is ImportCardView -> ImportCard(item, onClick = { state.eventSink(FeedEvent.OpenImportBatch(item)) })
        is PostView -> PostCard(item, state.viewerDid, state.reporting.available, onEvent = { state.eventSink(FeedEvent.Post(it)) })
        is RepostedPostView ->
            PostCard(
                item.post,
                state.viewerDid,
                state.reporting.available,
                onEvent = { state.eventSink(FeedEvent.Post(it)) },
                reason = item.reason,
            )
        is TimelineItem.Unknown -> Unit
    }
}

/** The athlete's goal tiles at the head of their Following feed, when they have goals in progress. */
private fun LazyListScope.goalTiles(state: FeedState) {
    if (!state.goals.showsAny) return
    item(key = "goals") {
        FeedGoalTiles(
            state.goals,
            onAll = { state.eventSink(FeedEvent.OpenGoals) },
            onGoal = { state.eventSink(FeedEvent.OpenGoal(it)) },
        )
    }
}
