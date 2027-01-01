package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.fixtures.SampleKind

/** The Help page (ui/help), which has one state. */
object HelpSamples {
    val all: Map<String, HelpState>
        get() = mapOf(SampleKind.LOADED to HelpState())
}
