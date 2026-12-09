package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The app's hosted OAuth client metadata declares every scope it asks for: signing in, and acting as a club (clubs/club-hosting). */
class ClientMetadataTest : SpaceSyncFixture() {
    @Test
    fun declaresTheSignInAndClubScopes() = testApplication {
        application { appView(config, db, verifier) }
        val metadata = AtJson.parseToJsonElement(client.get("/oauth/client-metadata.json").bodyAsText()).jsonObject
        val declared = metadata.getValue("scope").jsonPrimitive.content.split(' ').toSet()
        assertTrue(declared.containsAll(OAuthClientConfig.DEFAULT_SCOPE.split(' ')), "signing in")
        assertTrue(declared.containsAll(OAuthClientConfig.CLUB_SCOPE.split(' ')), "provisionGroup and club sign-in")
        assertTrue(AtgrpScopes.PARTICIPATE in declared && AtgrpScopes.MANAGE_ADMIN in declared)
        // Signing in asks for the athlete's own scope only.
        assertTrue(AtgrpScopes.MANAGE_ADMIN !in OAuthClientConfig.DEFAULT_SCOPE)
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
}
