package io.github.solcott.activitytracker.app.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.HeaderAndContentPanes
import io.github.solcott.activitytracker.app.ui.HiddenCard
import io.github.solcott.activitytracker.app.ui.PageHeadline
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.TitlePlace
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalIsNavRoot
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone
import io.github.solcott.activitytracker.app.ui.adaptive.showsTabSky
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.vouchedOrganizations
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.isLoading
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(ProfileScreen::class, SessionScope::class)
@Composable
fun ProfileUi(state: ProfileState, modifier: Modifier = Modifier) {
    val profile = state.profile
    // The You tab's photo stands on its sky's edge over the one column (ui/phone-sky); beside the paned header it stays with the name.
    var paned by remember { mutableStateOf(false) }
    val inSky = showsTabSky() && !paned
    // Everywhere but the You tab the athlete's photo heads the page (profile/profile-page).
    val portrait = profile != null && !(state.isSelf && LocalIsNavRoot.current)
    val headline = remember { PageHeadline() }
    // A portrait is never under the tab sky, though someone signed out opens it as a tab's first page.
    val scrollBehavior = rememberAppTopBarScrollBehavior(tabSky = !portrait)
    val desktop = LocalDesktopChrome.current != null
    // On desktop the header beside or under it names the athlete, so the toolbar takes the name only once the header's has gone.
    var nameGone by remember { mutableStateOf(false) }
    val nameShown = desktop && profile != null && !nameGone
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = { ProfileTopBar(state, scrollBehavior, headline.takeIf { portrait }, paned, inSky, nameShown) },
    ) { padding ->
        val retry = { state.eventSink(ProfileEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, retry, contentPadding = padding) {
            WithWindowWidth(Modifier.fillMaxSize()) { width ->
                val wide = width == WindowWidth.Expanded
                SideEffect { paned = wide }
                ProfileLayouts(state, wide, padding, retry, headline.takeIf { portrait }, onNameGoneChange = { nameGone = it })
            }
        }
    }
    ProfileSheets(state)
}

/**
 * The one column or the paned layout, moving between them when the window crosses 840dp ([ProfileLayoutMotion]): the lists' states live
 * here so both layouts can be on screen during the change, and the reading position carries across ([ScrollCarry]).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun ProfileLayouts(
    state: ProfileState,
    paned: Boolean,
    contentPadding: PaddingValues,
    retry: () -> Unit,
    /** Told what the bar shows of a portrait; null on a page without one. */
    headline: PageHeadline?,
    onNameGoneChange: (Boolean) -> Unit,
) {
    val lists = remember { ProfileListPositions() }
    val sizes = remember { LayoutSizes() }
    val enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec())
    val exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
    // Under reduced motion the two layouts only cross-fade: nothing glides between them.
    val reduced = reducesMotion()
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = paned,
            modifier = Modifier.fillMaxSize(),
            // No size transform: the window has already changed size, so both layouts lay out at the new size at once.
            transitionSpec = { (enter togetherWith exit).using(null) },
            label = "profileLayout",
        ) { isPaned ->
            // Elements glide only as the column gives way to the panes. Coming back, the column's lazy list re-targets its items every
            // frame while it lays out against the panes it replaces, so that change is a crossfade: the column joins the shared motion
            // only while it's the layout leaving.
            val leaving = transition.targetState == EnterExitState.PostExit
            val motion = if ((isPaned || leaving) && !reduced) ProfileLayoutMotion(this@SharedTransitionLayout, this) else null
            // Each layout gets list states of its own, started where the other layout's list was, so no state carries a list it no longer
            // lays out into the change.
            Box(with(sizes) { Modifier.holdingLastSize(isPaned, this@AnimatedContent) }) {
                if (isPaned) {
                    val pane = rememberLazyListState()
                    val paneList = rememberSaveable(saver = LazyListState.Saver) { lists.intoPane() }
                    lists.paneList = paneList
                    if (headline == null) ReportNameGone(pane, onNameGoneChange)
                    PanedProfile(state, contentPadding, retry, headline, pane, paneList, motion)
                } else {
                    val column = rememberSaveable(saver = LazyListState.Saver) { lists.intoColumn() }
                    lists.column = column
                    if (headline == null) ReportNameGone(column, onNameGoneChange)
                    ColumnProfile(state, contentPadding, retry, headline, column, motion)
                }
            }
        }
    }
}

/** Under 840dp: one list, the header (identity, sports, counts, actions, About) over the Activities and Posts choice and its list. */
@Composable
private fun ColumnProfile(
    state: ProfileState,
    contentPadding: PaddingValues,
    retry: () -> Unit,
    headline: PageHeadline?,
    listState: LazyListState,
    motion: ProfileLayoutMotion?,
) {
    LoadMoreOfTab(listState, state)
    val footer = showsWebFooter()
    val inSky = showsTabSky()
    val onWeb = LocalWebChrome.current != null
    val title = remember { TitlePlace() }
    val coveredTop = contentPadding.calculateTopPadding()
    val largeText = LocalDensity.current.fontScale >= LARGE_TEXT
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = ProfilePortrait.layout(maxWidth.value.toDouble(), maxHeight.value.toDouble(), largeText)
        // A window a pane would fit in, but not this page, takes the band.
        val form = if (layout.form == PortraitForm.Pane) PortraitForm.Band else layout.form
        val side = if (layout.form == PortraitForm.Pane) MEDIUM_BAND_SIDE else layout.side.dp
        if (headline != null) FollowPortrait(headline, listState, title, coveredTop)
        ReadableList(listState, Modifier.fillMaxSize(), contentPadding) { listPadding ->
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                // A portrait starts at the page's top. On the web the site footer closes the page, so no gap under it (ui/web-shell).
                contentPadding =
                    listPadding + PaddingValues(top = if (headline == null) 16.dp else 0.dp, bottom = if (footer) 0.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(LIST_SPACING),
            ) {
                item(key = HEADER_KEY) {
                    val modifier = motion.modifierFor(MotionKeys.HEADER, above = true)
                    if (headline == null) {
                        ProfileHeader(state, retry, modifier, photoInSky = inSky)
                    } else {
                        val direction = LocalLayoutDirection.current
                        val start = listPadding.calculateStartPadding(direction)
                        val end = listPadding.calculateEndPadding(direction)
                        Column(modifier.then(title.item), verticalArrangement = Arrangement.spacedBy(LIST_SPACING)) {
                            val full = form == PortraitForm.Full
                            ProfilePortraitHeader(
                                state,
                                PortraitPlace(
                                    form,
                                    side,
                                    // The words on the page's own edges; a phone's run from the window's.
                                    start = if (full) 0.dp else start,
                                    end = if (full) 0.dp else end,
                                    coveredTop = coveredTop,
                                ),
                                title,
                                Modifier.outdent(start, end).then(title.header),
                                actions = portraitActions(state, onWeb),
                            )
                            ProfileHeader(state, retry, portrait = true)
                        }
                    }
                }
                profileLists(state, retry, motion)
                if (footer) webFooterItem(listState, 4.dp, listPadding)
            }
        }
    }
}

/**
 * From 840dp: the header in a 400dp pane of its own, scrolling on its own so it stays in view, beside the Activities and Posts choice and
 * its list, as the activity page lays out its pane.
 */
@Composable
@Suppress("LongParameterList") // The page, its two lists' states, and what moves between layouts.
private fun PanedProfile(
    state: ProfileState,
    contentPadding: PaddingValues,
    retry: () -> Unit,
    headline: PageHeadline?,
    paneState: LazyListState,
    listState: LazyListState,
    motion: ProfileLayoutMotion?,
) {
    LoadMoreOfTab(listState, state)
    val padding = contentPadding + PaddingValues(16.dp)
    val onWeb = LocalWebChrome.current != null
    val title = remember { TitlePlace() }
    if (headline != null) {
        val named = rememberHeadlineGone(paneState, 0, title.bottom, 0)
        SideEffect { headline.follow(named, named) }
    }
    HeaderAndContentPanes(paneState, listState, LIST_MAX_WIDTH) {
        Box(Modifier.width(SidePaneWidth).fillMaxHeight()) {
            LazyColumn(Modifier.fillMaxSize(), state = paneState, contentPadding = padding) {
                item(key = HEADER_KEY) {
                    Column(
                        motion.modifierFor(MotionKeys.HEADER, above = true).then(title.item),
                        verticalArrangement = Arrangement.spacedBy(LIST_SPACING),
                    ) {
                        if (headline != null) {
                            ProfilePortraitHeader(
                                state,
                                PortraitPlace(PortraitForm.Pane, SidePaneWidth),
                                title,
                                actions = portraitActions(state, onWeb),
                            )
                        }
                        ProfileHeader(state, retry, portrait = headline != null)
                    }
                }
            }
            AppVerticalScrollbar(paneState, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
        }
        Box(Modifier.weight(1f, fill = false).widthIn(max = LIST_MAX_WIDTH).fillMaxHeight()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(LIST_SPACING),
            ) {
                profileLists(state, retry, motion)
            }
            AppVerticalScrollbar(listState, Modifier.align(Alignment.CenterEnd).padding(contentPadding).fillMaxHeight())
        }
    }
}

/**
 * The page's tabs ([ProfileState.tabs]: an athlete's Activities and Posts, an organization's Updates and Posts, a brand's Posts alone with
 * no tab row) and the chosen list, none while the viewer blocks the account.
 */
private fun LazyListScope.profileLists(state: ProfileState, retry: () -> Unit, motion: ProfileLayoutMotion?) {
    val tabs = state.tabs
    // A single tab (a brand's Posts) draws no tab row: its list sits directly under the header.
    if (state.showsActivities && state.showsTabRow) {
        item(key = TABS_KEY) {
            AppTabs(
                labels = tabs.map { it.label.string() }.toImmutableList(),
                selected = tabs.indexOfFirst { it.tab == state.shownTab },
                onSelect = { state.eventSink(ProfileEvent.SelectTab(tabs[it].tab)) },
                // The list pads its items; the tabs' line runs to its edges and their first name stays on the gutter.
                modifier =
                    Modifier.closeUp(LIST_SPACING).then(motion.modifierFor(MotionKeys.TABS)).fillMaxWidth().outdent(PageRhythm.Gutter),
            )
        }
    }
    when (state.shownTab) {
        ProfileTab.Activities -> activitiesSection(state, retry, motion)
        ProfileTab.Posts -> postsSection(state, motion)
        ProfileTab.Updates -> updatesSection(state)
        ProfileTab.Members ->
            vouchedOrganizations(
                state.members,
                top = if (state.underTabs) PageRhythm.UnderTabs else 8.dp,
                onOpen = { did, isClub -> state.eventSink(ProfileEvent.OpenOrganization(did, isClub)) },
                onRetry = { state.eventSink(ProfileEvent.RetryMembers) },
            )
        ProfileTab.Races -> racesSection(state)
    }
}

/**
 * The athlete's activities, loaded on their own below the header: none while the viewer blocks them, and behind a warning when they're
 * hidden and reached by URI only.
 */
private fun LazyListScope.activitiesSection(state: ProfileState, retry: () -> Unit, motion: ProfileLayoutMotion?) {
    if (state.activitiesHidden) {
        // Reached by URI only: the athlete is left out of lists, so their activities wait behind a warning.
        item(key = HIDDEN_KEY) {
            HiddenCard(onShow = { state.revealed.eventSink(state.hiddenKey) }, Modifier.padding(top = state.topOf(0.dp)))
        }
    } else if (state.showsActivities) {
        // Only when it says something: an empty item would still take the list's spacing.
        val status = state.activities.isLoading || state.activities.errorOrNull != null
        if (status) {
            item(key = ACTIVITIES_STATUS_KEY) {
                RefreshStatus(state.activities, UiError.Kind.LoadActivities, retry, Modifier.padding(top = state.topOf(0.dp)))
            }
        }
        // Workouts other apps shared lead the athlete's own list with one way to bring them all in (feed/formy-adoption).
        if (state.offersBringInAll) {
            item(key = BRING_IN_ALL_KEY) {
                AppBanner(
                    AppBannerTone.Info,
                    Modifier.padding(top = if (status) 0.dp else state.topOf(0.dp)),
                    action = {
                        AppTextButton(onClick = { state.eventSink(ProfileEvent.BringInAll) }) {
                            Text(ProfileTexts.bringInAllAction.string())
                        }
                    },
                ) {
                    Text(ProfileTexts.bringInAll(state.sharedToBringIn).string())
                }
            }
        }
        val onEvent = { event: ActivityListEvent -> state.eventSink(ProfileEvent.Activity(event)) }
        itemsIndexed(state.activities.data, key = { _, item -> item.uri.value }, contentType = { _, _ -> "activity" }) { i, activity ->
            ActivityListCard(
                activity,
                state.viewerDid,
                authorClickable = false,
                state.revealed,
                onEvent,
                Modifier.padding(top = if (i == 0 && !status && !state.offersBringInAll) state.topOf(CARD_SPACE) else 0.dp)
                    .then(motion.modifierFor(MotionKeys.activity(activity.uri.value))),
                divider = i > 0,
            )
        }
        if (state.activitiesEmpty) {
            item(key = NO_ACTIVITIES_KEY) {
                Text(
                    ProfileTexts.activitiesEmpty.string(),
                    Modifier.padding(top = state.topOf(0.dp)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The athlete's posts the viewer may see (feed/posts), paged, below the header; none while the viewer blocks them. */
private fun LazyListScope.postsSection(state: ProfileState, motion: ProfileLayoutMotion?) {
    if (state.blocking) return
    val retry = { state.eventSink(ProfileEvent.RetryPosts) }
    pagedRefreshStatus(state.posts, UiError.Kind.LoadPosts, retry)
    itemsIndexed(state.posts.items, key = { _, item -> "post:${item.uri.value}" }, contentType = { _, _ -> "post" }) { i, post ->
        PostCard(
            post,
            state.viewerDid,
            state.reporting.available,
            onEvent = { state.eventSink(ProfileEvent.Post(it)) },
            modifier =
                Modifier.padding(top = if (i == 0) postTop(state) else 0.dp).then(motion.modifierFor(MotionKeys.post(post.uri.value))),
            divider = i > 0,
        )
    }
    pagedFooter(state.posts, UiError.Kind.LoadPosts, retry) {
        Text(
            ProfileTexts.postsEmpty.string(),
            Modifier.padding(top = state.topOf(0.dp)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The athlete's own entries, the Bluesky note, Unblock, or the follow button, as [ProfileState.actions] says. */
@Composable
internal fun ProfileActionsRow(state: ProfileState) {
    when (state.actions) {
        ProfileActions.Own -> {
            // Edit profile leads as a button; the rest open lists of their own, so they're rows.
            val entries = ProfileTexts.ownEntries(state)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                entries.firstOrNull()?.let { edit ->
                    AppSecondaryButton(onClick = { state.eventSink(edit.event) }, Modifier.fillMaxWidth()) { Text(edit.label.string()) }
                }
                val rest = entries.drop(1)
                if (rest.isNotEmpty()) {
                    AppRowGroup(rest, top = 0.dp, inset = 0.dp) { _, entry ->
                        AppListRow(
                            entry.label.string(),
                            onClick = { state.eventSink(entry.event) },
                            placement = HighlightPlacement.Row,
                        ) {
                            PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        ProfileActions.BlockedOnBluesky -> {
            Text(
                ProfileTexts.blockedOnBluesky.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ProfileActions.Unblock -> {
            // A blocked athlete's follows don't count: Unblock is the one thing to do here.
            AppSecondaryButton(onClick = { state.eventSink(ProfileEvent.ToggleBlock) }, Modifier.fillMaxWidth()) {
                Text(ProfileTexts.block(blocking = true).string())
            }
        }

        ProfileActions.Follow -> {
            FollowButton(
                label = state.followLabel,
                primary = state.followPrimary,
                pending = state.followPending,
                onClick = { state.eventSink(ProfileEvent.ToggleFollow) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Follow, Following or Requested ([label]; a tap on Requested cancels it), filled when [primary]. While [pending] it's disabled and shows a
 * spinner, so a second tap can't follow twice.
 */
@Composable
private fun FollowButton(label: FollowLabel, primary: Boolean, pending: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val content: @Composable RowScope.() -> Unit = {
        if (pending) {
            AppProgressIndicator(small = true)
            Spacer(Modifier.width(8.dp))
        }
        Text(ProfileTexts.follow(label).string())
    }
    if (primary) {
        AppButton(onClick, modifier, enabled = !pending, content = content)
    } else {
        AppSecondaryButton(onClick, modifier, enabled = !pending, content = content)
    }
}

private const val HIDDEN_KEY = "hidden"
private const val HEADER_KEY = "header"
private const val ACTIVITIES_STATUS_KEY = "activitiesStatus"
private const val TABS_KEY = "tabs"
private const val NO_ACTIVITIES_KEY = "noActivities"
private const val BRING_IN_ALL_KEY = "bringInAll"

private val LIST_MAX_WIDTH = 720.dp

private val MEDIUM_BAND_SIDE = 160.dp

/** The text scale from which a portrait's band keeps the small photo, leaving the words their room. */
private const val LARGE_TEXT = 1.3f
