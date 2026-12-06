package io.github.solcott.activitytracker.data

import java.nio.channels.UnresolvedAddressException

/**
 * A host name that can't be resolved, as with no network: Ktor's CIO engine reports it as an [UnresolvedAddressException], which is an
 * `IllegalArgumentException`, not an `IOException`.
 */
internal actual fun Throwable.isPlatformNetworkFailure(): Boolean =
    this is UnresolvedAddressException || cause is UnresolvedAddressException
