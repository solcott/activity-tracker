package io.github.solcott.activitytracker.app.shell

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.layout.ShellPalette

/** What the shell's Add can start (ui/app-shell). */
enum class ShellAddKind {
    Record,
    Manual,
    Import,
}

/** One of Add's choices: what it starts and its words. */
@Immutable data class ShellAddChoice(val kind: ShellAddKind, val label: AppText)

/**
 * Add as the shell's own action (ui/app-shell), the one rule every shell and the feed's own Add follow (dev/shared-display-text): Record
 * where the device can record, then Manual activity, then Import a file. A choice opens its screen on the current tab's stack: the Compose
 * shell's navigator, or `SessionHost.add` on iOS.
 */
object ShellAddChoices {
    /** "Add activity": Add's name, read aloud and on desktop's split button. */
    fun label(): AppText = AppText.named("feed_add")

    /** Add's choices, in order: Record only when [canRecord] (a phone with GPS), then a manual activity and an imported file. */
    fun choices(canRecord: Boolean): List<ShellAddChoice> = buildList {
        if (canRecord) add(ShellAddChoice(ShellAddKind.Record, AppText.named("feed_record")))
        add(ShellAddChoice(ShellAddKind.Manual, AppText.named("feed_add_manual")))
        add(ShellAddChoice(ShellAddKind.Import, AppText.named("feed_import")))
    }

    /**
     * The shell's colours for a page in [dark] mode or not. Here so Swift reaches [ShellPalette], which the iOS catalog's shell colours are
     * tested against.
     */
    fun palette(dark: Boolean): ShellPalette = ShellPalette.of(dark)
}
