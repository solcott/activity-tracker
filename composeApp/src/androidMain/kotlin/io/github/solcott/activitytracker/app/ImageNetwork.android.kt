package io.github.solcott.activitytracker.app

import coil3.ComponentRegistry
import coil3.network.httpengine.HttpEngineNetworkFetcherFactory
import coil3.network.httpengine.isHttpEngineAvailable
import coil3.util.CoilUtils

/**
 * Android's `HttpEngine` (API 34, or S SDK Extension 7), which speaks HTTP/2 and HTTP/3, for images. Older devices keep Ktor's fetcher. Its
 * default redirect policy follows `/img/media`'s cross-origin redirect to the PDS, since image requests carry no headers of ours.
 */
internal actual fun ComponentRegistry.Builder.addPlatformNetworkFetcher() {
    if (CoilUtils.isHttpEngineAvailable()) add(HttpEngineNetworkFetcherFactory())
}
