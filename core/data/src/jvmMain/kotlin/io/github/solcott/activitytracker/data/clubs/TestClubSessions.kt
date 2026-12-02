package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.ktor.client.HttpClient
import kotlin.time.Clock

/** For tests: club sessions kept in [db] with an in-memory key. */
fun testClubSessions(db: AppDatabase): GroupSessionStore = GroupSessionStore(db, InMemorySecretCipher(), Logger)

/** For tests: club sign-ins through [http] as [config]'s client, kept in [db]. */
fun testClubSignIns(
    db: AppDatabase,
    http: HttpClient,
    config: AtprotoConfig,
    sessions: GroupSessionStore = testClubSessions(db),
): ClubSignIns =
    ClubSignIns(db, InMemorySecretCipher(), OAuthClient(http, IdentityResolver(http, config), config.oauth), sessions, Clock.System, Logger)
