package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_back
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Whether this screen is the bottom of the back stack, which is a tab's root once signed in. `App` provides it per back-stack record. A
 * root's bar has no back button.
 */
val LocalIsNavRoot = compositionLocalOf { false }

/**
 * Whether this screen is the first page of a detail pane shown beside its list (Settings on a wide window), where the list stays in view.
 * Its bar has no back button.
 */
val LocalIsPaneRoot = compositionLocalOf { false }

/**
 * How a screen's [AppTopBar] follows its content's scrolling. Pass it to the bar and put its `nestedScrollConnection` on the screen (or,
 * under pull to refresh, on the list inside it). A page that gives its bar a [TabSky] says so with [tabSky].
 */
@Composable
fun rememberAppTopBarScrollBehavior(tabSky: Boolean = false): TopAppBarScrollBehavior {
    val inSky = tabSky && showsTabSky()
    // In the web shell the page's heading and ranges scroll away under the shell's bar, and come back at the top (ui/web-shell); in
    // desktop's, its large title scrolls away under the toolbar (ui/app-shell). An Android tab's sky does the same under its title
    // (ui/phone-sky).
    return if (inSky || LocalWebChrome.current != null || LocalDesktopChrome.current != null) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    } else {
        TopAppBarDefaults.pinnedScrollBehavior()
    }
}

/**
 * A screen's title bar: Material 3's top app bar.
 *
 * [onBack] shows a back button unless this is the root screen ([LocalIsNavRoot]) or a detail pane's first page ([LocalIsPaneRoot]). Put
 * [AppIconButton]s and [AppMenu]s in [actions]. With a [scrollBehavior] ([rememberAppTopBarScrollBehavior]) the bar marks content scrolled
 * under it.
 *
 * With a [titleMenu] the title is a button with a down chevron that opens it, for a screen whose title is a choice (the feed's scope).
 *
 * A page whose own headline names it (a place page's sign, ui/card-pages) passes [titleShown] false while that headline is on screen: the
 * bar then draws no title, fading it in once the headline has scrolled away, and keeps [title] as the bar's name for screen readers. A page
 * with its headline in a lazy list passes [rememberHeadlineGone]; one whose headline never scrolls away (a sign at a map sheet's head)
 * passes false. [titleIcon] leads the shown title (the activity page's sport).
 *
 * In the web shell ([LocalWebChrome]) the bar is the page's heading in the violet sky instead, over the two ranges ([SkyTopBar]); it shows
 * the title unless the page's own headline names it, and the shell's bar takes it over once the heading has scrolled away. With a [skyWeek]
 * (the feed and the athlete's own profile) the ranges are the athlete's weeks ([WeekRanges]); it's ignored outside the web shell.
 *
 * On Android the first page of a tab opens in the sky too, with a [tabSky] ([TabSkyTopBar], ui/phone-sky); it's ignored elsewhere.
 *
 * A page that opens on a violet header says where it is with [header]: while it is under the bar, the bar and the status bar are its
 * violet, and the web's sky leaves out its ranges, since the header goes on with it (feed/activity-page-layout). A header on a colour of
 * its own passes it as [ground] (a club's, clubs/club-page): the bar takes that, and the web draws no heading at all, so [actions] belong
 * in the header there.
 *
 * In desktop's shell ([LocalDesktopChrome]) the bar is only the page's large title inline ([DesktopTopBar]); the shell's toolbar holds its
 * back, its actions and, once the title has scrolled away (or the page's own headline has gone), its title.
 *
 * No page draws a back button on the web, a pane's or a full-screen form's included: Back is the browser's (ui/web-shell). On desktop and
 * web Escape runs [onBack] as the button does, and so does the browser's Back, so a page that asks before leaving (unsaved changes,
 * Record's Save step) asks then too ([BackOnEscape]).
 *
 * In a pane beside another under one heading (Settings on a wide window, [LocalPaneHeader]) the page pane's bar is a small header of its
 * own ([PaneHeader.Compact]) and the list pane's draws nothing, handing its title and back to the heading ([PaneHeader.Hidden]).
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    titleMenu: ImmutableList<AppMenuItem>? = null,
    titleShown: Boolean = true,
    titleIcon: (@Composable () -> Unit)? = null,
    skyWeek: SkyWeek? = null,
    tabSky: TabSky? = null,
    header: PageHeader = PageHeader.None,
    ground: Color? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val back = onBack?.takeUnless { LocalIsNavRoot.current || LocalIsPaneRoot.current }
    BackOnEscape(back)
    val button = back?.takeUnless { LocalUiPlatform.current == UiPlatform.Web }
    when (LocalPaneHeader.current) {
        PaneHeader.None if tabSky != null && showsTabSky() ->
            TabSkyTopBar(title, subtitle, titleMenu, scrollBehavior?.state, tabSky, actions, modifier)
        PaneHeader.None ->
            ScreenTopBar(
                title,
                button,
                subtitle,
                scrollBehavior,
                titleMenu,
                titleShown,
                titleIcon,
                skyWeek,
                header,
                ground,
                actions,
                modifier,
            )
        // The heading over the split names the list and runs its back (ui/settings-layout), handed over once this composition applies
        // rather than written while composing.
        PaneHeader.Hidden -> {
            val heading = LocalSplitHeading.current
            SideEffect {
                heading?.title = title
                heading?.back = back
            }
        }
        PaneHeader.Compact -> PaneTopBar(title, button, subtitle, scrollBehavior, titleMenu, titleShown, titleIcon, actions, modifier)
    }
}

/**
 * Escape, which Compose's desktop and web windows send to the back dispatcher, runs [back]: the page's own Back, which may ask first or
 * step back within the page, where a pop of the stack would not. The page added last wins, which is the one in front. Android keeps its
 * system Back on the gesture decoration's predictive back.
 */
@Composable
private fun BackOnEscape(back: (() -> Unit)?) {
    if (LocalUiPlatform.current == UiPlatform.Android || LocalNavigationEventDispatcherOwner.current == null) return
    val latest by rememberUpdatedState(back)
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = back != null,
        onBackCompleted = {
            latest?.invoke()
        },
    )
}

/**
 * Android's system Back within a page of several steps: goes to [onBack] (the step before) while [enabled], where a pop of the stack would
 * leave the page. Elsewhere the bar's own back hears Escape already ([BackOnEscape]).
 */
@Composable
fun StepBack(enabled: Boolean, onBack: () -> Unit) {
    if (LocalUiPlatform.current == UiPlatform.Android) BarlessBack(enabled, onBack)
}

/**
 * Back within a page that draws no bar of its own (Explore's chosen card), on every platform: Android's system Back and, on desktop and
 * web, Escape go to [onBack] while [enabled].
 */
@Composable
fun BarlessBack(enabled: Boolean, onBack: () -> Unit) {
    if (LocalNavigationEventDispatcherOwner.current == null) return
    val latest by rememberUpdatedState(onBack)
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = enabled,
        onBackCompleted = { latest() },
    )
}

/**
 * Escape goes to [onBack] while [enabled], ahead of whatever inside has the keyboard: a clicked map takes the first Escape for itself, to
 * stop panning by the arrow keys, before [BarlessBack] could hear it.
 */
fun Modifier.escapeFirst(enabled: Boolean, onBack: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    val escape = enabled && event.key == Key.Escape && event.type == KeyEventType.KeyDown
    if (escape) onBack()
    escape
}

/** A screen's own bar, on each shell's terms: the web's sky, desktop's large title, Material's top app bar. */
@Composable
private fun ScreenTopBar(
    title: String,
    back: (() -> Unit)?,
    subtitle: String?,
    scrollBehavior: TopAppBarScrollBehavior?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleShown: Boolean,
    titleIcon: (@Composable () -> Unit)?,
    skyWeek: SkyWeek?,
    header: PageHeader,
    ground: Color?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val chrome = LocalWebChrome.current
    if (chrome != null) {
        SkyTopBar(
            chrome,
            title,
            subtitle,
            scrollBehavior?.state,
            titleMenu,
            titleIcon,
            actions,
            modifier,
            titleShown,
            skyWeek,
            header,
            ground,
        )
        return
    }
    val desktop = LocalDesktopChrome.current
    if (desktop != null) {
        DesktopTopBar(desktop, title, back, subtitle, scrollBehavior, titleMenu, titleIcon, actions, modifier, titleShown, header, ground)
        return
    }
    NameWebFlow(title)
    val onHeader = header == PageHeader.UnderBar || header == PageHeader.UnderPhoto
    if (onHeader) LightStatusBarIcons()
    HeaderColors(onHeader, ground) {
        MaterialTopBar(title, back, subtitle, scrollBehavior, titleMenu, titleShown, titleIcon, header, actions, modifier)
    }
}

/** Material's top app bar on the theme's surface, a header's colour under it included ([HeaderColors]), or clear over its photo. */
@Composable
private fun MaterialTopBar(
    title: String,
    back: (() -> Unit)?,
    subtitle: String?,
    scrollBehavior: TopAppBarScrollBehavior?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleShown: Boolean,
    titleIcon: (@Composable () -> Unit)?,
    header: PageHeader,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val overPhoto = header == PageHeader.UnderPhoto
    val container = if (overPhoto) Color.Transparent else MaterialTheme.colorScheme.surface
    TopAppBar(
        title = {
            AnimatedVisibility(titleShown, enter = fadeIn(), exit = fadeOut()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    titleIcon?.invoke()
                    Column {
                        TopBarTitle(title, LocalTextStyle.current, titleMenu)
                        subtitle?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        // While the title is hidden, the bar still names the page to a screen reader.
        modifier = if (titleShown) modifier else modifier.semantics { paneTitle = title },
        navigationIcon = {
            back?.let {
                AppIconButton(
                    AppIcon.Back,
                    stringResource(Res.string.action_back),
                    it,
                    Modifier.testTag(TestTags.BACK),
                    container = if (overPhoto) OverPhoto else Color.Unspecified,
                )
            }
        },
        actions = actions,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = container,
                // On a header the bar stays the header's own colour as the page scrolls under it.
                scrolledContainerColor =
                    if (header == PageHeader.None || header == PageHeader.Gone) MaterialTheme.colorScheme.surfaceContainer else container,
            ),
        scrollBehavior = scrollBehavior,
    )
}

/**
 * Whether a page's headline has scrolled out of view under the bar (ui/card-pages): the [AppTopBar]'s `titleShown`. The headline is the
 * item at [headline] in [listState]'s list, down to [headlineBottom] pixels from the item's top (its whole height when null), and counts as
 * gone once that bottom has passed [coveredTop] pixels below the viewport's start (the bar's height, for a list that scrolls under it).
 */
@Composable
fun rememberHeadlineGone(listState: LazyListState, headline: Int = 0, headlineBottom: Int? = null, coveredTop: Int = 0): State<Boolean> =
    remember(listState, headline, headlineBottom, coveredTop) {
        computedStateOf {
            val info = listState.layoutInfo
            val shown = info.visibleItemsInfo.firstOrNull { it.index == headline }
            if (shown == null) listState.firstVisibleItemIndex > headline
            else shown.offset + (headlineBottom ?: shown.size) <= info.viewportStartOffset + coveredTop
        }
    }

/** The bar's title in [style], on at most [maxLines]; with a [menu], a button that opens it, marked by a down chevron sized to the text. */
@Composable
internal fun TopBarTitle(title: String, style: TextStyle, menu: ImmutableList<AppMenuItem>?, maxLines: Int = 1) {
    if (menu == null) {
        Text(title, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
        return
    }
    var open by rememberSaveable { mutableStateOf(false) }
    val chevron = with(LocalDensity.current) { style.fontSize.toDp() } * TITLE_CHEVRON_SCALE
    Box {
        Row(
            // Its hover and press fill reach past the title by the inset, so the title stays where a plain one is.
            Modifier.quietLink(compact = false) { open = true },
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            PlatformIcon(AppIcon.ChevronDown, null, size = chevron)
        }
        AppMenu(expanded = open, onDismiss = { open = false }, items = menu)
    }
}

/** The title menu's chevron, relative to the title's font size. */
private const val TITLE_CHEVRON_SCALE = 0.7f
