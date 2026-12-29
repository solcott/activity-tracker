package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.collections.immutable.ImmutableList

/**
 * An [AppFilterChip] labelled [label] that opens an [AppMenu] of [items], with a downward chevron after the label and an optional leading
 * [icon]; filled while [selected] (a filter it sets narrows what's shown). Read as [contentDescription] when one is given, else its label.
 * [floating] as the chip's.
 */
@Composable
fun AppMenuChip(
    label: String,
    selected: Boolean,
    items: ImmutableList<AppMenuItem>,
    modifier: Modifier = Modifier,
    icon: AppIcon? = null,
    contentDescription: String? = null,
    floating: Boolean = false,
    /** On a violet header, whose colours it takes ([HeaderColors]). */
    onHeader: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        // The chip alone: its menu opens over the page.
        HeaderColors(onHeader) {
            AppFilterChip(
                selected = selected,
                onClick = { open = true },
                modifier =
                    if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier,
                label = { Text(label) },
                leadingIcon = icon?.let { { PlatformIcon(it, null, size = AppFilterChipIconSize) } },
                trailingIcon = { AppMenuChipChevron() },
                floating = floating,
            )
        }
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

/** The chevron an [AppMenuChip] ends with, for a chip that opens a sheet or dialog of choices instead of a menu. */
@Composable fun AppMenuChipChevron() = PlatformIcon(AppIcon.ChevronDown, null, size = AppFilterChipIconSize)
