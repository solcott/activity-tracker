package io.github.solcott.activitytracker.data

/** The Darwin engine reports every transport failure as an `IOException`. */
internal actual fun Throwable.isPlatformNetworkFailure(): Boolean = false
