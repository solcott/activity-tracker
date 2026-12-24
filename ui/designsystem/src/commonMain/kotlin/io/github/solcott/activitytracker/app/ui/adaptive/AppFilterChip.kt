package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Size for an [AppFilterChip]'s icons. */
val AppFilterChipIconSize = FilterChipDefaults.IconSize

/**
 * A toggleable chip: a filter or a choice among a few, as Material 3's filter chip, in [AppHighlight]'s shape. [floating] over a map it has
 * the map controls' surface and small shadow ([AppMapSurface]), so it reads over any tiles.
 */
@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    floating: Boolean = false,
) {
    val source = rememberFocusRingSource()
    FilterChip(
        selected,
        onClick,
        label,
        modifier.focusRing(source, AppHighlight.shape).handCursor(),
        enabled,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = AppHighlight.shape,
        colors =
            if (floating) FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface)
            else FilterChipDefaults.filterChipColors(),
        elevation =
            if (floating) FilterChipDefaults.filterChipElevation(elevation = MAP_SHADOW) else FilterChipDefaults.filterChipElevation(),
        interactionSource = source,
    )
}
