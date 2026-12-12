package io.github.solcott.activitytracker.app.nav

import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.shell.ShellAddKind

/** The screen one of the shell's Add choices opens (ui/app-shell), on the current tab's stack. */
fun ShellAddKind.screen(): Screen =
    when (this) {
        ShellAddKind.Record -> RecordScreen
        ShellAddKind.Manual -> ManualActivityScreen
        ShellAddKind.Import -> ImportActivityScreen()
    }
