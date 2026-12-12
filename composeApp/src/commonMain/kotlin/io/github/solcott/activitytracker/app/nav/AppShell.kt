package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.ui.YouAvatar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.rememberShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import org.jetbrains.compose.resources.stringResource

/**
 * The signed-in app's navigation chrome around [content] (the navigable screens): Material's navigation bar on phones and narrow windows,
 * its rail on tablets and mid-width windows; a sidebar on wide desktop windows; and on the web, a website's header at every width
 * ([WebHeader]), whose violet sky each page's heading continues ([LocalWebChrome]). Full-screen flows
 * ([TopLevelDestination.showsNavigation]) hide it.
 *
 * You is the athlete's photo ([YouAvatar]), or the person icon with none.
 *
 * Choosing a tab swaps in its back stack (saving the current one), so each tab keeps its place. Choosing the current tab again goes back to
 * its root.
 */
@Composable
fun AppShell(
    backStack: SaveableBackStack,
    navigator: Navigator,
    viewerDid: String,
    modifier: Modifier = Modifier,
    /** The athlete's profile photo, which You shows (ui/app-shell); null with none or until it's read. */
    avatarUrl: String? = null,
    content: @Composable (Modifier) -> Unit,
) {
    val platform = LocalUiPlatform.current
    val root = backStack.rootRecord?.screen
    val current = root?.let { TopLevelDestination.of(it, viewerDid) }
    val showNavigation = backStack.topRecord?.screen?.let(TopLevelDestination::showsNavigation) ?: false
    val select: (TopLevelDestination) -> Unit = { destination -> selectTab(backStack, navigator, viewerDid, destination, toRoot = true) }

    // Moves (rather than recreates) the screens when a resize swaps the layout.
    val screens = remember(content) { movableContentOf(content) }
    val footerSelect by rememberUpdatedState(select)
    val footerNavigator by rememberUpdatedState(navigator)
    val chrome = remember {
        WebChrome(
            footer = {
                WebFooter(
                    footerSelect,
                    openSettings = {
                        footerSelect(TopLevelDestination.You)
                        footerNavigator.goTo(SettingsScreen)
                    },
                    // The export is on Account, under Settings.
                    openExport = {
                        footerSelect(TopLevelDestination.You)
                        footerNavigator.goTo(SettingsScreen)
                        footerNavigator.goTo(AccountScreen)
                    },
                )
            },
        )
    }
    val shellAdd = rememberShellAdd()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val style =
            when {
                !showNavigation -> null
                platform == UiPlatform.Web -> NavigationStyle.Website
                maxWidth < COMPACT_MAX -> NavigationStyle.Bar
                platform.hasPointer && maxWidth >= SIDEBAR_MIN -> NavigationStyle.Sidebar
                else -> NavigationStyle.Rail
            }
        val compact = maxWidth < COMPACT_MAX
        when (style) {
            null -> screens(Modifier.fillMaxSize())
            NavigationStyle.Bar ->
                Column(Modifier.fillMaxSize()) {
                    // The bar pads itself clear of the home indicator / gesture area, so screens above it mustn't: they lose
                    // the bar's height from every bottom inset, so the keyboard's (which starts at the window's bottom too) is
                    // left as only what covers them, and a field padded by it sits just above the keyboard. Consuming
                    // safeDrawing instead would take the keyboard's inset with the gesture area's.
                    val density = LocalDensity.current
                    var barHeight by remember { mutableStateOf(0.dp) }
                    screens(Modifier.weight(1f).consumeWindowInsets(PaddingValues(bottom = barHeight)))
                    BottomBar(current, select, avatarUrl, Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } })
                }
            NavigationStyle.Rail ->
                Row(Modifier.fillMaxSize()) {
                    NavigationRail(windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)) {
                        Spacer(Modifier.height(8.dp))
                        TopLevelDestination.entries.forEach { destination ->
                            NavigationRailItem(
                                selected = destination == current,
                                onClick = { select(destination) },
                                icon = { DestinationIcon(destination, current, avatarUrl) },
                                label = { DestinationLabel(destination) },
                                modifier = Modifier.handCursor(),
                            )
                        }
                    }
                    screens(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)))
                }
            NavigationStyle.Website ->
                Column(Modifier.fillMaxSize()) {
                    // Over the page, so its shadow falls on the content passing under it.
                    WebHeader(current, select, navigator, chrome, shellAdd, compact = compact, Modifier.zIndex(1f))
                    // The header offers Add, so the pages don't (ui/app-shell).
                    CompositionLocalProvider(LocalWebChrome provides chrome, LocalShellAdd provides shellAdd) {
                        screens(
                            Modifier.weight(1f)
                                .consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
                        )
                    }
                }
            NavigationStyle.Sidebar ->
                Row(Modifier.fillMaxSize()) {
                    Sidebar(current, select, avatarUrl)
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    screens(Modifier.weight(1f).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)))
                }
        }
    }
}

private enum class NavigationStyle {
    Bar,
    Rail,
    Sidebar,
    /** The web's website shell: a pinned header over pages whose headings sit in its violet sky (ui/web-shell). */
    Website,
}

/** Material's navigation bar. */
@Composable
private fun BottomBar(
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    avatarUrl: String?,
    modifier: Modifier = Modifier,
) {
    NavigationBar(modifier, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = destination == current,
                onClick = { select(destination) },
                icon = { DestinationIcon(destination, current, avatarUrl) },
                label = { DestinationLabel(destination) },
                modifier = Modifier.handCursor(),
            )
        }
    }
}

/** A web-app sidebar: the app's name, then the destinations. */
@Composable
private fun Sidebar(
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    avatarUrl: String?,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.width(SIDEBAR_WIDTH).fillMaxHeight(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(Res.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 20.dp),
            )
            TopLevelDestination.entries.forEach { destination ->
                NavigationDrawerItem(
                    label = { DestinationLabel(destination) },
                    selected = destination == current,
                    onClick = { select(destination) },
                    icon = { DestinationIcon(destination, current, avatarUrl) },
                    modifier = Modifier.handCursor(),
                )
            }
            Box(Modifier.weight(1f))
        }
    }
}

/**
 * [destination]'s icon in the rail, bar or sidebar, filled while it is the [current] one; You is the athlete's photo, ringed while selected
 * (violet on these light grounds, until each platform's shell puts it on dusk).
 */
@Composable
private fun DestinationIcon(destination: TopLevelDestination, current: TopLevelDestination?, avatarUrl: String?) {
    val selected = destination == current
    if (destination == TopLevelDestination.You) {
        // Violet on today's light Material bar, rail and sidebar; the dusk navigation the platform changes bring rings it in onDusk.
        YouAvatar(avatarUrl, selected, ring = shellColors().selected)
    } else {
        PlatformIcon(destination.icon, null, filled = selected)
    }
}

/** [destination]'s name in the rail, bar or sidebar. */
@Composable
private fun DestinationLabel(destination: TopLevelDestination) {
    Text(destination.title.string())
}

/** Material's compact window class: phones, and narrow desktop or browser windows. */
private val COMPACT_MAX = 600.dp

/** Material's expanded window class, where a pointer platform has room for a permanent sidebar. */
private val SIDEBAR_MIN = 840.dp
private val SIDEBAR_WIDTH = 240.dp
