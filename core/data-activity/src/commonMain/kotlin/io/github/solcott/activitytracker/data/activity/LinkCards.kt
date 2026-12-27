package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.app.BskyExternalEmbed
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentLength
import io.ktor.http.contentType
import io.ktor.http.isSuccess

/** A link card's image, as its bytes and type, ready to upload as the post's thumb, and the [url] the preview names it by, to draw it. */
class LinkCardImage(val bytes: ByteArray, val mimeType: String, val url: String = "")

/** The card a Bluesky post shows for [uri]: the link preview's title, description and, when it could be fetched, its image. */
data class LinkCard(val uri: String, val title: String, val description: String, val image: LinkCardImage?)

/**
 * Reads an activity's link card from its preview page (feed/bluesky-cross-post, design D3), as Bluesky's own card fetcher would: the
 * canonical link's `og:title`, `og:description` and `og:image`, then the image. So the post shows what the activity's signed-out page shows
 * (feed/link-previews) and nothing more.
 *
 * The page is the AppView's own fixed markup (`PreviewPage`: one tag a line, attributes in one order, five entities escaped), so a few
 * lines read it; an HTML parser would read nothing more of it.
 */
@SingleIn(AppScope::class)
@Inject
class LinkCards(private val http: HttpClient, logger: Logger) {
    private val log = logger.withTag("LinkCards")

    /**
     * [uri]'s card, or null when its preview can't be read or answers the site's card (not Public, opted out, taken down): the composer
     * then shows the activity's own title with no image. A card whose image fails or is too large comes without one.
     */
    suspend fun read(uri: String): LinkCard? {
        val head = runSuspendCatching { page(uri) }.onFailure { log.d { "No preview: ${it::class.simpleName}" } }.getOrNull()
        val tags = head?.let(::metaTags)?.takeIf { it["og:type"] != SITE_TYPE && it["og:title"] != null } ?: return null
        val image = tags["og:image"]?.let { runSuspendCatching { image(it) }.getOrNull() }
        return LinkCard(uri = uri, title = tags.getValue("og:title"), description = tags["og:description"].orEmpty(), image = image)
    }

    private suspend fun page(uri: String): String? {
        val response = http.get(uri) { header(HttpHeaders.Accept, ContentType.Text.Html.toString()) }
        return if (response.status.isSuccess()) response.bodyAsText().substringBefore("</head>") else null
    }

    private suspend fun image(uri: String): LinkCardImage? {
        val response = http.get(uri)
        val type = response.contentType()?.withoutParameters()?.takeIf { response.status.isSuccess() && it.contentType == "image" }
        val fits = (response.contentLength() ?: 0) <= BskyExternalEmbed.MAX_THUMB_SIZE
        if (type == null || !fits) return null
        return response
            .bodyAsBytes()
            .takeIf { it.isNotEmpty() && it.size <= BskyExternalEmbed.MAX_THUMB_SIZE }
            ?.let { LinkCardImage(it, type.toString(), uri) }
    }

    internal companion object {
        /** `og:type` of the site's card, which the preview answers for anything not served signed out. */
        const val SITE_TYPE = "website"

        private val META = Regex("""<meta\s+(?:property|name)="([^"]+)"\s+content="([^"]*)"""")

        /** Each `<meta property|name="…" content="…">` in [head], first one winning, its content unescaped. */
        fun metaTags(head: String): Map<String, String> =
            META.findAll(head).fold(mutableMapOf()) { tags, match ->
                tags.apply { if (match.groupValues[1] !in this) put(match.groupValues[1], unescape(match.groupValues[2])) }
            }

        private fun unescape(text: String): String =
            text.replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    }
}
