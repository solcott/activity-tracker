package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.data.activity.TooManyZonesException
import io.github.solcott.activitytracker.data.activity.ZonesUnreadableException

/** Why a privacy zones change failed: in Settings' privacy zones, or hiding a route's end from its map. */
fun privacyErrorOf(e: Throwable): UiError =
    when (e) {
        is TooManyZonesException -> UiError(UiError.Kind.TooManyZones)
        is ZonesUnreadableException -> UiError.of(UiError.Kind.LoadPrivacyZones, e)
        else -> uiErrorOf(UiError.Kind.SavePrivacyZones, e)
    }
