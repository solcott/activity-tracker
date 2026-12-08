package io.github.solcott.activitytracker.app

import coil3.ComponentRegistry

/** Desktop and web load images with Ktor's fetcher, which Coil finds by service loader. */
internal actual fun ComponentRegistry.Builder.addPlatformNetworkFetcher() = Unit
