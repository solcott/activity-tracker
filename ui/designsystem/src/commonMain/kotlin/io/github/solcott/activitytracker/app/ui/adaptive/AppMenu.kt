package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import kotlinx.collections.immutable.ImmutableList

/**
 * A pop-up menu anchored to the enclosing box: Material's dropdown. Picking an item runs it and dismisses the menu. Each item's hover and
 * press fill is [AppHighlight]'s, inset from the menu's sides.
 */
@Composable
fun BoxScope.AppMenu(expanded: Boolean, onDismiss: () -> Unit, items: ImmutableList<AppMenuItem>, modifier: Modifier = Modifier) {
    ColorsOverPage {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = modifier,
            shape = AppMenuShape,
        ) {
            items.forEach { item ->
                AppMenuEntry(
                    item.label,
                    onClick = {
                        item.onClick()
                        onDismiss()
                    },
                    color = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    leadingIcon = item.icon?.let { { PlatformIcon(it, null) } },
                    enabled = item.enabled,
                    trailingIcon = if (item.checked) ({ PlatformIcon(AppIcon.Check, null) }) else null,
                )
            }
        }
    }
}

/**
 * A field's suggestions in a pop-up under it, anchored to the enclosing box: Material's dropdown that never takes focus, so typing goes on
 * in the field while it's open and the field handles the arrow keys. A click outside leaves it open (a click on the field is outside it):
 * the field closes it on Escape or as it loses focus. [content] draws the rows, each with [AppHighlight]'s fill.
 */
@Composable
fun BoxScope.AppFieldMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    // The room under the field, so a long list scrolls there rather than flipping above the field and hiding what's typed.
    var fieldBottom by remember { mutableFloatStateOf(0f) }
    Box(Modifier.matchParentSize().onGloballyPositioned { fieldBottom = it.boundsInWindow().bottom })
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val below = with(density) { (windowHeight - fieldBottom).toDp() } - FieldMenuMargin
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = modifier.heightIn(max = below.coerceAtLeast(FieldMenuMinHeight)),
        shape = AppMenuShape,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
        content = content,
    )
}

/** What Material's dropdown keeps clear of the window's edge, and a little more, so a capped field menu always fits under its field. */
private val FieldMenuMargin = 56.dp

/** The least a field menu shows when the field sits near the window's foot: two rows. */
private val FieldMenuMinHeight = 120.dp

/**
 * A "…" button that opens [items] in an [AppMenu] under it: a row's, card's or page's menu of what can be done with it. [label] says to a
 * screen reader whose menu it is ("Actions for Ride bike"); [tint] colours the dots (white over a photo). Picking an item closes it.
 */
@Composable
fun AppMoreMenu(
    label: String?,
    items: ImmutableList<AppMenuItem>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
    /** Behind the button, for one over a photo ([OverPhoto]). */
    container: Color = Color.Unspecified,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        AppIconButton(AppIcon.More, label, onClick = { open = true }, enabled = enabled, tint = tint, container = container)
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

/** A pop-up menu's corners: rounder than its items' [AppHighlight] shape, so an item's fill nests inside them. */
val AppMenuShape: Shape
    @Composable @ReadOnlyComposable get() = MaterialTheme.shapes.large

/**
 * One item of a pop-up menu, as [AppMenu] draws each: [label] in [color], its hover and press fill [AppHighlight]'s, inset from the menu's
 * sides. For a menu [AppMenu] can't draw, like a field's suggestions.
 */
@Composable
fun AppMenuEntry(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val source = rememberFocusRingSource()
    DropdownMenuItem(
        text = { Text(label, color = if (enabled) color else color.copy(alpha = DISABLED_ALPHA)) },
        onClick = onClick,
        enabled = enabled,
        modifier =
            modifier.padding(horizontal = AppHighlight.Gutter).clip(AppHighlight.shape).focusRing(source, AppHighlight.shape).handCursor(),
        interactionSource = source,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        contentPadding = PaddingValues(horizontal = AppHighlight.Horizontal),
    )
}
