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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.QuoteSheetHost
import io.github.solcott.activitytracker.app.report.BlockConfirmDialog
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.HeaderAndContentPanes
import io.github.solcott.activitytracker.app.ui.HiddenCard
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTabs
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.TabSky
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.showsTabSky
import io.github.solcott.activitytracker.app.ui.adaptive.showsWebFooter
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.app.ui.skyWeekOf
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.vouchedOrganizations
import io.github.solcott.activitytracker.app.ui.webFooterItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_report
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.isLoading
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(ProfileScreen::class, SessionScope::class)
@Composable
fun ProfileUi(state: ProfileState, modifier: Modifier = Modifier) {
    val profile = state.profile
    val scrollBehavior = rememberAppTopBarScrollBehavior(tabSky = true)
    // The You tab's photo stands on its sky's edge over the one column (ui/phone-sky); beside the paned header it stays with the name.
    var paned by remember { mutableStateOf(false) }
    val inSky = showsTabSky() && !paned
    // On desktop the header beside or under it names the athlete, so the toolbar takes the name only once the header's has gone.
    var nameGone by remember { mutableStateOf(false) }
    val nameShown = LocalDesktopChrome.current != null && profile != null && !nameGone
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = ProfileTexts.title(profile).string(),
                onBack = { state.eventSink(ProfileEvent.Back) },
                scrollBehavior = scrollBehavior,
                titleShown = !nameShown,
                // The athlete's own weeks in the web sky (ui/web-shell): the state carries a week only on their own profile.
                skyWeek = skyWeekOf(state.week, expects = state.isSelf),
                tabSky = TabSky(mark = if (inSky && profile != null) ({ ProfileMark(state, profile) }) else null),
                actions = { ProfileBarActions(state) },
            )
        },
    ) { padding ->
        val retry = { state.eventSink(ProfileEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, retry, contentPadding = padding) {
            WithWindowWidth(Modifier.fillMaxSize()) { width ->
                val wide = width == WindowWidth.Expanded
                SideEffect { paned = wide }
                ProfileLayouts(state, wide, padding, retry, onNameGoneChange = { nameGone = it })
            }
        }
    }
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
                    ReportNameGone(pane, onNameGoneChange)
                    PanedProfile(state, contentPadding, retry, pane, paneList, motion)
                } else {
                    val column = rememberSaveable(saver = LazyListState.Saver) { lists.intoColumn() }
                    lists.column = column
                    ReportNameGone(column, onNameGoneChange)
                    ColumnProfile(state, contentPadding, retry, column, motion)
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
    listState: LazyListState,
    motion: ProfileLayoutMotion?,
) {
    LoadMoreOfTab(listState, state)
    val footer = showsWebFooter()
    val inSky = showsTabSky()
    ReadableList(listState, Modifier.fillMaxSize(), contentPadding) { listPadding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // On the web the site footer closes the page, so no gap under it (ui/web-shell).
            contentPadding = listPadding + PaddingValues(top = 16.dp, bottom = if (footer) 0.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(LIST_SPACING),
        ) {
            item(key = HEADER_KEY) { ProfileHeader(state, retry, motion.modifierFor(MotionKeys.HEADER, above = true), photoInSky = inSky) }
            profileLists(state, retry, motion)
            if (footer) webFooterItem(listState, 4.dp, listPadding)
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
    paneState: LazyListState,
    listState: LazyListState,
    motion: ProfileLayoutMotion?,
) {
    LoadMoreOfTab(listState, state)
    val padding = contentPadding + PaddingValues(16.dp)
    HeaderAndContentPanes(paneState, listState, LIST_MAX_WIDTH) {
        Box(Modifier.width(SidePaneWidth).fillMaxHeight()) {
            LazyColumn(Modifier.fillMaxSize(), state = paneState, contentPadding = padding) {
                item(key = HEADER_KEY) { ProfileHeader(state, retry, motion.modifierFor(MotionKeys.HEADER, above = true)) }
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

/**
 * The top bar's actions: Share on every profile (ui/share-link), then Find athletes and Settings on the athlete's own, the block and mute
 * menu on anyone else's, and nothing more on a profile shared with someone who isn't signed in.
 */
@Composable
private fun ProfileBarActions(state: ProfileState) {
    val profile = state.profile
    ShareLinkAction(state.shareLink)
    if (!state.offersMoreMenu) return
    if (state.isSelf) {
        AppIconButton(AppIcon.FindPeople, ProfileTexts.findAthletes.string(), { state.eventSink(ProfileEvent.OpenFindAthletes) })
        AppIconButton(AppIcon.Settings, ProfileTexts.settings.string(), { state.eventSink(ProfileEvent.OpenSettings) })
    } else if (profile != null) {
        val name = ProfileTexts.name(profile).string()
        val reporting = state.reporting
        BlockMuteMenu(
            name = name,
            blocking = state.blocking,
            offersBlock = state.offersBlock,
            muting = state.muting,
            eventSink = state.eventSink,
            // Kept on a profile the viewer blocks, which has nothing else to report from.
            onReport = state.reportEvent(name)?.let { open -> { reporting.eventSink(open) } },
        )
        ReportingHost(reporting)
        QuoteSheetHost(state.quote)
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

/**
 * The "…" menu on someone else's profile: Mute or Unmute at once, and Block (after a confirmation saying they won't be told and that Public
 * activities stay visible outside the app) or Unblock; no Block or Unblock unless [offersBlock] (a block held only on Bluesky, which only
 * Bluesky can remove, offers neither).
 */
@Composable
@Suppress("LongParameterList") // What the menu offers, and where its choices go.
private fun BlockMuteMenu(
    name: String,
    blocking: Boolean,
    offersBlock: Boolean,
    muting: Boolean,
    eventSink: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
    /** Opens the report sheet; null when Report isn't offered. */
    onReport: (() -> Unit)? = null,
) {
    var confirming by remember { mutableStateOf(false) }
    val mute = ProfileTexts.mute(muting).string()
    val block = ProfileTexts.block(blocking).string()
    val report = stringResource(Res.string.action_report)
    val items =
        remember(mute, block, report, blocking, offersBlock, onReport) {
            val muteItem = AppMenuItem(mute) { eventSink(ProfileEvent.ToggleMute) }
            val blockItem =
                AppMenuItem(block, destructive = !blocking) { if (blocking) eventSink(ProfileEvent.ToggleBlock) else confirming = true }
            val reportItem = onReport?.let { AppMenuItem(report) { it() } }
            listOfNotNull(muteItem, blockItem.takeIf { offersBlock }, reportItem).toImmutableList()
        }
    AppMoreMenu(ProfileTexts.more.string(), items, modifier)
    if (confirming) {
        BlockConfirmDialog(
            title = ProfileTexts.blockConfirmTitle(LabelText.name(name)),
            onBlock = {
                confirming = false
                eventSink(ProfileEvent.ToggleBlock)
            },
            onDismiss = { confirming = false },
        )
    }
}

private const val HIDDEN_KEY = "hidden"
private const val HEADER_KEY = "header"
private const val ACTIVITIES_STATUS_KEY = "activitiesStatus"
private const val TABS_KEY = "tabs"
private const val NO_ACTIVITIES_KEY = "noActivities"
private const val BRING_IN_ALL_KEY = "bringInAll"

private val LIST_MAX_WIDTH = 720.dp
