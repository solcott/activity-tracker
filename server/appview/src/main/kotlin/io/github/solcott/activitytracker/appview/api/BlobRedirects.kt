@file:Suppress("TooManyFunctions") // One redirect per blob kind, and one origin lookup per record that may hold a photo.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.ProfileDetailRules
import io.github.solcott.activitytracker.appview.boundedCache
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityGear
import io.github.solcott.activitytracker.appview.db.ActivityMediaBlobs
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.GearItems
import io.github.solcott.activitytracker.appview.db.ModerationAccess
import io.github.solcott.activitytracker.appview.db.Origins
import io.github.solcott.activitytracker.appview.db.PathSectionMedia
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.ReportTables
import io.github.solcott.activitytracker.appview.db.likeContains
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.IMAGES
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.ImageSizes
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.isDid
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.appendPathSegments
import io.ktor.server.response.ApplicationResponse
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import java.util.concurrent.atomic.AtomicLong
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/** Avatar URLs in views point at this AppView, which redirects to the blob on the athlete's PDS ([avatarRoutes]). */
class AvatarUrls(private val publicUrl: String) {
    fun url(did: String, cid: String?): String? = cid?.let { "$publicUrl$PATH/$did/$it" }

    companion object {
        const val PATH = "/img/avatar"
    }
}

/**
 * Activity photo URLs in views point at this AppView ([mediaRoutes]). A public activity's photo redirects to the blob on the athlete's PDS;
 * a non-public one's is signed for one viewer ([privateUrl]) and served from the athlete's tier space.
 */
class MediaUrls(private val publicUrl: String, private val tokens: PrivateMediaTokens? = null) {
    fun url(did: String, cid: String): String = "$publicUrl$PATH/$did/$cid"

    /**
     * The URL [viewer] gets to a photo in a record of [visibility]: the public one for a public record, else one signed for them
     * ([privateUrl]), null with no viewer.
     */
    fun forTier(did: String, cid: String, visibility: String, viewer: Did?): String? =
        if (visibility == Visibility.PUBLIC) url(did, cid) else viewer?.let { privateUrl(did, cid, it) }

    /** [viewer]'s URL to a photo of a non-public activity; null when the AppView can't serve those (no signing key). */
    fun privateUrl(did: String, cid: String, viewer: Did): String? = tokens?.let { t ->
        URLBuilder(url(did, cid)).apply { t.params(did, cid, viewer).forEach { (k, v) -> parameters.append(k, v) } }.buildString()
    }

    companion object {
        const val PATH = "/img/media"
    }
}

/** DID → PDS URL, cached for an hour so an account that moves PDS is picked up. */
fun interface PdsLookup {
    suspend fun pdsFor(did: Did): String?
}

class ResolvingPdsLookup(private val resolver: IdentityResolver, clock: Clock = Clock.System) : PdsLookup {
    /** Bounded, since any DID can be asked for: each of an avatar's or photo's athletes. */
    private val cache = boundedCache<Did, String>(MAX_ENTRIES, TTL, clock)

    /** Each invalidation's turn by the DID it named, as in `CachingIdentityResolver`, so a lookup under way never stores a stale PDS. */
    private val invalidated = boundedCache<Did, Long>(MAX_ENTRIES, TTL, clock)
    private val invalidations = AtomicLong()

    override suspend fun pdsFor(did: Did): String? = cache.getIfPresent(did) ?: lookUp(did)

    private suspend fun lookUp(did: Did): String? {
        val started = invalidations.get()
        val pds = runSuspendCatching { resolver.resolveDid(did).pdsEndpoint }.getOrNull()?.trimEnd('/')
        if (pds != null && (invalidated.getIfPresent(did) ?: Long.MIN_VALUE) <= started) cache.put(did, pds)
        return pds
    }

    /**
     * Forgets [did]'s PDS, after an `#identity` event says its document changed (it may have moved), and keeps a lookup under way from
     * putting it back.
     */
    fun invalidate(did: Did) {
        invalidated.put(did, invalidations.incrementAndGet())
        cache.invalidate(did)
    }

    private companion object {
        val TTL = 1.hours
        const val MAX_ENTRIES = 50_000L
    }
}

/**
 * `GET /img/avatar/{did}/{cid}` redirects to `com.atproto.sync.getBlob` on the athlete's PDS. Only the athlete's current avatar is served,
 * so this can't be used to fetch arbitrary blobs. A CID names immutable content, so clients may cache the redirect.
 */
fun Route.avatarRoutes(db: Database, pds: PdsLookup, thumbnails: PublicThumbnails? = null) =
    blobRedirect(AvatarUrls.PATH, pds, thumbnails) { did, cid -> db.tx { isCurrentAvatar(did, cid) } }

/**
 * `GET /img/media/{did}/{cid}`: a photo on one of the athlete's indexed activities. On a public activity it redirects like [avatarRoutes].
 * Otherwise the URL must be signed for a viewer ([MediaUrls.privateUrl]) who may still see the activity; the AppView then fetches the photo
 * from the athlete's tier space with its own credential and serves it as private, never redirecting to the PDS.
 *
 * Both routes take a `size` ([ImageSizes]; feed/photo-thumbnails): once the request passes the same checks, the image is served resized
 * instead (public for a public image, private until the URL expires otherwise), or as without a size when it can't be.
 */
fun Route.mediaRoutes(
    db: Database,
    pds: PdsLookup,
    spaceBlobs: SpaceBlobs? = null,
    tokens: PrivateMediaTokens? = null,
    thumbnails: PublicThumbnails? = null,
) {
    blobRedirect(
        MediaUrls.PATH,
        pds,
        thumbnails,
        private = { did, cid, size -> privateMedia(db, spaceBlobs, tokens, thumbnails?.thumbnails, did, cid, size) },
    ) { did, cid ->
        db.tx { isPublicActivityMedia(did, cid) }
    }
}

/** Serves a photo of a non-public activity if the request is signed for a viewer who may see it. True if it was served. */
@Suppress("LongParameterList") // What the route checks with, then the image and the size it asks for.
private suspend fun RoutingContext.privateMedia(
    db: Database,
    blobs: SpaceBlobs?,
    tokens: PrivateMediaTokens?,
    thumbnails: PhotoThumbnails?,
    did: String,
    cid: String,
    size: Int?,
): Boolean {
    val query = call.request.queryParameters
    val signed =
        tokens?.verify(did, cid, query[PrivateMediaTokens.VIEWER], query[PrivateMediaTokens.EXPIRES], query[PrivateMediaTokens.SIGNATURE])
    val origin = signed?.let { db.tx { visibleMediaOrigin(did, cid, it.viewer) } }
    // The PDS is untrusted: serve only the bytes the record's CID names.
    val blob =
        origin
            ?.let { runSuspendCatching { blobs?.fetch(SpaceUri(it), Did(did), cid) }.getOrNull() }
            ?.takeIf { blobMatchesCid(Cid(cid), it.bytes) }
    if (signed != null && blob != null) {
        // Never cached past the URL's expiry.
        call.response.header(HttpHeaders.CacheControl, "private, max-age=${signed.expiresIn.inWholeSeconds}")
        // Resized only after every check above, from the bytes already checked against the CID (feed/photo-thumbnails).
        val thumbnail = size?.let { thumbnails?.thumbnail(did, cid, it) { blob.bytes } }
        call.response.sealImage()
        if (thumbnail != null) call.respondBytes(thumbnail.bytes, thumbnail.contentType)
        else call.respondBytes(blob.bytes, servedImageType(blob.contentType))
    }
    return blob != null
}

/**
 * Images served from the AppView's own origin, so nothing an athlete uploaded may run there: an image type or opaque bytes, never sniffed.
 */
private fun ApplicationResponse.sealImage() {
    header("X-Content-Type-Options", "nosniff")
    header("Content-Security-Policy", "default-src 'none'; sandbox")
}

/**
 * Resizing for the image routes (feed/photo-thumbnails): [thumbnails] does it, and [blobs] fetches a public image from the athlete's PDS to
 * resize, which the route would otherwise redirect to.
 */
class PublicThumbnails(val thumbnails: PhotoThumbnails, val blobs: PublicBlobs)

@Suppress("CyclomaticComplexMethod") // Each check of the request, in order, before the redirect or the resized image.
private fun Route.blobRedirect(
    path: String,
    pds: PdsLookup,
    thumbnails: PublicThumbnails?,
    private: suspend RoutingContext.(did: String, cid: String, size: Int?) -> Boolean = { _, _, _ -> false },
    isServed: suspend (did: String, cid: String) -> Boolean,
) {
    get("$path/{did}/{cid}") {
        val did = call.parameters["did"]?.takeIf { it.isDid() }
        val cid = call.parameters["cid"]?.takeIf(ProfileDetailRules::isCid)
        if (did == null || cid == null) {
            call.respond(HttpStatusCode.NotFound)
            return@get
        }
        // A size changes only how many pixels come back, never who gets them: every check below runs first, the same with or without it.
        val size = thumbnails?.let { ImageSizes.parse(call.request.queryParameters[ImageSizes.PARAM]) }
        if (!isServed(did, cid)) {
            if (!private(did, cid, size)) call.respond(HttpStatusCode.NotFound)
            return@get
        }
        val thumbnail = size?.let { thumbnails.thumbnails.thumbnail(did, cid, it) { thumbnails.blobs.fetch(Did(did), cid) } }
        if (thumbnail != null) {
            call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
            call.response.sealImage()
            call.respondBytes(thumbnail.bytes, thumbnail.contentType)
            return@get
        }
        val host = pds.pdsFor(Did(did))
        if (host == null) {
            call.respond(HttpStatusCode.NotFound)
            return@get
        }
        val target =
            URLBuilder(host)
                .apply {
                    appendPathSegments("xrpc", "com.atproto.sync.getBlob")
                    parameters.append("did", did)
                    parameters.append("cid", cid)
                }
                .buildString()
        call.response.header(HttpHeaders.CacheControl, "public, max-age=86400")
        call.respondRedirect(target, permanent = false)
    }
}

/**
 * Whether [cid] is [did]'s current avatar, while the account and its profile record are served. The route carries no viewer, so a
 * taken-down avatar is refused to everyone, the athlete included; their client shows a placeholder from the labels on their view.
 */
private fun JdbcTransaction.isCurrentAvatar(did: String, cid: String): Boolean =
    !Actors.select(Actors.did).where { (Actors.did eq did) and (Actors.avatarCid eq cid) }.empty() &&
        isAccountServedToAll(did) &&
        !isProfileTakenDown(did)

/**
 * Whether [cid] is a photo on one of [did]'s public, served activities, or of one of their public, served gear items, which anyone may
 * fetch from the PDS. Served whoever asks ([servedToAll]): signed-in clients load these with no viewer too, so an athlete's choice not to
 * be shown signed out (profile/signed-out-visibility), which keeps their pages from such viewers, doesn't apply to the photos themselves.
 */
private fun JdbcTransaction.isPublicActivityMedia(did: String, cid: String): Boolean =
    !mediaRows(did, cid) {
            (Activities.visibility eq Visibility.PUBLIC) and servedToAll(Activities.authorDid, Activities.uri, Activities.cid)
        }
        .empty() ||
        !gearPhotoRows(did, cid) {
                (GearItems.visibility eq Visibility.PUBLIC) and servedToAll(GearItems.authorDid, GearItems.uri, GearItems.cid)
            }
            .empty() ||
        isServedReportPhoto(ReportTables.TRAIL, did, cid) ||
        isServedReportPhoto(ReportTables.SITE, did, cid) ||
        isServedPathPhoto(did, cid)

/**
 * Whether [cid] is the official photo of one of [did]'s served paths ([pathServed]) or their sections (segments/path-media). Paths are
 * indexed only from the segment importer's repo and are public, so their photos redirect like a public activity's.
 */
private fun JdbcTransaction.isServedPathPhoto(did: String, cid: String): Boolean =
    !Paths.select(Paths.uri).where { (Paths.authorDid eq did) and (Paths.media.photoCid eq cid) and pathServed() }.limit(1).empty() ||
        !PathSectionMedia.join(Paths, JoinType.INNER, PathSectionMedia.pathUri, Paths.uri)
            .select(PathSectionMedia.pathUri)
            .where { (PathSectionMedia.authorDid eq did) and (PathSectionMedia.media.photoCid eq cid) and pathServed() }
            .limit(1)
            .empty()

/**
 * The tier space holding a photo [cid] of [did]'s that [viewer] may see, if there is one, or that a moderator was shown with a subject they
 * opened. A taken-down activity's photos are refused even to its athlete, as its public ones are: nothing here tells the routes apart.
 */
private fun JdbcTransaction.visibleMediaOrigin(did: String, cid: String, viewer: Did): String? =
    mediaRows(did, cid) {
            (visibleTo(viewer) or openedByModerator(viewer)) and
                servedToAll(Activities.authorDid, Activities.uri, Activities.cid) and
                (Activities.origin neq Origins.REPO)
        }
        .firstOrNull()
        ?.get(Activities.origin)
        ?: gearPhotoRows(did, cid) {
                (gearVisibleTo(viewer) or openedByModerator(viewer, gear = GearItems.uri)) and (GearItems.origin neq Origins.REPO)
            }
            .firstOrNull()
            ?.get(GearItems.origin)
        ?: threadPhotoOrigin(did, cid, viewer)

/**
 * The discussion space holding a photo [cid] on one of [did]'s club threads (clubs/club-discussions), if [viewer] may read that club's
 * discussions and is shown the thread. One route for every discussion space, publicly readable or not.
 */
private fun JdbcTransaction.threadPhotoOrigin(did: String, cid: String, viewer: Did): String? =
    threadsShownTo(viewer, ClubThreads.images, ClubThreads.origin) {
            (ClubThreads.authorDid eq did) and (ClubThreads.images like likeContains(cid))
        }
        .firstOrNull { row ->
            val images = row[ClubThreads.images]?.let { AtJson.decodeFromString(IMAGES, it) }.orEmpty()
            images.any { it.image.ref.link == cid }
        }
        ?.get(ClubThreads.origin)

/**
 * [viewer] is a moderator who opened the activity through `moderation.getSubject` within a signed URL's lifetime: the audit log
 * ([ModerationAccess]) is the grant, so the link works for them as the spec asks and stops with the URL. With [gear], the grant is for that
 * gear item instead, through an activity they opened that lists it: `getSubject` showed it with the activity, at any visibility.
 */
private fun openedByModerator(viewer: Did, gear: Column<String>? = null): Op<Boolean> {
    val since = System.currentTimeMillis() - MODERATOR_GRANT.inWholeMilliseconds
    val opened =
        if (gear == null) ModerationAccess
        else ModerationAccess.join(ActivityGear, JoinType.INNER, ModerationAccess.subjectUri, ActivityGear.activityUri)
    return exists(
        opened.select(ModerationAccess.subjectUri).where {
            (ModerationAccess.moderatorDid eq viewer.value) and
                (gear?.let { ActivityGear.gearUri eq it } ?: (ModerationAccess.subjectUri eq Activities.uri)) and
                (ModerationAccess.at greaterEq since)
        },
    )
}

/** The longest a signed photo URL lives (`PrivateMediaTokens`). */
private val MODERATOR_GRANT = 30.minutes

/** [did]'s served gear items whose photo is [cid] and that [where] admits (`gearView.photo`). */
private fun JdbcTransaction.gearPhotoRows(did: String, cid: String, where: () -> Op<Boolean>) =
    GearItems.select(GearItems.origin)
        .where {
            (GearItems.authorDid eq did) and
                (GearItems.photoCid eq cid) and
                servedToAll(GearItems.authorDid, GearItems.uri, GearItems.cid) and
                where()
        }
        .limit(1)

private fun JdbcTransaction.mediaRows(did: String, cid: String, where: () -> Op<Boolean>) =
    ActivityMediaBlobs.join(Activities, JoinType.INNER, ActivityMediaBlobs.activityUri, Activities.uri)
        .select(Activities.origin)
        .where { (ActivityMediaBlobs.authorDid eq did) and (ActivityMediaBlobs.cid eq cid) and where() }
        .limit(1)
