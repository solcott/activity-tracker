package io.github.solcott.activitytracker.data.activity

/**
 * What a recording made in this app names as its device ([ActivityDraft.device]): the app and the platform, such as "Activity Tracker for
 * Android". Stored as written, like a file's device name, so it isn't localized. Null where the app can't record (desktop and web).
 */
expect val inAppRecorderName: String?

internal const val IN_APP_RECORDER_PREFIX = "Activity Tracker for"
