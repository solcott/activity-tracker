package io.github.solcott.activitytracker.appview.preview

import io.github.solcott.activitytracker.appview.api.PublicThumbnails
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.Views
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.ImageSizes
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaInstant

/** A built preview: what it says and shows, and its canonical path (written with the DID). */
internal data class Preview(val text: PreviewText, val image: PreviewImage, val kind: PreviewPage.Kind, val path: String)

/**
 * Link previews for the shareable paths (feed/link-previews). Every preview is built from the view the XRPC query serves a viewer who isn't
 * signed in (`viewer = null`), so it follows the signed-out rules and adds none; whatever that view doesn't serve, for any reason (not
 * public, opted out, taken down, unserved, missing, or a failure), gets the site's card, the same page apart from `og:url`.
 */
@Suppress("TooManyFunctions") // One per page kind and what each needs.
internal class Previews(
    private val views: Views,
    private val segments: SegmentViews,
    private val publicUrl: String,
    private val webOrigin: String?,
    private val names: SportNames = SportNames.bundled,
) {
    /** The page for [path] as requested. */
    suspend fun page(path: String): String {
        val preview = PreviewPath.parse(path)?.let { parsed -> runSuspendCatching { build(parsed) }.getOrNull() }
        return if (preview != null) {
            PreviewPage.render(preview.text, publicUrl + preview.path, preview.image, preview.kind, webOrigin, preview.path)
        } else {
            siteCard(path)
        }
    }

    /** The site's card at [path]: the same for every path but `og:url` and where a browser goes. */
    fun siteCard(path: String): String =
        PreviewPage.render(PreviewTexts.site, publicUrl + path, siteImage, PreviewPage.Kind.WEBSITE, webOrigin, path)

    /** The preview for [path], or null when the signed-out views serve none. */
    suspend fun build(path: PreviewPath): Preview? =
        when (path) {
            is PreviewPath.Profile -> profile(path.actor)
            is PreviewPath.Activity -> activity(path.actor, path.rkey)
            is PreviewPath.Post -> post(path.actor, path.rkey)
            is PreviewPath.Segment -> segment(path.did, path.rkey)
            is PreviewPath.Trail -> trail(path.actor, path.rkey)
        }

    private val siteImage =
        PreviewImage("$publicUrl/preview/site.png", PreviewImage.CARD_WIDTH, PreviewImage.CARD_HEIGHT, PreviewTexts.SITE_NAME)

    private suspend fun didOf(actor: String): Did = views.profile(null, actor).did

    private suspend fun profile(actor: String): Preview {
        val profile = views.profile(null, actor)
        val text = PreviewTexts.profile(profile.displayName, profile.handle.value, profile.description)
        val did = profile.did.value
        return Preview(text, card("/preview/profile/$did.png", profile.avatar, text.imageAlt), PreviewPage.Kind.PROFILE, "/profile/$did")
    }

    private suspend fun activity(actor: String, rkey: String): Preview {
        val did = didOf(actor)
        val activity = views.activity(null, GetActivity.Params(uri = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey))).activity
        val record = activity.record
        val photo = activity.media.orEmpty().filterIsInstance<ActivityMediaView.Image>().firstOrNull()
        val text =
            PreviewTexts.activity(
                name = nameOf(activity.author),
                type = names.activityType(record.sport, record.subSport),
                title = record.title,
                distanceMeters = record.distance,
                seconds = record.movingTime ?: record.elapsedTime,
                date = localDate(activity),
                photo = photo != null,
                photoAlt = photo?.alt,
            )
        val image =
            photo?.let(::photoImage)?.copy(alt = text.imageAlt)
                ?: card("/preview/activity/$did/$rkey.png", activity.cid.value, text.imageAlt)
        return Preview(text, image, PreviewPage.Kind.ARTICLE, "/profile/$did/activity/$rkey")
    }

    private suspend fun post(actor: String, rkey: String): Preview {
        val did = didOf(actor)
        val post = views.post(null, GetPost.Params(uri = AtUri.of(did, Nsid.FEED_POST, rkey))).post
        val text = PreviewTexts.post(nameOf(post.author), post.text.orEmpty())
        val image = card("/preview/profile/$did.png", post.author.avatar, text.imageAlt)
        return Preview(text, image, PreviewPage.Kind.ARTICLE, "/profile/$did/post/$rkey")
    }

    private suspend fun segment(did: String, rkey: String): Preview {
        val segment = segments.segment(null, GetSegment.Params(uri = AtUri.of(Did(did), Nsid.FEED_SEGMENT, rkey))).segment
        val name = segment.name ?: segment.record.name
        val text = PreviewTexts.segment(name, names.segmentSport(segment.record.sport), segment.distanceMeters, segment.elevationGain)
        // A handed-off segment's old URI serves its successor: the preview names the one served.
        val served = segment.uri
        val image = card("/preview/segment/${served.authority}/${served.rkey}.png", segment.cid.value, text.imageAlt)
        return Preview(text, image, PreviewPage.Kind.ARTICLE, "/segment/${served.authority}/${served.rkey}")
    }

    private suspend fun trail(actor: String, rkey: String): Preview {
        // A trail is the segment importer's, the same for every viewer (segments/segment-paths): its DID needs no profile behind it.
        val did = if (actor.startsWith("did:")) Did(actor) else didOf(actor)
        val path = segments.path(null, GetPath.Params(uri = AtUri.of(did, Nsid.FEED_PATH, rkey))).path
        val text =
            PreviewTexts.trail(
                name = path.name,
                kind = PreviewTexts.pathKind(path.kind),
                sport = path.sports.firstOrNull()?.let(names::segmentSport),
                distanceMeters = path.lengthMeters,
                segments = path.groupCount,
            )
        // Its official photo when it has one (segments/path-media), else its route card.
        val photo = path.photo?.image
        val image =
            photo?.let(::photoImage)?.copy(alt = photo.alt?.trim()?.takeIf { it.isNotEmpty() } ?: "Photo of ${path.name}")
                ?: card("/preview/trail/$did/$rkey.png", path.cid.value, text.imageAlt)
        return Preview(text, image, PreviewPage.Kind.ARTICLE, "/trail/$did/$rkey")
    }

    /** A drawn card at [path] on this host, its URL changing with [version] so a crawler fetches it again after a change. */
    private fun card(path: String, version: String?, alt: String): PreviewImage {
        val query = version?.let { "?v=" + Integer.toHexString(it.hashCode()) }.orEmpty()
        return PreviewImage(publicUrl + path + query, PreviewImage.CARD_WIDTH, PreviewImage.CARD_HEIGHT, alt)
    }

    /** A photo at the largest thumbnail the image route makes, its size from its aspect ratio when it has one. */
    private fun photoImage(photo: ActivityMediaView.Image): PreviewImage {
        val bucket = ImageSizes.BUCKETS.last()
        val separator = if ('?' in photo.fullsize) '&' else '?'
        val url = "${photo.fullsize}$separator${ImageSizes.PARAM}=$bucket"
        val ratio = photo.aspectRatio
        val (width, height) =
            when {
                ratio == null || ratio.width <= 0 || ratio.height <= 0 -> null to null
                ratio.width >= ratio.height -> (bucket * ratio.width / ratio.height).toInt() to bucket
                else -> bucket to (bucket * ratio.height / ratio.width).toInt()
            }
        return PreviewImage(url, width, height, "")
    }

    private fun nameOf(author: ProfileViewBasic): String = author.displayName?.trim()?.takeIf { it.isNotEmpty() } ?: author.handle.value

    /** The day it started where it started; `startedAt` is already the day's start when its Start time is narrower. */
    private fun localDate(activity: ActivityView): LocalDate {
        val offset = (activity.record.utcOffset ?: 0).minutes
        return LocalDate.ofInstant((activity.record.startedAt + offset).toJavaInstant(), ZoneOffset.UTC)
    }
}

/**
 * Both halves of link previews (feed/link-previews): the card pages for the shareable paths and their images, over the views the signed-out
 * pages are served from, sending browsers on to [webOrigin].
 */
internal fun Route.linkPreviewRoutes(
    views: Views,
    segments: SegmentViews,
    publicUrl: String,
    webOrigin: String?,
    avatars: PublicThumbnails?,
) {
    previewRoutes(Previews(views, segments, publicUrl, webOrigin))
    previewImageRoutes(PreviewImages(views, segments, avatars = avatars))
}

/**
 * The shareable paths' preview pages (feed/link-previews); anything under `/profile/`, `/segment/` or `/trail/` that isn't one gets the
 * site's card.
 */
internal fun Route.previewRoutes(previews: Previews) {
    val answer: suspend RoutingContext.() -> Unit = {
        val path = call.request.path()
        call.response.header("Content-Security-Policy", PreviewPage.contentSecurityPolicy)
        call.response.header(HttpHeaders.CacheControl, "public, max-age=$PAGE_MAX_AGE_S")
        call.respondText(previews.page(path), ContentType.Text.Html.withParameter("charset", "utf-8"))
    }
    get("/profile/{rest...}", answer)
    get("/segment/{rest...}", answer)
    get("/trail/{rest...}", answer)
}

/** How long a preview page may be kept: a subject that stops being served stops showing within it. */
internal const val PAGE_MAX_AGE_S = 600
