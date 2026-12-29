package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.HttpStatusCode
import io.ktor.utils.io.readBuffer
import kotlinx.io.readByteArray

/**
 * [did]'s public blob [cid] by `com.atproto.sync.getBlob` on their PDS, or null when [pds] names none or it doesn't answer OK. Bytes past
 * [maxBytes] are cut off one over it, so a caller can tell a blob too large. Call it on the guarded client: the PDS is a host from a DID
 * document. The PDS is untrusted, so the caller checks the bytes against the CID.
 */
internal suspend fun HttpClient.pdsBlob(pds: PdsLookup, did: Did, cid: String, maxBytes: Int): ByteArray? {
    val host = pds.pdsFor(did) ?: return null
    val response =
        get("$host/xrpc/com.atproto.sync.getBlob") {
            parameter("did", did.value)
            parameter("cid", cid)
        }
    return response.takeIf { it.status == HttpStatusCode.OK }?.bodyAsChannel()?.readBuffer(maxBytes + 1L)?.readByteArray()
}
