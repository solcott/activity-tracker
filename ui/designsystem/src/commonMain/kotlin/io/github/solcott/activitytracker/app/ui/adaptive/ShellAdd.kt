package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingActionButtonMenuScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.solcott.activitytracker.app.ui.reducesMotion
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.shell_add_close
import io.github.solcott.activitytracker.composeApp.resources.shell_add_more
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * Add as the shell's own action (ui/app-shell): whether its choices are open. A shell that offers Add provides one as [LocalShellAdd], so a
 * page drops an Add of its own (the feed's, and Android's Record button) and can open the shell's instead (the folded Your week card's
 * Add).
 */
@Stable
class ShellAdd {
    /** Whether Add's choices are showing. */
    var expanded by mutableStateOf(false)

    /**
     * How many shown pages draw a bar of their own along the window's foot ([AppScaffold]'s bottom bar), which a floating Add would cover.
     */
    private var covers by mutableIntStateOf(0)

    /** Whether a page's own bottom bar (a Save bar, a comment field) holds the window's foot, where Android's floating Add steps aside. */
    val covered: Boolean
        get() = covers > 0

    internal fun cover() {
        covers++
    }

    internal fun uncover() {
        covers--
    }
}

/** The shell's Add while the shell offers one: null where a page must offer its own. */
val LocalShellAdd = staticCompositionLocalOf<ShellAdd?> { null }

/**
 * The room a page leaves under its content for the shell's floating Add (ui/app-shell): Android's phone shell gives its FAB's height and
 * margin, so a list's last item scrolls clear of it. [AppScaffold] adds it under its content; zero where nothing floats there.
 */
val LocalShellFabInset = compositionLocalOf { 0.dp }

@Composable fun rememberShellAdd(): ShellAdd = remember { ShellAdd() }

/**
 * [ShellAddFab] while [visible], rising from the bottom edge as it comes and sinking as it goes (a page scrolling down hides it), or only
 * fading when the system asks for reduced motion.
 */
@Composable
fun ShellAddFabSlot(
    visible: Boolean,
    label: String,
    items: ImmutableList<AppMenuItem>,
    modifier: Modifier = Modifier,
    add: ShellAdd = rememberShellAdd(),
) {
    val reduced = reducesMotion()
    AnimatedVisibility(
        visible,
        modifier,
        enter = if (reduced) fadeIn() else slideInVertically { it } + fadeIn(),
        exit = if (reduced) fadeOut() else slideOutVertically { it } + fadeOut(),
    ) {
        ShellAddFab(label, items, add = add)
    }
}

/**
 * Add on an Android phone (ui/app-shell): Material 3 Expressive's FAB menu. The violet Add turns into a close button and [items] rise above
 * it as labelled pills; choosing one, the close button or Back folds them away. The shell places it with a [ShellAddScrim] behind, over the
 * page. [label] names it to a screen reader ("Add activity").
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShellAddFab(label: String, items: ImmutableList<AppMenuItem>, modifier: Modifier = Modifier, add: ShellAdd = rememberShellAdd()) {
    val colors = shellColors()
    val close = stringResource(Res.string.shell_add_close)
    if (add.expanded) CloseOnBack(add)
    FloatingActionButtonMenu(
        expanded = add.expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = add.expanded,
                onCheckedChange = { add.expanded = it },
                modifier = Modifier.semantics { contentDescription = if (add.expanded) close else label }.handCursor(),
                containerColor = { colors.selected },
            ) {
                PlatformIcon(if (checkedProgress > HALF) AppIcon.Close else AppIcon.Add, null, tint = colors.onDusk)
            }
        },
    ) {
        ShellAddMenuItems(items, add, colors)
    }
}

/** The scrim behind an open [ShellAddFab], over the page: a tap on it folds the choices away. */
@Composable
fun ShellAddScrim(add: ShellAdd, modifier: Modifier = Modifier) {
    AnimatedVisibility(add.expanded, modifier, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA)).clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                add.expanded = false
            },
        )
    }
}

/**
 * Add on desktop (ui/app-shell): a violet toolbar control split in two, as tall as the toolbar's search field with its 8dp corners. Its
 * main part, "[label]", runs [onMain] (Manual activity, ⌘N or Ctrl+N from the menu bar); its arrow opens [items] (Manual activity and
 * Import a file) in an [AppMenu].
 */
@Composable
fun ShellAddSplitButton(
    label: String,
    onMain: () -> Unit,
    items: ImmutableList<AppMenuItem>,
    modifier: Modifier = Modifier,
    add: ShellAdd = rememberShellAdd(),
) {
    val colors = shellColors()
    val more = stringResource(Res.string.shell_add_more)
    Row(modifier.height(SPLIT_HEIGHT).clip(SPLIT_SHAPE).background(colors.selected), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.fillMaxHeight().clickable(role = Role.Button, onClick = onMain).handCursor().padding(start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(AppIcon.Add, null, tint = colors.onDusk, size = SPLIT_ICON)
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onDusk,
            )
        }
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 7.dp).background(colors.onDusk.copy(alpha = SPLIT_DIVIDER_ALPHA)))
        Box {
            Box(
                Modifier.fillMaxHeight()
                    .clickable(role = Role.Button) { add.expanded = true }
                    .handCursor()
                    .semantics { contentDescription = more }
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                PlatformIcon(AppIcon.ChevronDown, null, tint = colors.onDusk, size = SPLIT_ICON)
            }
            AppMenu(expanded = add.expanded, onDismiss = { add.expanded = false }, items = items)
        }
    }
}

/**
 * Add at the top of Android's tablet rail (ui/app-shell): the 56dp violet toggle, its [items] opening beside it as the FAB menu's labelled
 * pills, expanding towards the content. Choosing one, the toggle again or Back folds them away; the shell lays a [ShellAddScrim] over the
 * page while they show. [label] names it to a screen reader ("Add activity").
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShellAddRailFab(label: String, items: ImmutableList<AppMenuItem>, modifier: Modifier = Modifier, add: ShellAdd = rememberShellAdd()) {
    val colors = shellColors()
    val close = stringResource(Res.string.shell_add_close)
    if (add.expanded) CloseOnBack(add)
    // The menu stays a moment after it folds, so its pills shrink away rather than vanish.
    var menuShown by remember { mutableStateOf(false) }
    LaunchedEffect(add.expanded) {
        if (add.expanded) {
            menuShown = true
        } else {
            delay(RAIL_MENU_LINGER_MS)
            menuShown = false
        }
    }
    Box(modifier) {
        ToggleFloatingActionButton(
            checked = add.expanded,
            onCheckedChange = { add.expanded = it },
            modifier = Modifier.semantics { contentDescription = if (add.expanded) close else label }.handCursor(),
            containerColor = { colors.selected },
            // Stays 56dp as it turns into the close button: the rail's width holds it.
            containerSize = { RAIL_FAB_SIZE },
            contentAlignment = Alignment.Center,
        ) {
            PlatformIcon(if (checkedProgress > HALF) AppIcon.Close else AppIcon.Add, null, tint = colors.onDusk)
        }
        if (menuShown) {
            val gap = with(LocalDensity.current) { RAIL_MENU_GAP.roundToPx() }
            Popup(popupPositionProvider = remember(gap) { BesideAnchor(gap) }) {
                FloatingActionButtonMenu(expanded = add.expanded, button = {}, horizontalAlignment = Alignment.Start) {
                    ShellAddMenuItems(items, add, colors)
                }
            }
        }
    }
}

/**
 * Places a popup beside its anchor, [gap] past its end and level with its top: past the right edge in a left-to-right layout and the left
 * in a right-to-left one, flipping to the other side where that one has no room (and kept inside the window where neither has).
 */
internal class BesideAnchor(private val gap: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val right = anchorBounds.right + gap
        val left = anchorBounds.left - gap - popupContentSize.width
        val fitsRight = right + popupContentSize.width <= windowSize.width
        val fitsLeft = left >= 0
        val x =
            when (layoutDirection) {
                LayoutDirection.Ltr -> if (fitsRight || !fitsLeft) right else left
                LayoutDirection.Rtl -> if (fitsLeft || !fitsRight) left else right
            }.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0))
        val y = anchorBounds.top.coerceAtMost((windowSize.height - popupContentSize.height).coerceAtLeast(0))
        return IntOffset(x, y)
    }
}

/** [items] as the FAB menu's violet pills: choosing one folds [add]'s choices away and runs it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FloatingActionButtonMenuScope.ShellAddMenuItems(items: ImmutableList<AppMenuItem>, add: ShellAdd, colors: ShellColors) {
    items.forEach { item ->
        FloatingActionButtonMenuItem(
            onClick = {
                add.expanded = false
                item.onClick()
            },
            text = { Text(item.label) },
            icon = { item.icon?.let { PlatformIcon(it, null, tint = colors.onDusk) } },
            containerColor = colors.selected,
            contentColor = colors.onDusk,
            modifier = Modifier.handCursor(),
        )
    }
}

/** Back folds [add]'s open choices away, where the platform has a Back (Android's) and a dispatcher to hear it. */
@Composable
private fun CloseOnBack(add: ShellAdd) {
    if (LocalNavigationEventDispatcherOwner.current == null) return
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = { add.expanded = false })
}

private const val HALF = 0.5f
private const val RAIL_MENU_LINGER_MS = 300L
private val RAIL_FAB_SIZE = 56.dp
private val RAIL_MENU_GAP = 16.dp
private const val SCRIM_ALPHA = 0.32f
private val SPLIT_HEIGHT = 30.dp
private val SPLIT_SHAPE = RoundedCornerShape(8.dp)
private val SPLIT_ICON = 15.dp
private const val SPLIT_DIVIDER_ALPHA = 0.3f
