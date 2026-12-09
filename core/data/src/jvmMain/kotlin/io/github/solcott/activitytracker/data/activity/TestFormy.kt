package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import kotlin.time.Clock

/**
 * The session's for-my.space mirror (feed/formy-mirror) for a test that isn't about it: sharing known off, as for an athlete who never
 * turned it on, so its writes queue nothing for other apps.
 */
fun testFormy(db: AppDatabase, clients: SessionClients): FormyMirror = FormyMirror(db, clients, Clock.System).also { it.sharing = false }
