package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList

/**
 * Desktop's unified toolbar (ui/app-shell), which a page's [AppTopBar] hands its bar to while the shell provides it ([LocalDesktopChrome]):
 * the page draws only its large title inline, and the toolbar shows the shown [page]'s title once that has scrolled away, its actions after
 * the title, and runs its back.
 */
@Stable
class DesktopChrome : ShellPageHolder {
    /** The page whose title is inline now, or null for a page with no [AppTopBar]. */
    override var page: ShellPage? by mutableStateOf(null)
}

/**
 * Desktop's shell, while its toolbar holds the pages' bars: null on Android and the web, in full-screen flows and in a pane beside another.
 */
val LocalDesktopChrome = staticCompositionLocalOf<DesktopChrome?> { null }

/**
 * A page's large title inline at its top in desktop's shell, as the mock sets it: the title (a picker with [titleMenu]) led by [titleIcon],
 * and [subtitle] under it. It scrolls away with the page ([ScrollAwayHeading]); the page's back and actions go to the toolbar.
 */
@Composable
internal fun DesktopTopBar(
    chrome: DesktopChrome,
    title: String,
    back: (() -> Unit)?,
    subtitle: String?,
    scrollBehavior: TopAppBarScrollBehavior?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
    titleShown: Boolean = true,
    header: PageHeader = PageHeader.None,
    ground: Color? = null,
) {
    val page = remember(chrome) { ShellPage() }
    // A page whose own headline names it hides the title while the headline shows, then the toolbar shows it: the heading never does.
    var ownHeadline by remember { mutableStateOf(false) }
    if (!titleShown) ownHeadline = true
    page.title = title
    page.titleMenu = titleMenu
    page.barState = scrollBehavior?.state
    page.header = header
    page.ground = ground
    page.headlineGone = if (ownHeadline) titleShown else null
    page.back = back
    page.actions = actions
    RegisterShellPage(chrome, page)
    // Over a split the toolbar holds the title from the start, rather than a large title over both panes (ui/settings-layout).
    if (!LocalShowLargeTitle.current) {
        page.headlineGone = true
        return
    }
    val shownTitle = title.takeUnless { ownHeadline }
    if (shownTitle == null && subtitle == null) return
    ScrollAwayHeading(scrollBehavior?.state, modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < WindowWidth.MEDIUM_MIN
            Row(
                // Over the page's readable column, its start on the cards' edge as a ReadableList places them (DESIGN.md "Desktop
                // toolbar").
                Modifier.fillMaxWidth()
                    .padding(horizontal = maxOf(PAGE_MIN_MARGIN, (maxWidth - ReadableMaxWidth) / 2))
                    .padding(top = if (compact) 12.dp else 18.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (shownTitle != null) titleIcon?.invoke()
                Column(Modifier.weight(1f).semantics { heading() }) {
                    if (shownTitle != null) {
                        TopBarTitle(
                            shownTitle,
                            MaterialTheme.typography.headlineMedium.copy(
                                fontSize = if (compact) 24.sp else 30.sp,
                                lineHeight = if (compact) 30.sp else 36.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            titleMenu,
                            maxLines = 2,
                        )
                    }
                    subtitle?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** The large title's least side margin, a ReadableList's. */
private val PAGE_MIN_MARGIN = 16.dp

/**
 * The shown page's title in desktop's toolbar, once its large title has scrolled most of the way away (or its own headline has gone): it
 * fades in over the last stretch and keeps the page's title menu. Nothing while the title is in view, or for a page with no [AppTopBar].
 */
@Composable
fun DesktopChromeTitle(chrome: DesktopChrome, modifier: Modifier = Modifier) {
    val page = chrome.page
    val shown by remember(page) { computedStateOf { page?.titleInBar == true } }
    if (page == null || !shown) return
    Row(modifier.graphicsLayer { alpha = page.titleAlpha }, verticalAlignment = Alignment.CenterVertically) {
        TopBarTitle(page.title, MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), page.titleMenu)
    }
}

/**
 * The shown page's actions in desktop's toolbar, after its title.
 *
 * They are run once more as soon as they are in the toolbar. The page is composed after the toolbar, so it can hand over changed actions in
 * the very frame the toolbar first draws the old ones (a club that loads as its page opens), and Compose drops a change to content that has
 * not been applied yet: the toolbar would keep what the page showed while it loaded. A new receiver runs them again in place.
 */
@Composable
fun RowScope.DesktopChromeActions(chrome: DesktopChrome) {
    val actions = chrome.page?.actions ?: return
    var applied by remember(actions) { mutableStateOf(false) }
    SideEffect { applied = true }
    val row = remember(this, applied) { ActionsRow(this) }
    row.actions()
}

/** The toolbar's row as [DesktopChromeActions]' content sees it: a new one is a changed receiver, so the content runs again. */
private class ActionsRow(row: RowScope) : RowScope by row
