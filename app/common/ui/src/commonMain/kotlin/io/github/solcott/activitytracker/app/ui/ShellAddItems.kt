package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.shell.ShellAddChoices
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** An Add choice's icon (ui/app-shell). */
fun shellAddIcon(kind: ShellAddKind): AppIcon =
    when (kind) {
        ShellAddKind.Record -> AppIcon.Record
        ShellAddKind.Manual -> AppIcon.ManualEntry
        ShellAddKind.Import -> AppIcon.Import
    }

/**
 * Add's choices as menu items, each with its words and icon ([ShellAddChoices]: Record only when [canRecord], then Manual activity and
 * Import a file); choosing one runs [onChoose] with its kind. The shell's Add, the Your week card's and the feed's own build theirs here.
 */
@Composable
fun shellAddItems(canRecord: Boolean, onChoose: (ShellAddKind) -> Unit): ImmutableList<AppMenuItem> =
    ShellAddChoices.choices(canRecord)
        .map { choice -> AppMenuItem(choice.label.string(), shellAddIcon(choice.kind)) { onChoose(choice.kind) } }
        .toImmutableList()
