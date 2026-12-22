package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.ktor.http.Url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The loopback client's ids (desktop, and web on `127.0.0.1`) spell out their scopes, so each new club scope lengthens the one that acts as
 * a club, and a group host refuses to create a club for one over [MAX_CLIENT_ID] bytes (`org.atgrp.provisionGroup`'s `clientId`).
 */
class LoopbackClientIdTest {
    private val client = OAuthClientConfig.appLoopback("http://127.0.0.1:65535/callback")

    @Test
    fun aGroupHostTakesTheIdThatActsAsAClub() {
        val size = client.groupClientId.encodeToByteArray().size
        assertTrue(size <= MAX_CLIENT_ID, "$size bytes: a group host refuses to create a club")
    }

    @Test
    fun eachIdDeclaresWhatItAsksFor() {
        assertEquals(AppScopes.DEFAULT_SCOPE, Url(client.clientId).parameters["scope"])
        assertEquals(AppScopes.CLUB_SCOPE, Url(client.groupClientId).parameters["scope"])
    }

    private companion object {
        const val MAX_CLIENT_ID = 2048
    }
}
