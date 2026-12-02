package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.ClubSpaceTypes
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * `GET /img/club/{did}/{cid}` ([ClubImageUrls]): a club's current avatar (from its meta space) or cover (from its club space). Both are
 * blobs in spaces, which no PDS serves to a browser, so the AppView fetches them with its own credential ([SpaceBlobs]) and serves the
 * bytes only when they match the CID. Only a club whose meta is public has its images served; a Private club's views carry none.
 */
fun Route.clubImageRoutes(db: Database, blobs: SpaceBlobs?) {
    get("${ClubImageUrls.PATH}/{did}/{cid}") {
        val did = call.parameters["did"]?.takeIf { it.startsWith("did:") }
        val cid = call.parameters["cid"]
        val space =
            if (did == null || cid == null || blobs == null) null
            else
                db.tx { Clubs.selectAll().where { Clubs.did eq did }.singleOrNull() }
                    ?.takeIf { it[Clubs.metaPublic] }
                    ?.let { row ->
                        when (cid) {
                            row[Clubs.avatarCid] -> SpaceUri.of(Did(did), Nsid.ATGRP_META, ClubSpaceTypes.SKEY)
                            row[Clubs.coverCid] -> SpaceUri.of(Did(did), Nsid.SPACE_CLUB, ClubSpaceTypes.SKEY)
                            else -> null
                        }
                    }
        val blob =
            if (space == null || did == null || cid == null) null
            else runSuspendCatching { blobs?.fetch(space, Did(did), cid) }.getOrNull()?.takeIf { blobMatchesCid(Cid(cid), it.bytes) }
        if (blob == null) {
            call.respond(HttpStatusCode.NotFound)
            return@get
        }
        // Content-addressed and public: cacheable. Served from the AppView's own origin, so nothing uploaded may run there.
        call.response.header(HttpHeaders.CacheControl, "public, max-age=86400, immutable")
        call.response.header("X-Content-Type-Options", "nosniff")
        call.response.header("Content-Security-Policy", "default-src 'none'; sandbox")
        call.respondBytes(blob.bytes, servedImageType(blob.contentType))
    }
}
