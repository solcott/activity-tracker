package io.github.solcott.activitytracker.appview.preview

import io.github.solcott.activitytracker.app.icon.SportIconNames
import io.github.solcott.activitytracker.appview.api.PublicThumbnails
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.Views
import io.github.solcott.activitytracker.appview.boundedAsyncCache
import io.github.solcott.activitytracker.appview.getOrFetch
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.SegmentedPolyline
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.activityType
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The drawn preview images (feed/link-previews): `/preview/site.png`, and a profile's, an activity's, a segment's and a trail's card. Each
 * request builds its card from the view the XRPC query serves a viewer who isn't signed in, so a subject that stops being served answers
 * 404 at once, whatever is cached; only the drawing is kept, in memory, keyed by everything the card shows (an activity's or segment's text
 * and served line, a profile's name, handle and avatar CID), so a change draws a new one.
 */
@Suppress("LongParameterList") // The views, the drawer, avatars, sport names and the two dispatchers tests replace.
internal class PreviewImages(
    private val views: Views,
    private val segments: SegmentViews,
    private val cards: PreviewCards = PreviewCards(),
    private val avatars: PublicThumbnails? = null,
    private val names: SportNames = SportNames.bundled,
    private val drawing: CoroutineDispatcher = Dispatchers.Default,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val drawn = boundedAsyncCache<Any, ByteArray>(MAX_CARDS, CARD_TTL)

    /** The PNG at [path], or null when it names nothing the signed-out views serve. */
    @Suppress("ReturnCount") // Not a PNG path, or nothing the views serve there.
    suspend fun png(path: String): ByteArray? {
        val parts = path.removePrefix("/preview/").split('/')
        val last = parts.lastOrNull()?.takeIf { it.endsWith(PNG) }?.removeSuffix(PNG) ?: return null
        val subject = parts.dropLast(1) + last
        val card =
            when {
                subject == listOf("site") -> Keyed(PreviewCard.Site, PreviewCard.Site)
                subject.size == 2 && subject[0] == "profile" && did(subject[1]) -> runSuspendCatching { profile(subject[1]) }.getOrNull()
                subject.size == 3 && did(subject[1]) && rkey(subject[2]) -> record(subject[0], subject[1], subject[2])
                else -> null
            } ?: return null
        return drawn.getOrFetch(card.key) { withContext(drawing) { cards.png(card.card) } }
    }

    /** The card of a record path's [kind] (an activity, a segment, a trail), or null for any other kind or what isn't served. */
    private suspend fun record(kind: String, did: String, rkey: String): Keyed? =
        when (kind) {
            "activity" -> runSuspendCatching { activity(did, rkey) }.getOrNull()
            "segment" -> runSuspendCatching { segment(did, rkey) }.getOrNull()
            "trail" -> runSuspendCatching { trail(did, rkey) }.getOrNull()
            else -> null
        }

    /** A card and what identifies its drawing: the card itself, or for a profile what it was drawn from. */
    private data class Keyed(val card: PreviewCard, val key: Any)

    private data class ProfileKey(val did: String, val name: String, val handle: String, val avatarCid: String?)

    private suspend fun profile(did: String): Keyed {
        val profile = views.profile(null, did)
        val handle = "@" + profile.handle.value
        val name = profile.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: profile.handle.value
        val avatarCid = profile.avatar?.substringBefore('?')?.substringAfterLast('/')
        val key = ProfileKey(profile.did.value, name, handle, avatarCid)
        drawn.getIfPresent(key)?.let {
            return Keyed(PreviewCard.Profile(name, handle, null), key)
        }
        val avatar = avatarCid?.let { runSuspendCatching { avatarImage(profile.did, it) }.getOrNull() }
        return Keyed(PreviewCard.Profile(name, handle, avatar), key)
    }

    /** The avatar the profile serves, resized first so a huge upload is never decoded whole. */
    @Suppress("ReturnCount") // No thumbnail source, or no avatar small enough to decode.
    private suspend fun avatarImage(did: Did, cid: String): BufferedImage? {
        val source = avatars ?: return null
        val bytes =
            source.thumbnails.thumbnail(did.value, cid, AVATAR_BUCKET) { source.blobs.fetch(did, cid) }?.bytes
                ?: source.blobs.fetch(did, cid)?.takeIf { it.size <= MAX_AVATAR_BYTES && smallEnough(it) }
                ?: return null
        return withContext(io) { ImageIO.read(ByteArrayInputStream(bytes)) }
    }

    private fun smallEnough(bytes: ByteArray): Boolean =
        ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { input ->
            val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return false
            try {
                reader.input = input
                reader.getWidth(0) <= MAX_AVATAR_SIDE && reader.getHeight(0) <= MAX_AVATAR_SIDE
            } finally {
                reader.dispose()
            }
        }

    private suspend fun activity(did: String, rkey: String): Keyed {
        val activity = views.activity(null, GetActivity.Params(uri = AtUri.of(Did(did), Nsid.FEED_ACTIVITY, rkey))).activity
        val record = activity.record
        val name = activity.author.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: activity.author.handle.value
        val type = names.activityType(record.sport, record.subSport)
        val points = record.polyline?.let(TrackMath::decodePolylineOrNull).orEmpty()
        val stats =
            listOfNotNull(
                record.distance?.takeIf { it > 0 }?.let { CardStat(PreviewTexts.distance(it), "Distance") },
                (record.movingTime ?: record.elapsedTime).takeIf { it > 0 }?.let { CardStat(PreviewTexts.duration(it), "Time") },
                record.elevationGain?.takeIf { it > 0 }?.let { CardStat(PreviewTexts.elevation(it), "Elevation gain") },
            )
        val card =
            PreviewCard.Route(
                title = record.title?.trim()?.takeIf { it.isNotEmpty() } ?: type,
                byline = "$name · $type",
                stats = stats,
                lines = SegmentedPolyline.pieces(points, record.polylineGaps).filter { it.size >= 2 },
                icon = SportIconNames.of(record.activityType),
            )
        return Keyed(card, card)
    }

    private suspend fun segment(did: String, rkey: String): Keyed {
        val segment = segments.segment(null, GetSegment.Params(uri = AtUri.of(Did(did), Nsid.FEED_SEGMENT, rkey))).segment
        val sport = names.segmentSport(segment.record.sport)
        val distance = segment.distanceMeters
        val gain = segment.elevationGain
        val stats =
            listOfNotNull(
                distance.takeIf { it > 0 }?.let { CardStat(PreviewTexts.distance(it), "Distance") },
                gain?.let { CardStat(PreviewTexts.elevation(it), "Elevation gain") },
                if (distance > 0 && gain != null) CardStat(PreviewTexts.grade(gain, distance), "Average grade") else null,
            )
        val line = SegmentGeometry.decodePolyline(segment.record.line).orEmpty()
        val card =
            PreviewCard.Route(
                title = segment.name ?: segment.record.name,
                byline = "$sport segment",
                stats = stats,
                lines = listOf(line).filter { it.size >= 2 },
                icon = SportIconNames.of(ActivityType(segment.record.sport)),
            )
        return Keyed(card, card)
    }

    /** A trail's route card: its served pieces, its length and how many segment groups lie on it, as the signed-out Trail page lists. */
    private suspend fun trail(did: String, rkey: String): Keyed {
        val path = segments.path(null, GetPath.Params(uri = AtUri.of(Did(did), Nsid.FEED_PATH, rkey))).path
        val sport = path.sports.firstOrNull()
        val kind = PreviewTexts.pathKind(path.kind)
        val stats =
            listOfNotNull(
                path.lengthMeters.takeIf { it > 0 }?.let { CardStat(PreviewTexts.distance(it), "Distance") },
                path.groupCount.takeIf { it > 0 }?.let { CardStat(it.toString(), if (it == 1) "Segment" else "Segments") },
            )
        val card =
            PreviewCard.Route(
                title = path.name,
                byline = sport?.let { "${names.segmentSport(it)} ${kind.lowercase()}" } ?: kind,
                stats = stats,
                lines = path.lines.mapNotNull(SegmentGeometry::decodePolyline).filter { it.size >= 2 },
                icon = SportIconNames.of(ActivityType(sport ?: "hike")),
            )
        return Keyed(card, card)
    }

    private fun did(value: String) = DID.matches(value)

    private fun rkey(value: String) = RKEY.matches(value)

    companion object {
        private const val PNG = ".png"
        private val DID = Regex("did:[a-z]+:[A-Za-z0-9._:%-]{1,2000}")
        private val RKEY = Regex("[A-Za-z0-9._:~-]{1,512}")
        private const val MAX_CARDS = 500L
        private val CARD_TTL = 1.hours
        private const val AVATAR_BUCKET = 480
        private const val MAX_AVATAR_BYTES = 4 * 1024 * 1024
        private const val MAX_AVATAR_SIDE = 2048

        /** How long a drawn image may be kept: a crawler fetches it once a page names it, and the page's own age is far shorter. */
        const val IMAGE_MAX_AGE_S = 3600
    }
}

/** `GET /preview/…png` (feed/link-previews): 404 for anything the signed-out views don't serve. */
internal fun Route.previewImageRoutes(images: PreviewImages) {
    get("/preview/{rest...}") {
        val png = images.png(call.request.path())
        if (png == null) {
            call.respond(HttpStatusCode.NotFound)
            return@get
        }
        call.response.header(HttpHeaders.CacheControl, "public, max-age=${PreviewImages.IMAGE_MAX_AGE_S}")
        call.response.header("X-Content-Type-Options", "nosniff")
        call.respondBytes(png, ContentType.Image.PNG)
    }
}
