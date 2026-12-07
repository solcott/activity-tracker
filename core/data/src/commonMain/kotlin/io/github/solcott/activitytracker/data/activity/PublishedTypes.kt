package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityType

/** Told each activity type the athlete publishes, so the sport pickers can offer recent ones first (`sport`'s `RecentActivityTypes`). */
fun interface PublishedTypes {
    suspend fun remember(type: ActivityType)
}
