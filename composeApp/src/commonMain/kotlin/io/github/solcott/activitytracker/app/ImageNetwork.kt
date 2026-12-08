package io.github.solcott.activitytracker.app

import coil3.ComponentRegistry

/**
 * Adds the platform's own network fetcher for the image loader, where it has one. Added components come before the ones Coil finds by
 * service loader, so it takes the network URLs ahead of Ktor's fetcher, which serves the rest.
 */
internal expect fun ComponentRegistry.Builder.addPlatformNetworkFetcher()
