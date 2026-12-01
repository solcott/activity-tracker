package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.lexicon.Did

/** Told of each club seen: an `org.atgrp.declaration` on Jetstream (`ClubDiscovery`). */
fun interface ClubSightings {
    suspend fun sighted(club: Did)

    companion object {
        val None = ClubSightings {}
    }
}
