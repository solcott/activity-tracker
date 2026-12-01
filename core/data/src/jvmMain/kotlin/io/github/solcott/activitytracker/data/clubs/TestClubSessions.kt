package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.db.AppDatabase

/** For tests: club sessions kept in [db] with an in-memory key. */
fun testClubSessions(db: AppDatabase): GroupSessionStore = GroupSessionStore(db, InMemorySecretCipher(), Logger)
