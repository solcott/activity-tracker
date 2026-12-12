package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.shell_add_close
import io.github.solcott.activitytracker.composeApp.resources.shell_add_more
import kotlinx.collections.immutable.ImmutableList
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
}

/** The shell's Add while the shell offers one: null where a page must offer its own. */
val LocalShellAdd = staticCompositionLocalOf<ShellAdd?> { null }

@Composable fun rememberShellAdd(): ShellAdd = remember { ShellAdd() }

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
 * Add on desktop (ui/app-shell): a violet pill split in two. Its main part, "[label]", runs [onMain] (Manual activity, ⌘N or Ctrl+N from
 * the menu bar); its arrow opens [items] (Manual activity and Import a file) in an [AppMenu].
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
    Row(modifier.height(SPLIT_HEIGHT).clip(CircleShape).background(colors.selected), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.fillMaxHeight().clickable(role = Role.Button, onClick = onMain).handCursor().padding(start = 14.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlatformIcon(AppIcon.Add, null, tint = colors.onDusk, size = 18.dp)
            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.onDusk)
        }
        Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 8.dp).background(colors.onDuskMuted))
        Box {
            Box(
                Modifier.fillMaxHeight()
                    .clickable(role = Role.Button) { add.expanded = true }
                    .handCursor()
                    .semantics { contentDescription = more }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                PlatformIcon(AppIcon.ChevronDown, null, tint = colors.onDusk, size = 18.dp)
            }
            AppMenu(expanded = add.expanded, onDismiss = { add.expanded = false }, items = items)
        }
    }
}

/** Back folds [add]'s open choices away, where the platform has a Back (Android's) and a dispatcher to hear it. */
@Composable
private fun CloseOnBack(add: ShellAdd) {
    if (LocalNavigationEventDispatcherOwner.current == null) return
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = { add.expanded = false })
}

private const val HALF = 0.5f
private const val SCRIM_ALPHA = 0.32f
private val SPLIT_HEIGHT = 40.dp
