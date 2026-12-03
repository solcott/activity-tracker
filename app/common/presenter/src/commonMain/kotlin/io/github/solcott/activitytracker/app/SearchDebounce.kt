package io.github.solcott.activitytracker.app

import kotlin.time.Duration.Companion.milliseconds

/** How long typing must pause before a search runs, so each keystroke isn't a request: every search box waits this long. */
val SEARCH_DEBOUNCE = 300.milliseconds
