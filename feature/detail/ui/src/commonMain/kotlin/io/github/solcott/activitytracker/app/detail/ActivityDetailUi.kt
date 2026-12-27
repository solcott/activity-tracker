package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewBlock
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewEvent
import io.github.solcott.activitytracker.app.interactions.LikersList
import io.github.solcott.activitytracker.app.media.MediaMosaic
import io.github.solcott.activitytracker.app.media.mediaItems
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.CategoryLock
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.CountTap
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.HiddenCard
import io.github.solcott.activitytracker.app.ui.LikeAction
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MOSAIC_HEIGHT
import io.github.solcott.activitytracker.app.ui.MOSAIC_TILE_SHAPE
import io.github.solcott.activitytracker.app.ui.MediaMosaicUi
import io.github.solcott.activitytracker.app.ui.PanesThenFooter
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.CardsMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.FooterAtFoot
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.TwoUpCardsMinWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.bringToTop
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureHead
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.rememberFileHandOff
import io.github.solcott.activitytracker.app.ui.shownNameLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.uistate.ContentState
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch

@CircuitInject(ActivityDetailScreen::class, SessionScope::class)
@Composable
fun ActivityDetailUi(state: ActivityDetailState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val headline = remember { PageHeadline() }
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // The logbook panel names the page; the bar takes its sport and title once the panel's title has scrolled away (ui/card-pages).
            // The web's heading names it from the start, and the panel leaves the title out (ui/web-shell).
            val shown = state.content.data?.activity
            val inSky = LocalWebChrome.current != null
            AppTopBar(
                title = (shown?.let(ActivityPageTexts::heading) ?: ActivityPageTexts.title).string(),
                onBack = { state.eventSink(ActivityDetailEvent.Back) },
                scrollBehavior = scrollBehavior,
                titleShown = inSky || shown == null || headline.gone,
                titleIcon =
                    shown?.let { activity ->
                        { ActivityTypeIcon(activity.record.activityType, Modifier.size(if (inSky) 28.dp else 20.dp)) }
                    },
                // Signed out, the page says whose it is under its title (feed/signed-out-pages).
                subtitle = state.content.data?.takeIf { it.signedOut != null }?.let { ActivityPageTexts.byline(it.activity).string() },
                actions = {
                    val loaded = state.content.data
                    // Share before the page's menu (ui/share-link).
                    ShareLinkAction(loaded?.shareLink, more = blueskyShareItems(loaded))
                    loaded?.let { ManageMenu(it) }
                    if (loaded != null && ActivityPageTexts.offersReport(loaded)) OthersActivityMenu(loaded)
                },
            )
        },
    ) { padding ->
        val retry = { state.eventSink(ActivityDetailEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadActivity, retry, contentPadding = padding) { page ->
            // Built whenever the activity has loaded.
            page?.let { LoadedContent(it, state.content, padding, headline) }
        }
    }
}

/** The "…" menu on someone else's activity, beside where the owner's [ManageMenu] sits: Report. */
@Composable
private fun OthersActivityMenu(state: ActivityDetailPage) {
    val report = ActivityPageTexts.report.string()
    val name = shownNameLabel(state.activity.author)
    val items =
        remember(report, state, name) {
            persistentListOf(AppMenuItem(report) { ActivityPageTexts.reportEvent(state, name)?.let(state.reporting.eventSink) })
        }
    AppMoreMenu(ActivityPageTexts.more.string(), items)
}

@Composable
private fun LoadedContent(
    state: ActivityDetailPage,
    content: ContentState<*>,
    contentPadding: PaddingValues,
    headline: PageHeadline,
    modifier: Modifier = Modifier,
) {
    ReportingHost(state.reporting)
    BlueskyComposerHost(state)
    val handOff = rememberFileHandOff()
    val exported = state.export?.file
    SideEffect(exported) {
        if (exported != null) {
            handOff(exported)
            state.eventSink(ActivityDetailEvent.ExportHandedOff)
        }
    }
    if (ActivityPageTexts.waitsHidden(state)) {
        // Opened by URI: lists never show it, so the page waits behind a warning.
        FooterAtFoot(modifier.fillMaxSize(), contentPadding) {
            HiddenCard(onShow = { state.revealed.eventSink(ActivityPageTexts.hiddenKey(state)) }, Modifier.padding(16.dp))
        }
        return
    }
    // The owner edits the combination in a sheet, which closes once a split leaves nothing combined. Held here, above the layouts, so it
    // stays open when the window crosses a width.
    val combined = !state.activity.members.isNullOrEmpty()
    var editing by rememberSaveable(combined) { mutableStateOf(false) }
    val editMembers = if (state.manage != null) ({ editing = true }) else null
    val carry = remember { PageScrollCarry() }
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val logbook = remember(state, zone) { LogbookTexts.of(state, now, zone) }
    WithWindowWidth(modifier.fillMaxSize()) { width ->
        // Nothing will fill a cards column without panes, so the summary is the page: the medium layout, centred at a readable width.
        // One branch for the column at every width, so its list keeps its place between them.
        if (width == WindowWidth.Expanded && state.panesCards) {
            PanedPage(state, logbook, content, contentPadding, carry, headline, editMembers)
        } else {
            val columnWidth = if (width == WindowWidth.Expanded) WindowWidth.Medium else width
            ColumnPage(state, logbook, content, contentPadding, columnWidth, carry, headline, editMembers)
        }
    }
    if (editing && combined) {
        EditCombinationSheet(state.activity, state.dataSources, state.eventSink, onDismiss = { editing = false })
    }
    state.combineSuggestion?.takeIf { it.asPrompt }?.let { CombineSuggestionPrompt(it, state.eventSink) }
}

/**
 * Under 840dp: one list (feed/activity-page-layout). Compact windows stack the mosaic, the logbook panel, the owner's lines about the
 * recording, the likes and comments card, training load, the cards in the sport's order (the lead open, the rest as strips, tables five
 * rows long), segments, lifts and the All data row; medium ones put the mosaic and the panel side by side and set the strips two to a row.
 * Once the panel scrolls away, the section bar sticks under the bar. A wider window lays out the medium page too, in a centred readable
 * column, once it knows it has no charts, segments or lifts to set beside a pane ([ActivityDetailPage.panesCards]).
 */
@Composable
private fun ColumnPage(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    content: ContentState<*>,
    contentPadding: PaddingValues,
    width: WindowWidth,
    carry: PageScrollCarry,
    headline: PageHeadline,
    editMembers: (() -> Unit)?,
) {
    val medium = width == WindowWidth.Medium
    val rows = cardRows(state, if (medium) 2 else 1)
    val offersData = ActivityDataTexts.offered(state.data)
    // Every item's key, in the list's order, so a section finds the item it scrolls to.
    val keys = pageKeys(state, rows, medium, offersData)
    // Started where the paned page was, when the window has just narrowed past 840dp.
    val listState = rememberSaveable(saver = LazyListState.Saver) { carry.intoColumn(keys) }
    carry.column(listState, keys)
    val tops = remember { CardTops() }
    // The panel's item: the overview's on a medium window, where it sits beside the mosaic.
    val panelIndex = keys.indexOf(if (medium) PageJump.OVERVIEW else PANEL_KEY)
    val title = remember { TitlePlace() }
    val coveredTop = with(LocalDensity.current) { contentPadding.calculateTopPadding().roundToPx() }
    val gone = rememberHeadlineGone(listState, panelIndex, title.bottom, coveredTop)
    SideEffect { headline.source = gone }
    val scope = rememberCoroutineScope()
    val reduced = reducesMotion()
    val onJump = { key: String ->
        keys.indexOf(key).takeIf { it >= 0 }?.let { scope.launch { listState.bringToTop(it, reduced = reduced) } }
        Unit
    }
    // A card's section scrolls to its place in the cards' item.
    val positionOf = { jump: PageJump ->
        val card = jump.card
        if (card == null) keys.indexOf(jump.key).takeIf { it >= 0 }?.let { JumpPosition(it) }
        else tops.of(jump.key)?.let { JumpPosition(keys.indexOf(CARDS_KEY), it) }
    }
    val jumper = rememberSectionJump(state, listState, keys.indexOf(CARDS_KEY), positionOf)
    val openPicture = { jump: PageJump ->
        scope.launch { jumper.open(jump) }
        Unit
    }
    val footer = showsWebFooter()
    Box(Modifier.fillMaxSize()) {
        ReadableList(listState, Modifier.fillMaxSize(), contentPadding) { listPadding ->
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                // On the web the site footer closes the page, so no gap under it (ui/web-shell).
                contentPadding = listPadding + PaddingValues(top = CARD_PADDING, bottom = if (footer) 0.dp else CARD_PADDING),
                verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
            ) {
                // Over the loaded page, in the first item so it leaves no gap when idle: a spinner while it reloads, or why the last
                // reload failed with Retry.
                val refresh: @Composable () -> Unit = {
                    RefreshStatus(content, UiError.Kind.LoadActivity, onRetry = { state.eventSink(ActivityDetailEvent.Retry) })
                }
                if (medium) {
                    item(key = PageJump.OVERVIEW) {
                        Column(title.item) {
                            refresh()
                            // The panel beside the mosaic, or alone across the column when there's no mosaic.
                            Row(horizontalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
                                if (hasMedia(state)) PageMedia(state, openPicture, Modifier.weight(1f), height = MEDIUM_MOSAIC_HEIGHT)
                                LogbookPanel(state, logbook, onJump, Modifier.weight(1f), onTitleLayout = title::placed)
                            }
                        }
                    }
                } else {
                    item(key = PageJump.OVERVIEW) {
                        Column {
                            refresh()
                            PageMedia(state, openPicture)
                        }
                    }
                    item(key = PANEL_KEY) { LogbookPanel(state, logbook, onJump, title.item, onTitleLayout = title::placed) }
                }
                afterPanel(state, editMembers, compact = width == WindowWidth.Compact)
                if (rows.isNotEmpty()) item(key = CARDS_KEY) { CardGrid(state, rows, inPane = false, tops) }
                segments(state)
                sitesReached(state)
                lifts(state)
                tracks(state)
                if (offersData) item(key = PageJump.ALL_DATA) { AllDataRow(state, inPane = false) }
                if (footer) webFooterItem(listState, 0.dp, listPadding)
            }
        }
        StickyJumps(
            state,
            listState,
            gone.value,
            positionOf,
            Modifier.align(Alignment.TopCenter).padding(top = contentPadding.calculateTopPadding()),
        )
    }
}

/**
 * From 840dp: a side pane with the mosaic, the logbook panel, the owner's lines about the recording, the likes and comments card, Together
 * with, training load and the All data row (or All data itself, once opened there), scrolling on its own so it stays in view, beside the
 * cards, their strips two to a row once their pane has room. Only while it has cards or may still get them
 * ([ActivityDetailPage.panesCards]).
 */
@Composable
private fun PanedPage(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    content: ContentState<*>,
    contentPadding: PaddingValues,
    carry: PageScrollCarry,
    headline: PageHeadline,
    editMembers: (() -> Unit)?,
) {
    val offersData = ActivityDataTexts.offered(state.data)
    val paneKeys = paneKeys(state, offersData)
    val cardsKeys = cardsKeys(state)
    // Started where the column was, when the window has just widened past 840dp.
    val paneState = rememberSaveable(saver = LazyListState.Saver) { carry.intoPane(paneKeys, cardsKeys) }
    val cardsState = rememberSaveable(saver = LazyListState.Saver) { carry.intoCards(cardsKeys) }
    carry.paned(paneState, paneKeys, cardsState, cardsKeys)
    val padding = contentPadding + PaddingValues(CARD_PADDING)
    // The pane scrolls on its own, so its place decides the bar's title; with All data open there, the panel is gone.
    val title = remember { TitlePlace() }
    val coveredTop = with(LocalDensity.current) { contentPadding.calculateTopPadding().roundToPx() }
    val paneGone = rememberHeadlineGone(paneState, paneKeys.indexOf(PANEL_KEY), title.bottom, coveredTop)
    val dataOpen = remember { mutableStateOf(true) }
    SideEffect { headline.source = if (state.allData != null) dataOpen else paneGone }
    val scope = rememberCoroutineScope()
    val reduced = reducesMotion()
    val onJump = { key: String ->
        val inCards = cardsKeys.indexOf(key)
        val inPane = paneKeys.indexOf(key)
        when {
            inCards >= 0 -> scope.launch { cardsState.bringToTop(inCards, reduced = reduced) }
            inPane >= 0 -> scope.launch { paneState.bringToTop(inPane, reduced = reduced) }
        }
        Unit
    }
    val tops = remember { CardTops() }
    // The picture's section is in the other column, which scrolls to it.
    val jumper =
        rememberSectionJump(state, cardsState, cardsKeys.indexOf(CARDS_KEY)) { jump ->
            if (jump.card == null) cardsKeys.indexOf(jump.key).takeIf { it >= 0 }?.let { JumpPosition(it) }
            else tops.of(jump.key)?.let { JumpPosition(cardsKeys.indexOf(CARDS_KEY), it) }
        }
    val openPicture = { jump: PageJump ->
        scope.launch { jumper.open(jump) }
        Unit
    }
    // On the web the site footer follows both columns, full width, once the page ends (ui/web-shell).
    // All data replaces the pane's list while open, so the footer waits on it instead; keyed on where it opened, so a second
    // Show all starts there afresh.
    val dataState = key(state.allData) { rememberLazyListState() }
    val paneList = if (state.allData != null) dataState else paneState
    PanesThenFooter(persistentListOf(paneList, cardsState)) { panes ->
        // Under the web shell's heading and inside its row (ui/web-shell); elsewhere centred.
        Row(panes.readableWidth(SidePaneWidth + CardsMaxWidth, inset = CARD_PADDING)) {
            Box(Modifier.width(SidePaneWidth).fillMaxHeight()) {
                val allData = state.allData
                if (allData != null) {
                    key(allData) {
                        ActivityDataList(
                            state.data,
                            dataState,
                            padding,
                            onOpenGear = { state.eventSink(ActivityDetailEvent.OpenGear(it)) },
                            before = { PaneDataHeader(state) },
                        )
                        AppVerticalScrollbar(dataState, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = paneState,
                        contentPadding = padding,
                        verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
                    ) {
                        // Over the loaded page, in the first item so it leaves no gap when idle and the panes' tops line up: a
                        // spinner while it reloads, or why the last reload failed with Retry.
                        val refresh: @Composable () -> Unit = {
                            RefreshStatus(content, UiError.Kind.LoadActivity, onRetry = { state.eventSink(ActivityDetailEvent.Retry) })
                        }
                        val media = MEDIA_KEY in paneKeys
                        if (media) {
                            item(key = MEDIA_KEY) {
                                Column {
                                    refresh()
                                    PageMedia(state, openPicture)
                                }
                            }
                        }
                        item(key = PANEL_KEY) {
                            Column(title.item) {
                                if (!media) refresh()
                                LogbookPanel(state, logbook, onJump, onTitleLayout = title::placed)
                            }
                        }
                        afterPanel(state, editMembers)
                        if (offersData) item(key = PageJump.ALL_DATA) { AllDataRow(state, inPane = true) }
                    }
                    AppVerticalScrollbar(paneState, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
                }
            }
            BoxWithConstraints(Modifier.weight(1f, fill = false).widthIn(max = CardsMaxWidth).fillMaxHeight()) {
                val columns = if (maxWidth >= TwoUpCardsMinWidth) 2 else 1
                val rows = cardRows(state, columns)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = cardsState,
                    contentPadding = padding,
                    verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
                ) {
                    // Always the first item, empty until the charts load: a list keeps its first item where it is when items arrive
                    // above it, so the segments would otherwise stay at the top and push the cards above the fold.
                    item(key = CARDS_KEY) { CardGrid(state, rows, inPane = true, tops) }
                    segments(state)
                    sitesReached(state)
                    lifts(state)
                    tracks(state)
                }
                AppVerticalScrollbar(cardsState, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
            }
        }
    }
}

private val MEDIUM_MOSAIC_HEIGHT = 240.dp

/** An effort picture that opens a page: taller than a card's. */
private val PAGE_CHART_HEIGHT = 200.dp

/**
 * The owner's lines about the recording, right after the logbook panel: the other recordings or the activity it's one of, the members or
 * the combined activity it's in, the combine suggestion, and what an action reported.
 */
@Composable
internal fun ManageLines(state: ActivityDetailPage, editMembers: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Recordings(state.activity, onOpen = { state.eventSink(ActivityDetailEvent.OpenActivity(it)) })
        Members(state.activity, onOpen = { state.eventSink(ActivityDetailEvent.OpenActivity(it)) }, onEdit = editMembers)
        state.combineSuggestion?.takeIf { !it.asPrompt }?.let { CombineSuggestionBanner(it, state.eventSink) }
        StillPostedNotice(state.manage, state.eventSink)
        state.manage?.error?.let { ErrorText(it) }
        state.routeError?.let { ErrorText(it) }
        ActivityPageTexts.notices(state).forEach { Text(it.string(), style = MaterialTheme.typography.bodySmall) }
    }
}

/** Whether the page opens with something to see: a route, photos or its effort picture, which is there or not whatever the units. */
internal fun hasMedia(state: ActivityDetailPage): Boolean =
    state.route != null || state.activity.mediaItems().isNotEmpty() || state.picture(UnitSystem.Metric) != null

/**
 * The map and photos as the page's mosaic (feed/activity-page-layout), the map marked with the Map category's visibility on the owner's
 * page when it's narrower than the activity. Without a route its effort picture stands beside the photos, or alone (feed/effort-pictures),
 * drawn before the charts load; a tap runs [onPicture] once the page has the section it is drawn from. Nothing when it has none of them.
 */
@Composable
private fun PageMedia(
    state: ActivityDetailPage,
    onPicture: (PageJump) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = MOSAIC_HEIGHT,
) {
    val activity = state.activity
    val media = remember(activity) { activity.mediaItems() }
    val units = LocalUnitSystem.current
    val picture = remember(state.page.pictured, state.route, units) { state.picture(units) }
    val openPicture = state.pictureJump?.let { jump -> { onPicture(jump) } }
    val mosaic = remember(media, state.route, picture) { MediaMosaic.of(state.route != null, media.size, picture != null) }
    if (mosaic == null) {
        picture?.let { EffortPictureHead(it, PAGE_CHART_HEIGHT, modifier, MOSAIC_TILE_SHAPE, openPicture) }
        return
    }
    val decision = remember(activity, state.isOwn) { ModerationDecision.of(activity.labels, activity.author.labels, state.isOwn) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MediaMosaicUi(
            mosaic,
            media,
            onOpen = { state.eventSink(ActivityDetailEvent.OpenMedia(it)) },
            height = height,
            subject = activity.record.title,
            // The owner sees their whole route, marked where it starts and ends outside their privacy zones; everyone else the polyline
            // trimmed by them, marked at its own ends.
            map =
                state.route?.let { route ->
                    { mapModifier, mapHeight ->
                        ActivityMap(
                            route.polyline,
                            mapModifier,
                            mapHeight,
                            route.gaps,
                            route.ends,
                            onExpand = { state.eventSink(ActivityDetailEvent.OpenMap) },
                        )
                    }
                },
            blur = remember(activity) { ModerationDecision.mediaOf(activity.labels, activity.author.labels) },
            revealed = activity.uri.value in state.revealed,
            onReveal = { state.revealed.eventSink(activity.uri.value) },
            takenDown = decision == ModerationDecision.Takedown,
            effort = picture,
            onEffort = openPicture,
        )
        state.page.mapMark?.let { CategoryLock(DetailCategory.MAP, it) }
    }
}

/**
 * The social card, or on another app's shared activity the card naming that app, with Bring into the app on the owner's own
 * (feed/formy-activities, feed/formy-adoption).
 */
@Composable
internal fun SocialOrShared(state: ActivityDetailPage) {
    if (state.sharedFrom != null) SharedFrom(state, onBringIn = { state.eventSink(ActivityDetailEvent.BringIn) }) else Social(state)
}

/**
 * Everything social about the activity in one card: its action row (Like on someone else's, with its count, and comments), who liked it
 * once shown and why a like couldn't be given, then, over a hairline, its comments in brief (feed/comments), which open the Comments
 * screen.
 */
@Composable
private fun Social(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
            Actions(state)
            val inset = Modifier.padding(horizontal = 12.dp)
            state.likeError?.let { ErrorText(it, inset) }
            state.blockError?.let { ErrorText(it, inset) }
            state.likesList?.let { list -> LikersList(list, { state.eventSink(ActivityDetailEvent.OpenProfile(it)) }, inset) }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)
            CommentsPreviewBlock(state.comments, Modifier.padding(bottom = 8.dp))
        }
    }
}

/**
 * The page's action row (DESIGN.md "Action row"): Like (on someone else's activity), whose count shows or hides who liked it while anyone
 * has, and the comment icon and count, which open the Comments screen.
 */
@Composable
private fun Actions(state: ActivityDetailPage) {
    val comments = state.comments
    val openComments = { comments.eventSink(CommentsPreviewEvent.OpenAll) }
    CardActionRow(
        like = {
            LikeAction(
                ActivityPageTexts.likes(state),
                ActivityPageTexts.like.string(),
                ({ state.eventSink(ActivityDetailEvent.ToggleLike) }).takeIf { state.offersLike },
                liked = state.liked,
                countTap =
                    CountTap(ActivityPageTexts.likesToggle(shown = state.likesList != null).string()) {
                            state.eventSink(ActivityDetailEvent.ToggleLikesList)
                        }
                        .takeIf { ActivityPageTexts.showsLikesToggle(state) },
            )
        },
        comment = {
            val label = comments.openText.string()
            CardAction(AppIcon.Comment, comments.cardCount, label, openComments, countTap = CountTap(label, openComments))
        },
    )
}

/** The logbook panel's item, and the owner's lines about the recording after it. */
internal const val PANEL_KEY = "panel"
internal const val MANAGE_KEY = "manage"

/** Whether the bar shows the page's title: the page in view says, by the panel's title having scrolled away ([rememberHeadlineGone]). */
@Stable
internal class PageHeadline {
    var source: State<Boolean>? by mutableStateOf(null)

    val gone: Boolean
        get() = source?.value ?: false
}

/** Where the logbook panel's title ends in its list item, for [rememberHeadlineGone]: [item] marks the item's root, [placed] the title. */
@Stable
internal class TitlePlace {
    private var root: LayoutCoordinates? = null

    /** Pixels from the item's top to the title's bottom; null until laid out. */
    var bottom: Int? by mutableStateOf(null)
        private set

    val item: Modifier = Modifier.onPlaced { root = it }

    fun placed(title: LayoutCoordinates) {
        val item = root?.takeIf { it.isAttached } ?: return
        bottom = (item.localPositionOf(title, Offset.Zero).y + title.size.height).roundToInt()
    }
}
