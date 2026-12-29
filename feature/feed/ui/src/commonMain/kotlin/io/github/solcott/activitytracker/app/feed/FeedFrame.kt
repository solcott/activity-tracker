package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.SidePlacement
import io.github.solcott.activitytracker.app.ui.SkyWeekHead
import io.github.solcott.activitytracker.app.ui.WebSideColumn
import io.github.solcott.activitytracker.app.ui.WebSideReserve
import io.github.solcott.activitytracker.app.ui.WithSidePane
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.TabSky
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.readableSpan
import io.github.solcott.activitytracker.app.ui.skyWeekOf
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.feed_record
import io.github.solcott.activitytracker.composeApp.resources.feed_refresh
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The feed's bar: its scope as the title's menu, the week in the web's sky, Find athletes, Refresh with a pointer and Add where the shell
 * has none.
 */
@Composable
internal fun FeedTopBar(state: FeedState, scrollBehavior: TopAppBarScrollBehavior, modifier: Modifier = Modifier) {
    val platform = LocalUiPlatform.current
    val scopeMenu =
        FeedTexts.scopes(state)
            .map { option ->
                AppMenuItem(option.label.string(), checked = option.chosen) { state.eventSink(FeedEvent.SetScope(option.scope)) }
            }
            .toImmutableList()
    val week = skyWeekOf(state.week)
    AppTopBar(
        title = FeedTexts.title(state).string(),
        modifier = modifier,
        scrollBehavior = scrollBehavior,
        titleMenu = scopeMenu,
        // The web sky's ranges are the athlete's weeks (ui/web-shell).
        skyWeek = week,
        // Android's too, with the week's figures over them in place of the Your week card (ui/phone-sky).
        tabSky = TabSky(week, head = { SkyWeekHead(state.week) }),
        actions = {
            AppIconButton(AppIcon.FindPeople, FeedSideTexts.findAthletes().string(), { state.eventSink(FeedEvent.OpenFind) })
            if (platform.hasPointer) {
                AppIconButton(AppIcon.Refresh, stringResource(Res.string.feed_refresh), { state.eventSink(FeedEvent.Refresh) })
            }
            // A shell that offers Add (the web's header, and each app shell once it places one) leaves the feed none of its own
            // (ui/app-shell).
            if (LocalShellAdd.current == null) AddActivityMenu(state)
        },
    )
}

/**
 * Under the feed's bar: the filter and timeline, with the side column beside them where the window has room (feed/feed-cards): over the
 * page's right on a wide web page (ui/web-shell), else a pane beside the list on an expanded window ([appSide]), where Record stands over
 * the list's corner rather than the pane's cards.
 */
@Composable
internal fun FeedBody(
    state: FeedState,
    listState: LazyListState,
    padding: PaddingValues,
    scrollBehavior: TopAppBarScrollBehavior,
    appSide: Boolean,
    showsRecord: Boolean,
) {
    val layoutDirection = LocalLayoutDirection.current
    val listPadding =
        PaddingValues(
            start = padding.calculateStartPadding(layoutDirection),
            end = padding.calculateEndPadding(layoutDirection),
            bottom = padding.calculateBottomPadding(),
        )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val alignment = contentAlignment()
        val webSide = LocalWebChrome.current != null && alignment is ContentAlignment.Start && maxWidth >= ContentAlignment.START_MIN
        ReportSideShown(webSide || appSide, state)
        val reserve = if (webSide) WebSideReserve else 0.dp
        val span = readableSpan(maxWidth, alignment, reserve = reserve)
        val placement = remember { SidePlacement() }
        val sidePane: (@Composable ColumnScope.() -> Unit)? = if (appSide) ({ FeedSideColumn(state, web = false) }) else null
        WithSidePane(padding, sidePane) {
            Box(Modifier.fillMaxSize()) {
                FeedList(
                    state,
                    listState,
                    FeedListPadding(padding, listPadding),
                    // Centred, wider by the margins the filter keeps inside itself, so its chips line up with the list.
                    filterWidth = if (webSide) span.width else ReadableMaxWidth + PageRhythm.Gutter * 2,
                    reserve = reserve,
                    side = placement.takeIf { webSide },
                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection).then(if (webSide) placement.list else Modifier),
                )
                if (showsRecord && appSide) {
                    RecordButton(
                        state,
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp + padding.calculateBottomPadding()),
                    )
                }
            }
        }
        if (webSide) {
            WebSideColumn(listState, placement, top = padding.calculateTopPadding() + 8.dp) { FeedSideColumn(state, web = true) }
        }
    }
}

/** Says the side column shows once it does, and again if it goes: a window that never shows one (a phone) never asks for its loads. */
@Suppress("UnnecessaryLaunchedEffect") // Once per change: a SideEffect would send it again on every composition.
@Composable
private fun ReportSideShown(sideShown: Boolean, state: FeedState) {
    var saidShown by remember { mutableStateOf(false) }
    LaunchedEffect(sideShown) {
        if (sideShown || saidShown) state.eventSink(FeedEvent.SideShown(sideShown))
        saidShown = saidShown || sideShown
    }
}

/** The scaffold's padding, and the list's: the scaffold's sides and bottom, its top left to the filter above the list. */
@Immutable internal class FeedListPadding(val scaffold: PaddingValues, val list: PaddingValues)

/** Android's Record, its own idiom: in the scaffold's corner, or over the list's beside the side pane. */
@Composable
internal fun RecordButton(state: FeedState, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = { state.eventSink(FeedEvent.Record) },
        modifier = modifier,
        icon = { PlatformIcon(AppIcon.Record, null) },
        text = { Text(stringResource(Res.string.feed_record)) },
    )
}
