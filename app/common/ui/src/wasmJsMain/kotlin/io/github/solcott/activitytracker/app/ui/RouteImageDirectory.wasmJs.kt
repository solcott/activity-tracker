package io.github.solcott.activitytracker.app.ui

import okio.Path

// The browser has no file system: map images are kept in memory only.
internal actual val routeImageDirectory: Path? = null
