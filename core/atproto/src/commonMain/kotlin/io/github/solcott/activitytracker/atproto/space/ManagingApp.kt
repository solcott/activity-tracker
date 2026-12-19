package io.github.solcott.activitytracker.atproto.space

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.atproto.DidDocument
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

/** An app's AppView as managing app of spaces: the id a space's `managingAppPolicy` names, which the PDS resolves to call `checkAccess`. */
object ManagingApp {
    const val SERVICE_TYPE = "AtprotoSpaceService"

    /**
     * The managing-app id (`<service DID>#<fragment>`) from the DID document the AppView at [appViewUrl] serves, whose [SERVICE_TYPE]
     * service is [fragment] (the app's is `MANAGING_APP_FRAGMENT`, in `:core-data-base`). Taken from the document, not from the URL or the
     * client's audience: the web client reaches the AppView at a localhost address the PDS can't resolve, while the document always names
     * the AppView's public service DID.
     */
    suspend fun resolve(http: HttpClient, appViewUrl: String, fragment: String): String {
        val response = http.get("${appViewUrl.trimEnd('/')}/.well-known/did.json")
        if (!response.status.isSuccess()) throw ManagingAppException("AppView DID document: ${response.status}")
        val doc = AtJson.decodeFromString(DidDocument.serializer(), response.bodyAsText())
        val id = "${doc.id}#$fragment"
        if (doc.service.none { (it.id == "#$fragment" || it.id == id) && it.type == SERVICE_TYPE }) {
            throw ManagingAppException("AppView ${doc.id} lists no $SERVICE_TYPE #$fragment")
        }
        return id
    }
}

class ManagingAppException(message: String) : Exception(message)
