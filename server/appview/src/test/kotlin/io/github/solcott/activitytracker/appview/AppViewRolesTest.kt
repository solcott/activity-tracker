package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.ops.AppViewRole
import io.github.solcott.activitytracker.appview.ops.WorkerLock
import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking

/** One process serves the API, the worker, or both (dev/appview-roles). */
class AppViewRolesTest {
    private val h2 = TestH2()
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(config.serviceDid, keys = { null })

    @AfterTest fun close() = h2.close()

    @Test
    fun bothRolesUnlessTheEnvironmentNamesSome() {
        assertEquals(AppViewRole.ALL, config.roles)
        assertEquals(setOf(AppViewRole.API), AppViewConfig.fromEnv(mapOf("APPVIEW_ROLES" to "api")).roles)
        assertEquals(AppViewRole.ALL, AppViewConfig.fromEnv(mapOf("APPVIEW_ROLES" to " Worker , api ")).roles)
        assertEquals(AppViewRole.ALL, AppViewConfig.fromEnv(mapOf("APPVIEW_ROLES" to " ")).roles)
        assertFailsWith<IllegalArgumentException> { AppViewConfig.fromEnv(mapOf("APPVIEW_ROLES" to "api,indexer")) }
    }

    @Test
    fun aWorkerAloneServesOnlyTheProbes() = testApplication {
        application { appView(config, h2.db, verifier, serveApi = false) }
        assertEquals(HttpStatusCode.OK, client.get("/xrpc/_health").status)
        assertEquals(HttpStatusCode.OK, client.get("/xrpc/_ready").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/.well-known/did.json").status)
        assertEquals(HttpStatusCode.NotFound, client.get("/xrpc/${ManagedSpace.CheckAccess.method.nsid}").status)
    }

    @Test
    fun anApiProcessServesClientsAndPdses() = testApplication {
        application { appView(config, h2.db, verifier) }
        assertEquals(HttpStatusCode.OK, client.get("/.well-known/did.json").status)
        // Unauthenticated, so refused, but by the route itself.
        assertFalse(client.get("/xrpc/${ManagedSpace.CheckAccess.method.nsid}").status == HttpStatusCode.NotFound)
    }

    @Test
    fun onlyPostgresHasAWorkerLockToTake() = runBlocking {
        val lock = WorkerLock.acquire("jdbc:h2:mem:roles", "sa", "") { error("never connects") }
        assertFalse(lock.held)
        lock.watch { error("nothing to lose") }
        lock.close()
    }
}
