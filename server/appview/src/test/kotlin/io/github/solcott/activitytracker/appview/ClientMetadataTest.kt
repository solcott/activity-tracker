package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The app's hosted OAuth client metadata declares every scope it asks for: signing in, and acting as a club (clubs/club-hosting). */
class ClientMetadataTest : SpaceSyncFixture() {
    @Test
    fun declaresTheSignInAndClubScopes() = testApplication {
        application { appView(config, db, verifier) }
        val metadata = AtJson.parseToJsonElement(client.get("/oauth/client-metadata.json").bodyAsText()).jsonObject
        val declared = metadata.getValue("scope").jsonPrimitive.content.split(' ').toSet()
        assertTrue(declared.containsAll(AppScopes.DEFAULT_SCOPE.split(' ')), "signing in")
        assertTrue(declared.containsAll(AppScopes.CLUB_SCOPE.split(' ')), "provisionGroup and club sign-in")
        assertTrue(AtgrpScopes.PARTICIPATE in declared && AtgrpScopes.MANAGE_ADMIN in declared)
        // Signing in asks for the athlete's own scope only.
        assertTrue(AtgrpScopes.MANAGE_ADMIN !in AppScopes.DEFAULT_SCOPE)
    }

    @Test
    fun withPermissionSetsItDeclaresTheSetsForItsOwnServiceAndNoTransitionScope() = testApplication {
        // auth/permission-sets: the athlete set names this AppView's service as its methods' audience.
        val sets = config.copy(permissionSets = true)
        application { appView(sets, db, verifier) }
        val metadata = AtJson.parseToJsonElement(client.get("/oauth/client-metadata.json").bodyAsText()).jsonObject
        val declared = metadata.getValue("scope").jsonPrimitive.content.split(' ')

        assertTrue(declared.containsAll(AppScopes.athlete(config.serviceDid, permissionSets = true).split(' ')), "signing in")
        assertTrue(declared.containsAll(AppScopes.club(permissionSets = true).split(' ')), "the club set")
        assertTrue(declared.containsAll(AppScopes.CLUB_SCOPE.split(' ')), "a club whose host can't resolve the club set")
        assertTrue(declared.none { it.startsWith("transition:") }, declared.toString())
    }

    @Test
    fun otherAppsLinkOurSharedRecordsToTheActivityPage() = testApplication {
        val public = config.copy(publicUrl = "https://appview.example")
        application { appView(public, db, verifier) }
        val metadata = AtJson.parseToJsonElement(client.get("/oauth/client-metadata.json").bodyAsText()).jsonObject
        val clientId = metadata.getValue("client_id").jsonPrimitive.content

        // As formy-read reads any app's metadata (feed/formy-activities).
        val app = FormyClients.parse(clientId, metadata)

        assertEquals(
            "https://appview.example/profile/did%3Aplc%3Aalice/activity/3kabc",
            app.linkTo("did:plc:alice", "3kabc"),
        )
    }

    @Test
    fun webClientMetadataListsTheConfiguredOrigins() = testApplication {
        // auth/web-client: a public browser client, redirecting to each configured web origin's root.
        val public =
            config.copy(publicUrl = "https://appview.example", webOrigins = listOf("https://web.example", "https://web-dev.example"))
        application { appView(public, db, verifier) }
        val metadata = AtJson.parseToJsonElement(client.get("/oauth/web-client-metadata.json").bodyAsText()).jsonObject
        assertEquals("https://appview.example/oauth/web-client-metadata.json", metadata.getValue("client_id").jsonPrimitive.content)
        assertEquals("web", metadata.getValue("application_type").jsonPrimitive.content)
        assertEquals("none", metadata.getValue("token_endpoint_auth_method").jsonPrimitive.content)
        assertEquals("true", metadata.getValue("dpop_bound_access_tokens").jsonPrimitive.content)
        assertEquals(
            listOf("https://web.example/", "https://web-dev.example/"),
            metadata.getValue("redirect_uris").jsonArray.map { it.jsonPrimitive.content },
        )
        assertEquals(AppScopes.DECLARED_SCOPE, metadata.getValue("scope").jsonPrimitive.content)
        assertEquals(
            "https://appview.example/profile/did%3Aplc%3Aalice/activity/3kabc",
            FormyClients.parse(metadata.getValue("client_id").jsonPrimitive.content, metadata).linkTo("did:plc:alice", "3kabc"),
        )

        // The native client stays as it was.
        val native = AtJson.parseToJsonElement(client.get("/oauth/client-metadata.json").bodyAsText()).jsonObject
        assertEquals("native", native.getValue("application_type").jsonPrimitive.content)
        assertEquals(1, native.getValue("redirect_uris").jsonArray.size)
    }

    @Test
    fun noWebOriginsNoWebClient() = testApplication {
        application { appView(config, db, verifier) }
        assertEquals(HttpStatusCode.NotFound, client.get("/oauth/web-client-metadata.json").status)
    }
}
