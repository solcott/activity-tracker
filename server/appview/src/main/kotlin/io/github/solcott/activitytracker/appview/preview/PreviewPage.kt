package io.github.solcott.activitytracker.appview.preview

import java.security.MessageDigest
import java.util.Base64

/** A preview's image: where it is, its size and what it shows. */
internal data class PreviewImage(val url: String, val width: Int?, val height: Int?, val alt: String) {
    companion object {
        /** A drawn card's size, the large link card every platform shows whole. */
        const val CARD_WIDTH = 1200
        const val CARD_HEIGHT = 630
    }
}

/**
 * The small HTML page a shareable path answers (feed/link-previews): its head holds the Open Graph and Twitter card tags crawlers read, the
 * canonical link and `noindex`; browsers are sent on to the same path on the web app, by one fixed script (allowed by its hash, so the CSP
 * admits nothing else) and a meta refresh for browsers with scripts off. With no web app configured the body says what the link is and
 * offers nothing else.
 */
internal object PreviewPage {
    /** `og:type` per page kind. */
    enum class Kind(val ogType: String) {
        ARTICLE("article"),
        PROFILE("profile"),
        WEBSITE("website"),
    }

    /** The one script a preview page runs: go to the link the body names. */
    const val SCRIPT = "location.replace(document.getElementById('to').href)"

    /** The page's CSP: the script above by its hash and nothing else. */
    val contentSecurityPolicy: String = "default-src 'none'; script-src 'sha256-${sha256(SCRIPT)}'; frame-ancestors 'none'; base-uri 'none'"

    /**
     * The page for [text] at [url] (the canonical https link, written with the DID), with [image], sending browsers to [path] on
     * [webOrigin] when there is one.
     */
    @Suppress("LongParameterList") // What the page says, where it lives, its card and where a browser goes on to.
    fun render(text: PreviewText, url: String, image: PreviewImage, kind: Kind, webOrigin: String?, path: String): String {
        val target = webOrigin?.let { it.trimEnd('/') + path }
        val head = buildString {
            meta("charset", "utf-8")
            append("<title>").append(escape(text.title)).append("</title>\n")
            append("""<meta name="robots" content="noindex">""").append('\n')
            append("""<meta name="description" content="${escape(text.description)}">""").append('\n')
            append("""<link rel="canonical" href="${escape(url)}">""").append('\n')
            property("og:site_name", PreviewTexts.SITE_NAME)
            property("og:type", kind.ogType)
            property("og:title", text.title)
            property("og:description", text.description)
            property("og:url", url)
            property("og:image", image.url)
            image.width?.let { property("og:image:width", it.toString()) }
            image.height?.let { property("og:image:height", it.toString()) }
            property("og:image:alt", image.alt)
            named("twitter:card", "summary_large_image")
            named("twitter:title", text.title)
            named("twitter:description", text.description)
            named("twitter:image", image.url)
            named("twitter:image:alt", image.alt)
            if (target != null) {
                append("""<meta http-equiv="refresh" content="0; url=${escape(target)}">""").append('\n')
            }
        }
        val body = buildString {
            append("<h1>").append(escape(text.title)).append("</h1>\n")
            append("<p>").append(escape(text.description)).append("</p>\n")
            if (target != null) {
                append("""<p><a id="to" href="${escape(target)}">Open in ${PreviewTexts.SITE_NAME}</a></p>""").append('\n')
                append("<script>").append(SCRIPT).append("</script>\n")
            }
        }
        return "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n$head</head>\n<body>\n$body</body>\n</html>\n"
    }

    /** [text] safe inside an element or a double- or single-quoted attribute. */
    fun escape(text: String): String = buildString {
        for (c in text) {
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&#39;")
                else -> append(c)
            }
        }
    }

    private fun StringBuilder.meta(name: String, value: String) {
        append("""<meta $name="${escape(value)}">""").append('\n')
    }

    private fun StringBuilder.property(property: String, content: String) {
        append("""<meta property="$property" content="${escape(content)}">""").append('\n')
    }

    private fun StringBuilder.named(name: String, content: String) {
        append("""<meta name="$name" content="${escape(content)}">""").append('\n')
    }

    private fun sha256(text: String): String =
        Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)))
}
