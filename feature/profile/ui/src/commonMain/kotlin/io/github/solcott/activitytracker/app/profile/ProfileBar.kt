package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import io.github.solcott.activitytracker.app.posts.QuoteSheetHost
import io.github.solcott.activitytracker.app.report.BlockConfirmDialog
import io.github.solcott.activitytracker.app.report.ReportingHost
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.PageHeadline
import io.github.solcott.activitytracker.app.ui.ShareLinkAction
import io.github.solcott.activitytracker.app.ui.TitlePlace
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.OverPhoto
import io.github.solcott.activitytracker.app.ui.adaptive.PageHeader
import io.github.solcott.activitytracker.app.ui.adaptive.TabSky
import io.github.solcott.activitytracker.app.ui.adaptive.rememberHeadlineGone
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.ui.skyWeekOf
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_report
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The page's bar. Over a portrait it is clear until the portrait's name reaches it, then holds the name ([headline]; null on a page without
 * a portrait); beside a pane only desktop and web wait, and on the web no heading is drawn over one.
 */
@Composable
@Suppress("LongParameterList") // What the page knows that the bar shows by.
internal fun ProfileTopBar(
    state: ProfileState,
    scrollBehavior: TopAppBarScrollBehavior,
    headline: PageHeadline?,
    paned: Boolean,
    inSky: Boolean,
    nameShown: Boolean,
) {
    val profile = state.profile
    val onWeb = LocalWebChrome.current != null
    val desktop = LocalDesktopChrome.current != null
    val webPortrait = headline != null && onWeb
    // The web draws no heading over a portrait: the site's bar stays, and the portrait starts under it. Desktop's toolbar stands over the
    // page rather than over the portrait, so it takes the dusk and never clears.
    val header =
        when {
            headline == null -> PageHeader.None
            onWeb -> PageHeader.UnderBar
            paned -> PageHeader.None
            desktop && headline.header == PageHeader.UnderPhoto -> PageHeader.UnderBar
            else -> headline.header
        }
    AppTopBar(
        title = ProfileTexts.title(profile).string(),
        onBack = { state.eventSink(ProfileEvent.Back) },
        scrollBehavior = scrollBehavior,
        titleShown =
            when {
                headline == null -> !nameShown
                paned && !desktop && !onWeb -> true
                else -> headline.gone
            },
        header = header,
        ground = shellColors().dusk.takeIf { webPortrait },
        // The athlete's own weeks in the web sky (ui/web-shell): the state carries a week only on their own profile.
        skyWeek = skyWeekOf(state.week, expects = state.isSelf),
        tabSky = if (headline == null) TabSky(mark = if (inSky && profile != null) ({ ProfileMark(state, profile) }) else null) else null,
        actions = {
            if (!webPortrait) {
                ProfileBarActions(state, overPhoto = header == PageHeader.UnderPhoto)
            }
        },
    )
}

/** Tells [headline] where [list]'s portrait is: the bar is clear over it until the portrait's name reaches it, then takes the name. */
@Composable
internal fun FollowPortrait(headline: PageHeadline, list: LazyListState, title: TitlePlace, coveredTop: Dp) {
    val covered = with(LocalDensity.current) { coveredTop.roundToPx() }
    val named = rememberHeadlineGone(list, 0, title.top, covered)
    val gone = rememberHeadlineGone(list, 0, title.foot?.minus(covered), covered)
    val clear = remember(named) { derivedStateOf { !named.value } }
    SideEffect { headline.follow(named, gone, clear) }
}

/** On the web, which draws no bar over a portrait, the portrait keeps the page's actions. */
internal fun portraitActions(state: ProfileState, onWeb: Boolean): (@Composable RowScope.() -> Unit)? =
    if (onWeb) ({ ProfileBarActions(state, overPhoto = true) }) else null

/**
 * The top bar's actions: Share on every profile (ui/share-link), then Find athletes and Settings on the athlete's own, the block and mute
 * menu on anyone else's, and nothing more on a profile shared with someone who isn't signed in.
 */
@Composable
private fun ProfileBarActions(state: ProfileState, overPhoto: Boolean = false) {
    val profile = state.profile
    val container = if (overPhoto) OverPhoto else Color.Unspecified
    ShareLinkAction(state.shareLink, container = container)
    if (!state.offersMoreMenu) return
    if (state.isSelf) {
        AppIconButton(
            AppIcon.FindPeople,
            ProfileTexts.findAthletes.string(),
            { state.eventSink(ProfileEvent.OpenFindAthletes) },
            container = container,
        )
        AppIconButton(
            AppIcon.Settings,
            ProfileTexts.settings.string(),
            { state.eventSink(ProfileEvent.OpenSettings) },
            container = container,
        )
    } else if (profile != null) {
        val name = ProfileTexts.name(profile).string()
        val reporting = state.reporting
        BlockMuteMenu(
            name = name,
            blocking = state.blocking,
            offersBlock = state.offersBlock,
            muting = state.muting,
            eventSink = state.eventSink,
            container = container,
            // Kept on a profile the viewer blocks, which has nothing else to report from.
            onReport = state.reportEvent(name)?.let { open -> { reporting.eventSink(open) } },
        )
    }
}

/**
 * The report and quote sheets of someone else's profile. They hang on the page rather than on its actions: on the web those stand on the
 * portrait, which scrolls away while the posts that open these are still on screen.
 */
@Composable
internal fun ProfileSheets(state: ProfileState) {
    if (!state.offersMoreMenu || state.isSelf || state.profile == null) return
    ReportingHost(state.reporting)
    QuoteSheetHost(state.quote)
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
    container: Color = Color.Unspecified,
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
    AppMoreMenu(ProfileTexts.more.string(), items, modifier, container = container)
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
