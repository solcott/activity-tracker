package io.github.solcott.activitytracker.appview.preview

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PreviewPageTest {
    private val text = PreviewText("Morning \"run\"", "Alice's run · 12.4 km", "Route of it")
    private val image = PreviewImage("https://av.example/preview/activity/did:plc:abc/3kx.png", 1200, 630, "Route of it")
    private val url = "https://av.example/profile/did:plc:abc/activity/3kx"
    private val path = "/profile/did:plc:abc/activity/3kx"

    private fun tags(html: String): Map<String, String> =
        Regex("""<meta (?:property|name)="([^"]+)" content="([^"]*)">""").findAll(html).associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun `the head carries every preview tag`() {
        val html = PreviewPage.render(text, url, image, PreviewPage.Kind.ARTICLE, "https://web.example", path)
        val tags = tags(html)
        assertEquals("Morning &quot;run&quot;", tags["og:title"])
        assertEquals("Alice&#39;s run · 12.4 km", tags["og:description"])
        assertEquals(url, tags["og:url"])
        assertEquals(image.url, tags["og:image"])
        assertEquals("1200", tags["og:image:width"])
        assertEquals("630", tags["og:image:height"])
        assertEquals("Route of it", tags["og:image:alt"])
        assertEquals("Activity Tracker", tags["og:site_name"])
        assertEquals("article", tags["og:type"])
        assertEquals("summary_large_image", tags["twitter:card"])
        assertEquals("noindex", tags["robots"])
        assertContains(html, """<link rel="canonical" href="$url">""")
    }

    @Test
    fun `browsers are sent to the same path on the web app`() {
        val html = PreviewPage.render(text, url, image, PreviewPage.Kind.ARTICLE, "https://web.example/", path)
        assertContains(html, """<meta http-equiv="refresh" content="0; url=https://web.example$path">""")
        assertContains(html, """<a id="to" href="https://web.example$path">""")
        assertContains(html, "<script>${PreviewPage.SCRIPT}</script>")
    }

    @Test
    fun `with no web app the page only says what the link is`() {
        val html = PreviewPage.render(text, url, image, PreviewPage.Kind.ARTICLE, null, path)
        assertFalse(html.contains("refresh"))
        assertFalse(html.contains("<script"))
        assertFalse(html.contains("<a "))
        assertContains(html, "<h1>Morning &quot;run&quot;</h1>")
    }

    @Test
    fun `the CSP admits only the fixed script`() {
        assertContains(PreviewPage.contentSecurityPolicy, "default-src 'none'")
        assertContains(PreviewPage.contentSecurityPolicy, "script-src 'sha256-")
    }
}
