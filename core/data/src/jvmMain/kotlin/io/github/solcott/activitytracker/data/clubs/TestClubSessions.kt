package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.TestSession
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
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

/** For tests: a config whose group host is `host.test`, which a test's fake services answer or leave unserved. */
fun testClubConfig(): AtprotoConfig =
    AtprotoConfig(
        "http://plc.test",
        null,
        "http://appview.test",
        "did:web:appview.test",
        OAuthClientConfig.appLoopback("http://127.0.0.1/"),
        groupHostUrl = "http://host.test",
    )

/** For tests: a club repository on [session], through [http], as [config]'s client. */
suspend fun testClubRepository(
    session: TestSession,
    http: HttpClient,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
): ClubRepository {
    val identity = IdentityResolver(http, config)
    val oauth = OAuthClient(http, identity, config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return ClubRepository(session.clients, groups, oauth, identity, http, session.db, Clock.System, config)
}

/** For tests: a steward club's trails on [session], through [http], against [config]'s group host. */
suspend fun testClubTrailRepository(
    session: TestSession,
    http: HttpClient,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
): ClubTrailRepository {
    val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return ClubTrailRepository(session.clients, groups, Clock.System)
}

/** For tests: club events on [session], through [http], against [config]'s group host. */
suspend fun testClubEventRepository(
    session: TestSession,
    http: HttpClient,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
): ClubEventRepository {
    val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return ClubEventRepository(session.clients, groups, Clock.System)
}

/** For tests: club moderation on [session] (clubs/club-moderation), through [http], against [config]'s group host. */
suspend fun testClubModerationRepository(
    session: TestSession,
    http: HttpClient,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
    clubs: ClubRepository? = null,
): ClubModerationRepository {
    val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return ClubModerationRepository(session.clients, groups, clubs ?: testClubRepository(session, http, config, sessions), Clock.System)
}

/** For tests: club goals on [session] (goals/club-goals), set as the club through [http] against [config]'s group host. */
suspend fun testClubGoalRepository(
    session: TestSession,
    http: HttpClient,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
    clubs: ClubRepository? = null,
): ClubGoalRepository {
    val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return ClubGoalRepository(
        session.clients,
        session.db,
        ClubGoalWrites(groups),
        clubs ?: testClubRepository(session, http, config, sessions),
        Clock.System,
    )
}

/** A [VouchRepository] over [session], writing as a club through [sessions] at `host.test` (clubs/delegated-verification). */
@Suppress("LongParameterList") // The session's clients and the club writer's pieces, as the other club repositories take.
suspend fun testVouchRepository(
    session: TestSession,
    http: HttpClient,
    writer: OutboxWriter,
    outbox: OutboxProcessor,
    config: AtprotoConfig = testClubConfig(),
    sessions: GroupSessionStore = testClubSessions(session.db),
): VouchRepository {
    val oauth = OAuthClient(http, IdentityResolver(http, config), config.oauth)
    val groups = GroupSessions(checkNotNull(session.manager.restore()) { "signed in" }, sessions, oauth, http, Clock.System, Logger)
    return VouchRepository(session.clients, writer, outbox, groups, Clock.System)
}
