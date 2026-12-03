package io.github.solcott.activitytracker.app.ui

import okio.FileSystem
import okio.Path

internal actual val routeImageDirectory: Path? = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "route-maps"
