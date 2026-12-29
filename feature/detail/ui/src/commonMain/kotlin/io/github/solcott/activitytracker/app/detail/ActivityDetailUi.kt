package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewBlock
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewEvent
import io.github.solcott.activitytracker.app.interactions.LikersList
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.CardAction
import io.github.solcott.activitytracker.app.ui.CardActionRow
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.CountTap
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.HiddenCard
import io.github.solcott.activitytracker.app.ui.LikeAction
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.ModerationNotice
import io.github.solcott.activitytracker.app.ui.PanesThenFooter
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.CardsMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.FooterAtFoot
import io.github.solcott.activitytracker.app.ui.adaptive.PageHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.TwoUpCardsMinWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.contentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.adaptive.readableSpan
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.app.ui.bringToTop
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.rememberFileHandOff
import io.github.solcott.activitytracker.app.ui.rememberPanesScroll
import io.github.solcott.activitytracker.app.ui.shownNameLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.uistate.ContentState
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@CircuitInject(ActivityDetailScreen::class, SessionScope::class)
@Composable
fun ActivityDetailUi(state: ActivityDetailState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val headline = remember { PageHeadline() }
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // The header names the page; the bar takes its sport and title once the header's title has scrolled away (ui/card-pages).
            // The web's heading over the header holds them from the start, with the actions on its line.
            val shown = state.content.data?.activity
            val inHeading = headingHoldsTitle()
            AppTopBar(
                title = (shown?.let(ActivityPageTexts::heading) ?: ActivityPageTexts.title).string(),
                onBack = { state.eventSink(ActivityDetailEvent.Back) },
                scrollBehavior = scrollBehavior,
                titleShown = shown == null || inHeading || headline.gone,
                header = headline.header,
                titleIcon =
                    shown?.let { activity ->
                        { ActivityTypeIcon(activity.record.activityType, Modifier.size(if (inHeading) 28.dp else 20.dp)) }
                    },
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
            // The web's title is in the heading, so a medium page keeps the heading's margins; a wider one stands under it already.
            val underHeading = width == WindowWidth.Medium && headingHoldsTitle()
            ColumnPage(state, logbook, content, contentPadding, columnWidth, underHeading, carry, headline, editMembers)
        }
    }
    if (editing && combined) {
        EditCombinationSheet(state.activity, state.dataSources, state.eventSink, onDismiss = { editing = false })
    }
    state.combineSuggestion?.takeIf { it.asPrompt }?.let { CombineSuggestionPrompt(it, state.eventSink) }
}

/**
 * Under 840dp: one list (feed/activity-page-layout). Compact windows stack the header, the owner's lines about the recording, the likes and
 * comments card, training load, the cards in the sport's order (the lead open, the rest as strips, tables five rows long), segments, lifts
 * and the All data row; medium ones set the strips two to a row. Once the header scrolls away, the section bar sticks under the bar. A
 * wider window lays out the medium page too, in a centred readable column, once it knows it has no charts, segments or lifts to set beside
 * a pane ([ActivityDetailPage.panesCards]).
 */
@Composable
private fun ColumnPage(
    state: ActivityDetailPage,
    logbook: ActivityLogbook,
    content: ContentState<*>,
    contentPadding: PaddingValues,
    width: WindowWidth,
    underHeading: Boolean,
    carry: PageScrollCarry,
    headline: PageHeadline,
    editMembers: (() -> Unit)?,
) {
    val medium = width == WindowWidth.Medium
    val rows = cardRows(state, if (medium) 2 else 1)
    val offersData = ActivityDataTexts.offered(state.data)
    // Every item's key, in the list's order, so a section finds the item it scrolls to.
    val keys = pageKeys(state, rows, offersData)
    // Started where the paned page was, when the window has just narrowed past 840dp.
    val listState = rememberSaveable(saver = LazyListState.Saver) { carry.intoColumn(keys) }
    carry.column(listState, keys)
    val tops = remember { CardTops() }
    val title = remember { TitlePlace() }
    val coveredTop = with(LocalDensity.current) { contentPadding.calculateTopPadding().roundToPx() }
    val gone = rememberHeadlineGone(listState, 0, title.bottom, coveredTop)
    val headerGone = rememberHeadlineGone(listState, 0, title.foot, coveredTop)
    SideEffect { headline.follow(gone, headerGone) }
    val scope = rememberCoroutineScope()
    val reduced = reducesMotion()
    val jumpInset = jumpInset()
    val onJump = { key: String ->
        keys.indexOf(key).takeIf { it >= 0 }?.let { scope.launch { listState.bringToTop(it, jumpInset, reduced = reduced) } }
        Unit
    }
    // A card's section scrolls to its place in the cards' item.
    val positionOf = { jump: PageJump ->
        val card = jump.card
        if (card == null) keys.indexOf(jump.key).takeIf { it >= 0 }?.let { JumpPosition(it, if (it == 0) 0 else jumpInset) }
        else tops.of(jump.key)?.let { JumpPosition(keys.indexOf(CARDS_KEY), it) }
    }
    val jumper = rememberSectionJump(state, listState, keys.indexOf(CARDS_KEY), positionOf)
    val openPicture = { jump: PageJump ->
        scope.launch { jumper.open(jump) }
        Unit
    }
    val footer = showsWebFooter()
    Box(Modifier.fillMaxSize()) {
        ReadableList(
            listState,
            Modifier.fillMaxSize(),
            contentPadding,
            minSidePadding = webChromeMargin(compact = !underHeading),
            max = if (underHeading) WebChromeMaxWidth else ReadableMaxWidth,
        ) { listPadding ->
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                // On the web the site footer closes the page, so no gap under it (ui/web-shell).
                contentPadding = listPadding + PaddingValues(bottom = if (footer) 0.dp else CARD_PADDING),
            ) {
                item(key = PageJump.OVERVIEW) {
                    val direction = LocalLayoutDirection.current
                    val start = listPadding.calculateStartPadding(direction)
                    val end = listPadding.calculateEndPadding(direction)
                    Column(title.item) {
                        ActivityHeader(
                            state,
                            logbook,
                            HeaderLayout(beside = medium, start, end, titled = !headingHoldsTitle()),
                            onJump,
                            openPicture,
                            Modifier.outdent(start, end).then(title.header),
                            onTitleLayout = title::placed,
                        )
                        UnderHeader(state, content)
                    }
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
            headerGone.value,
            positionOf,
            Modifier.align(Alignment.TopCenter).padding(top = contentPadding.calculateTopPadding()),
        )
    }
}

/**
 * From 840dp: the header across the page, then the cards, their strips two to a row once they have room, beside a trailing column of the
 * owner's lines about the recording, the likes and comments, Together with, training load and the All data row (or All data itself, once
 * opened there). The header scrolls away with the page, and the two columns then scroll on their own, so the trailing one stays in view.
 * Only while it has cards or may still get them ([ActivityDetailPage.panesCards]).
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
    val sideKeys = sideKeys(state, offersData)
    val cardsKeys = cardsKeys(state)
    // Started where the column was, when the window has just widened past 840dp.
    val sideState = rememberSaveable(saver = LazyListState.Saver) { carry.intoSide(sideKeys, cardsKeys) }
    val cardsState = rememberSaveable(saver = LazyListState.Saver) { carry.intoCards(cardsKeys) }
    val page = rememberPanesScroll()
    val startsPastHeader = remember { carry.pastHeader }
    LaunchedEffect(page) {
        if (!startsPastHeader) return@LaunchedEffect
        page.state.scrollTo(snapshotFlow { page.headHeight }.first { it > 0 })
    }
    carry.paned(sideState, sideKeys, cardsState, cardsKeys, page)
    val title = remember { TitlePlace() }
    val titleGone = remember(page) { computedStateOf { title.bottom?.let { page.state.value >= it } ?: false } }
    val headerGone = remember(page) { computedStateOf { page.pastHead } }
    SideEffect { headline.follow(titleGone, headerGone) }
    val scope = rememberCoroutineScope()
    val reduced = reducesMotion()
    val passHeader = {
        scope.launch { if (reduced) page.state.scrollTo(page.headHeight) else page.state.animateScrollTo(page.headHeight) }
        Unit
    }
    val jumpInset = jumpInset()
    val onJump = { key: String ->
        val inCards = cardsKeys.indexOf(key)
        val inSide = sideKeys.indexOf(key)
        when {
            inCards >= 0 -> scope.launch { cardsState.bringToTop(inCards, jumpInset, reduced = reduced) }
            inSide >= 0 -> scope.launch { sideState.bringToTop(inSide, jumpInset, reduced = reduced) }
        }
        passHeader()
    }
    val tops = remember { CardTops() }
    val jumper =
        rememberSectionJump(state, cardsState, cardsKeys.indexOf(CARDS_KEY)) { jump ->
            if (jump.card == null) cardsKeys.indexOf(jump.key).takeIf { it >= 0 }?.let { JumpPosition(it) }
            else tops.of(jump.key)?.let { JumpPosition(cardsKeys.indexOf(CARDS_KEY), it) }
        }
    val openPicture = { jump: PageJump ->
        scope.launch { jumper.open(jump) }
        passHeader()
    }
    // On the web the site footer follows both columns, full width, once the page ends (ui/web-shell).
    // All data replaces the column's list while open, so the footer waits on it instead; keyed on where it opened, so a second
    // Show all starts there afresh.
    val dataState = key(state.allData) { rememberLazyListState() }
    val sideList = if (state.allData != null) dataState else sideState
    val foot = PaddingValues(bottom = contentPadding.calculateBottomPadding())
    val padding = foot + PaddingValues(start = CARD_PADDING, end = CARD_PADDING, bottom = CARD_PADDING)
    PanesThenFooter(
        persistentListOf(sideList, cardsState),
        Modifier.padding(top = contentPadding.calculateTopPadding()),
        page,
        head = {
            BoxWithConstraints(title.item) {
                // The words on the columns' own edges.
                val span = readableSpan(maxWidth, contentAlignment(), SidePaneWidth + CardsMaxWidth, inset = CARD_PADDING)
                val end = maxWidth - span.start - span.width + CARD_PADDING
                val layout = HeaderLayout(beside = true, span.start + CARD_PADDING, end, titled = !headingHoldsTitle())
                Column {
                    ActivityHeader(state, logbook, layout, onJump, openPicture, title.header, onTitleLayout = title::placed)
                    UnderHeader(state, content, Modifier.padding(start = layout.start, end = layout.end))
                }
            }
        },
    ) { panes ->
        // Under the web shell's heading and inside its row (ui/web-shell); elsewhere centred.
        Row(panes.readableWidth(SidePaneWidth + CardsMaxWidth, inset = CARD_PADDING)) {
            BoxWithConstraints(Modifier.weight(1f, fill = false).widthIn(max = CardsMaxWidth).fillMaxHeight()) {
                val columns = if (maxWidth >= TwoUpCardsMinWidth) 2 else 1
                val rows = cardRows(state, columns)
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = cardsState,
                    contentPadding = padding,
                ) {
                    // Always the first item, empty until the charts load: a list keeps its first item where it is when items arrive
                    // above it, so the segments would otherwise stay at the top and push the cards above the fold.
                    item(key = CARDS_KEY) { CardGrid(state, rows, inPane = true, tops, top = PANES_TOP) }
                    segments(state)
                    sitesReached(state)
                    lifts(state)
                    tracks(state)
                }
                AppVerticalScrollbar(cardsState, Modifier.align(Alignment.CenterEnd).padding(foot).fillMaxHeight())
            }
            Box(Modifier.width(SidePaneWidth).fillMaxHeight()) {
                val allData = state.allData
                if (allData != null) {
                    key(allData) {
                        ActivityDataList(
                            state.data,
                            dataState,
                            padding + PaddingValues(top = PANES_TOP),
                            onOpenGear = { state.eventSink(ActivityDetailEvent.OpenGear(it)) },
                            before = { PaneDataHeader(state) },
                        )
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = sideState,
                        contentPadding = padding,
                    ) {
                        afterPanel(state, editMembers)
                        if (offersData) item(key = PageJump.ALL_DATA) { AllDataRow(state, inPane = true) }
                    }
                }
                AppVerticalScrollbar(sideList, Modifier.align(Alignment.CenterEnd).padding(foot).fillMaxHeight())
            }
        }
    }
}

/** How far into a section's item a jump to it goes, in pixels: past most of the gap over its heading. */
@Composable @ReadOnlyComposable internal fun jumpInset(): Int = with(LocalDensity.current) { (PageRhythm.SectionGap - 12.dp).roundToPx() }

/**
 * What stands right under the header, with it so an idle one leaves no gap: a spinner while the page reloads, or why the last reload failed
 * with Retry, and why the activity is labelled.
 */
@Composable
private fun UnderHeader(state: ActivityDetailPage, content: ContentState<*>, modifier: Modifier = Modifier) {
    val activity = state.activity
    Column(modifier) {
        RefreshStatus(content, UiError.Kind.LoadActivity, onRetry = { state.eventSink(ActivityDetailEvent.Retry) })
        ModerationNotice(
            remember(activity, state.isOwn) { ModerationDecision.of(activity.labels, activity.author.labels, state.isOwn) },
            state.isOwn,
            Modifier.padding(top = 12.dp),
            warn = ModerationDecision.warnOf(activity.labels, activity.author.labels),
        )
    }
}

/** From the header to the first card and the likes beside it, whose own rows add the rest. */
private val PANES_TOP = 8.dp

/**
 * The owner's lines about the recording, right after the header: the other recordings or the activity it's one of, the members or the
 * combined activity it's in, the combine suggestion, and what an action reported.
 */
@Composable
internal fun ManageLines(state: ActivityDetailPage, editMembers: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Recordings(state.activity, onOpen = { state.eventSink(ActivityDetailEvent.OpenActivity(it)) })
        Members(state.activity, onOpen = { state.eventSink(ActivityDetailEvent.OpenActivity(it)) }, onEdit = editMembers)
        state.combineSuggestion?.takeIf { !it.asPrompt }?.let { CombineSuggestionBanner(it, state.eventSink) }
        StillPostedNotice(state.manage, state.eventSink)
        state.manage?.error?.let { ErrorText(it) }
        state.routeError?.let { ErrorText(it) }
        ActivityPageTexts.notices(state).forEach { Text(it.string(), style = MaterialTheme.typography.bodySmall) }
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
 * Everything social about the activity in one group: its action row (Like on someone else's, with its count, and comments), who liked it
 * once shown and why a like couldn't be given, then its comments in brief (feed/comments), which open the Comments screen.
 */
@Composable
private fun Social(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    AppGroup(modifier, top = SOCIAL_TOP, inset = 0.dp) {
        Actions(state)
        state.likeError?.let { ErrorText(it) }
        state.blockError?.let { ErrorText(it) }
        state.likesList?.let { list -> LikersList(list, { state.eventSink(ActivityDetailEvent.OpenProfile(it)) }) }
        CommentsPreviewBlock(state.comments)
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
        flush = true,
    )
}

/** Over the likes and comments, whose action row's touch height adds the rest. */
private val SOCIAL_TOP = 8.dp

/** The owner's lines about the recording, after the header. */
internal const val MANAGE_KEY = "manage"

/**
 * What the bar shows of the page: its title once the header's own has scrolled away, and the header's violet while the header is under it
 * (feed/activity-page-layout). The page in view says, by its scroll; before it has loaded the bar is the header's already.
 */
@Stable
internal class PageHeadline {
    private var titleGone: State<Boolean>? by mutableStateOf(null)
    private var headerGone: State<Boolean>? by mutableStateOf(null)

    val gone: Boolean
        get() = titleGone?.value ?: false

    val header: PageHeader
        get() = if (headerGone?.value == true) PageHeader.Gone else PageHeader.UnderBar

    fun follow(title: State<Boolean>, header: State<Boolean>) {
        titleGone = title
        headerGone = header
    }
}

/** Where the header's title ends in the page's first item, and the header itself: [item] marks the item's root, [header] the header. */
@Stable
internal class TitlePlace {
    private var root: LayoutCoordinates? = null

    /** Pixels from the item's top to the title's bottom; null until laid out. */
    var bottom: Int? by mutableStateOf(null)
        private set

    /** Pixels from the item's top, which is the header's, to its foot. */
    var foot: Int? by mutableStateOf(null)
        private set

    val item: Modifier = Modifier.onPlaced { root = it }

    val header: Modifier = Modifier.onSizeChanged { foot = it.height }

    fun placed(title: LayoutCoordinates) {
        val item = root?.takeIf { it.isAttached } ?: return
        bottom = (item.localPositionOf(title, Offset.Zero).y + title.size.height).roundToInt()
    }
}
