package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The upstream watch over recorded upstream trees and answers (shapes as Tangled, GitHub and PLC gave them in December 2026). */
class UpstreamCheckTest {
    private val root = createTempDirectory("upstream-check").toFile()

    @AfterTest fun cleanUp() = root.deleteRecursively().let {}

    /** Repositories by URL, each a map of commit to its files; "HEAD" is the default branch's head. */
    private class FakeGit(val repos: Map<String, Map<String, Map<String, String>>>) : UpstreamGit {
        override fun snapshot(repo: String, commit: String?, paths: List<String>): RepoSnapshot {
            val commits = repos[repo] ?: throw IOException("$repo: connection refused")
            val id = commit ?: commits.getValue("HEAD").getValue(".commit")
            val files = commits[id] ?: throw IOException("$repo has no commit $id")
            val under = files.filterKeys { path ->
                path != ".commit" && paths.any { if (it.endsWith("/")) path.startsWith(it) else path == it }
            }
            // Blob ids are the content, so equal files compare equal.
            return RepoSnapshot(id, under.mapValues { it.value }) { it.encodeToByteArray() }
        }
    }

    private fun http(vararg answers: Pair<String, HttpAnswer>) = UpstreamHttp { url -> answers.toMap()[url] ?: HttpAnswer(404, "") }

    private val event =
        """
        |{"lexicon": 1, "id": "community.lexicon.calendar.event", "defs": {"main": {"type": "record", "key": "tid",
        |"record": {"type": "object", "required": ["name"], "properties": {"name": {"type": "string"}}}}}}
        """
            .trimMargin()
    private val eventWithPlace =
        event.replace("""{"name": {"type": "string"}}""", """{"name": {"type": "string"}, "place": {"type": "string"}}""")
    private val place = """{"lexicon": 1, "id": "community.lexicon.location.place", "defs": {}}"""

    private val community = "https://tangled.org/lexicon.community/lexicons"

    private fun source(id: String = "lexicon-community", reviewed: String? = null, pullRequests: Boolean = false) =
        UpstreamSource(
            id = id,
            name = id,
            repo = community,
            pin = "pin",
            reviewed = reviewed,
            vendor = listOf(VendoredFile("community/lexicon/calendar/event.json", "lexicons/community/lexicon/calendar/event.json", "")),
            watch = Watch(paths = listOf("community/lexicon/"), newFiles = true, pullRequests = pullRequests),
        )

    private fun vendor(text: String = event) =
        root.resolve("lexicons/community/lexicon/calendar/event.json").apply { parentFile.mkdirs() }.writeText(text)

    private fun git(vararg commits: Pair<String, Map<String, String>>, head: String) =
        FakeGit(mapOf(community to commits.toMap() + ("HEAD" to mapOf(".commit" to head))))

    @Test
    fun `a new optional field upstream is reported as additive, linking the change, and a new lexicon as new`() {
        vendor()
        val git =
            git(
                "pin" to mapOf("community/lexicon/calendar/event.json" to event),
                "next" to
                    mapOf("community/lexicon/calendar/event.json" to eventWithPlace, "community/lexicon/location/place.json" to place),
                head = "next",
            )
        val report = UpstreamCheck(root, git, http()).check(source())
        val changed = report.changed.single().text
        assertTrue("**additive**" in changed && "$community/compare/pin...next" in changed, changed)
        assertTrue(report.added.single().text.startsWith("`community.lexicon.location.place`"), report.added.toString())
        assertTrue(report.mismatches.isEmpty())
    }

    @Test
    fun `nothing past the pin reports nothing`() {
        vendor()
        val report =
            UpstreamCheck(root, git("pin" to mapOf("community/lexicon/calendar/event.json" to event), head = "pin"), http()).check(source())
        assertTrue(report.isEmpty, report.markdown())
    }

    @Test
    fun `a reviewed state hides what came before it and not what came after`() {
        vendor()
        val later = eventWithPlace.replace(""""name"]""", """"name", "place"]""")
        val commits =
            arrayOf(
                "pin" to mapOf("community/lexicon/calendar/event.json" to event),
                "seen" to mapOf("community/lexicon/calendar/event.json" to eventWithPlace),
            )
        assertTrue(UpstreamCheck(root, git(*commits, head = "seen"), http()).check(source(reviewed = "seen")).isEmpty)
        val report =
            UpstreamCheck(root, git(*commits, "after" to mapOf("community/lexicon/calendar/event.json" to later), head = "after"), http())
                .check(source(reviewed = "seen"))
        val changed = report.changed.single().text
        assertTrue("**breaking**" in changed && "compare/seen...after" in changed, changed)
    }

    @Test
    fun `a copy that differs from its pin is listed first`() {
        vendor(eventWithPlace)
        val git =
            git(
                "pin" to mapOf("community/lexicon/calendar/event.json" to event),
                "next" to mapOf("community/lexicon/calendar/event.json" to event.replace("event", "Event")),
                head = "next",
            )
        val report = UpstreamCheck(root, git, http()).check(source())
        assertEquals(1, report.mismatches.size)
        val markdown = report.markdown()
        assertTrue(markdown.indexOf("doesn't match") < markdown.indexOf("Changed upstream lexicons"), markdown)
    }

    @Test
    fun `a source that can't be reached is listed as unchecked and the rest are still reported`() {
        vendor()
        val git =
            git(
                "pin" to mapOf("community/lexicon/calendar/event.json" to event),
                "next" to mapOf("community/lexicon/calendar/event.json" to eventWithPlace),
                head = "next",
            )
        val down = source("tangled-down").copy(repo = "https://tangled.org/down/repo", vendor = emptyList())
        val report = UpstreamCheck(root, git, http()).run(UpstreamManifest(sources = listOf(down, source())))
        assertTrue(
            report.unchecked.single().text.startsWith("**tangled-down**: https://tangled.org/down/repo: connection refused"),
            report.unchecked.toString(),
        )
        assertEquals(1, report.changed.size)
    }

    @Test
    fun `open pull requests on Tangled list their title, author, link, merge date and whether they touch a vendored file`() {
        vendor()
        val did = "did:plc:g5niz7yav7io2erxaoyef5dn"
        val encoded = "did%3Aplc%3Ag5niz7yav7io2erxaoyef5dn"
        val knot = "https://knot.lexicon.garden"
        val vendored = "community/lexicon/calendar/event.json"
        val answers =
            http(
                "$community/info/refs?service=git-upload-pack" to
                    HttpAnswer(307, "", "https://knot.lexicon.garden/$did/info/refs?service=git-upload-pack"),
                "https://api.tangled.org/xrpc/org.tangled.repo.listPulls?subject=$encoded&status=open&limit=100" to
                    HttpAnswer(
                        200,
                        """{"items": [
                          {"author": "did:plc:author1", "uri": "at://$did/org.tangled.track.ticket/22", "state": "open",
                           "value": {"title": {"text": "Add community.lexicon.story"}, "body": {"text": "Stories.\n\n**Do not merge before 4 January 2027.**"}}},
                          {"author": "did:plc:author2", "uri": "at://$did/org.tangled.track.ticket/23",
                           "value": {"title": {"text": "Change calendar.event"}, "body": {"text": "Adds a field."}}}],
                         "total": 2}""",
                    ),
                "https://plc.directory/$did" to
                    HttpAnswer(200, """{"service": [{"id": "#atproto_pds", "serviceEndpoint": "https://knot.lexicon.garden"}]}"""),
                "https://plc.directory/did:plc:author1" to HttpAnswer(200, """{"alsoKnownAs": ["at://alice.example"], "service": []}"""),
                "$knot/xrpc/com.atproto.repo.listRecords?repo=$encoded&collection=org.tangled.review.patch&limit=100" to
                    HttpAnswer(
                        200,
                        """{"records": [
                          {"value": {"ticket": "22", "createdAt": "2026-12-01T00:00:00Z", "base": {"oid": "b1"}, "head": {"oid": "h1"}}},
                          {"value": {"ticket": "23", "createdAt": "2026-12-01T00:00:00Z", "base": {"oid": "b0"}, "head": {"oid": "h0"}}},
                          {"value": {"ticket": "23", "createdAt": "2026-12-15T00:00:00Z",
                           "base": {"oid": "b2"}, "head": {"oid": "h2"}}}]}""",
                    ),
                "$knot/xrpc/org.tangled.git.getDiff?repo=$encoded&base=b1&head=h1" to
                    HttpAnswer(200, """{"diffs": [{"lhsSrc": {"path": ""}, "rhsSrc": {"path": "community/lexicon/story/story.json"}}]}"""),
                "$knot/xrpc/org.tangled.git.getDiff?repo=$encoded&base=b2&head=h2" to
                    HttpAnswer(
                        200,
                        """{"diffs": [{"lhsSrc": {"path": "$vendored"}, "rhsSrc": {"path": "$vendored"}}]}""",
                    ),
            )
        val git = git("pin" to mapOf("community/lexicon/calendar/event.json" to event), head = "pin")
        val (story, change) = UpstreamCheck(root, git, answers).check(source(pullRequests = true)).pullRequests.map { it.text }
        assertEquals(
            "lexicon-community [#22 Add community.lexicon.story]($community/pulls/22) by alice.example, not before 4 January 2027, " +
                "touches a watched path",
            story,
        )
        assertTrue(
            "by did:plc:author2" in change && "**touches a vendored file**: `community/lexicon/calendar/event.json`" in change,
            change,
        )
    }

    @Test
    fun `releases after the pinned one are listed newest first with their notes, prereleases aside`() {
        val api = "https://api.github.com/repos/bluesky-social/group-host/releases"
        val answers =
            http(
                "$api?per_page=30" to
                    HttpAnswer(
                        200,
                        """[{"tag_name": "v0.11.0", "html_url": "https://github.com/bluesky-social/group-host/releases/tag/v0.11.0", "published_at": "2026-12-01T00:00:00Z"},
                            {"tag_name": "v0.12.0-rc1", "prerelease": true, "html_url": "x", "published_at": "2026-12-10T00:00:00Z"},
                            {"tag_name": "v0.10.1", "html_url": "https://github.com/bluesky-social/group-host/releases/tag/v0.10.1", "published_at": "2026-11-15T00:00:00Z"},
                            {"tag_name": "v0.10.0", "html_url": "y", "published_at": "2026-11-01T00:00:00Z"}]""",
                    ),
            )
        val source =
            UpstreamSource(
                id = "group-host",
                name = "Group host",
                repo = "https://github.com/bluesky-social/group-host",
                image = ImagePin("ghcr.io/bluesky-social/group-host", "v0.10.0", digest = "sha256:0", pinnedIn = "docker/compose.yaml"),
                watch = Watch(releases = true),
            )
        val releases = UpstreamCheck(root, FakeGit(emptyMap()), answers).check(source).releases.map { it.key }
        assertEquals(listOf("release:group-host@v0.11.0", "release:group-host@v0.10.1"), releases)
    }

    @Test
    fun `a repository with no releases reports its newer version tags, linking its changelog`() {
        val api = "https://api.github.com/repos/bluesky-social/pds"
        val answers =
            http(
                "$api/releases?per_page=30" to HttpAnswer(200, "[]"),
                "$api/contents/CHANGELOG.md" to HttpAnswer(200, "{}"),
                "$api/tags?per_page=30" to HttpAnswer(200, """[{"name": "v0.4.7001"}, {"name": "v0.4.600"}, {"name": "v0.4.599"}]"""),
            )
        val source =
            UpstreamSource(
                id = "pds",
                name = "PDS",
                repo = "https://github.com/bluesky-social/pds",
                image = ImagePin("ghcr.io/bluesky-social/pds", "v0.4.600", digest = "sha256:0", pinnedIn = "docker/pds.Dockerfile"),
                watch = Watch(releases = true),
            )
        val release = UpstreamCheck(root, FakeGit(emptyMap()), answers).check(source).releases.single().text
        assertEquals("pds [v0.4.7001](https://github.com/bluesky-social/pds/blob/v0.4.7001/CHANGELOG.md), pinned v0.4.600", release)
    }

    @Test
    fun `an image built from a commit reports the tags ahead of that commit, whatever their numbers`() {
        val api = "https://api.github.com/repos/bluesky-social/pds"
        val answers =
            http(
                "$api/releases?per_page=30" to HttpAnswer(200, "[]"),
                "$api/tags?per_page=30" to HttpAnswer(200, """[{"name": "v0.4.7001"}, {"name": "v0.4.5069"}, {"name": "v0.4.5051"}]"""),
                "$api/compare/f3ce8887...v0.4.7001" to HttpAnswer(200, """{"status": "ahead"}"""),
                "$api/compare/f3ce8887...v0.4.5069" to HttpAnswer(200, """{"status": "behind"}"""),
            )
        val source =
            UpstreamSource(
                id = "pds",
                name = "PDS",
                repo = "https://github.com/bluesky-social/pds",
                image = ImagePin("ghcr.io/bluesky-social/pds", "v0.4.600", "f3ce8887", "sha256:0", "docker/pds.Dockerfile"),
                watch = Watch(releases = true),
            )
        val releases = UpstreamCheck(root, FakeGit(emptyMap()), answers).check(source).releases.map { it.key }
        assertEquals(listOf("release:pds@v0.4.7001"), releases)
    }

    private val site = "https://github.com/bluesky-social/atproto-website"
    private val guideDir = "src/app/[locale]/guides/product-guidelines/"

    private fun guideSource() =
        UpstreamSource(
            id = "guide-product-guidelines",
            name = "Product guidelines",
            repo = site,
            pin = "pin",
            guide = GuidePin("https://atproto.com/guides/product-guidelines", "${guideDir}en.mdx"),
            watch = Watch(paths = listOf(guideDir)),
        )

    @Test
    fun `a guide whose source changed is listed with the page and the change, and a translation alone is not`() {
        val pin = mapOf("${guideDir}en.mdx" to "Guidelines", "${guideDir}ja.mdx" to "ガイド")
        val translated =
            FakeGit(mapOf(site to mapOf("pin" to pin, "t" to pin + ("${guideDir}ja.mdx" to "ガイドライン"), "HEAD" to mapOf(".commit" to "t"))))
        assertTrue(UpstreamCheck(root, translated, http()).check(guideSource()).isEmpty)
        val edited =
            FakeGit(
                mapOf(
                    site to mapOf("pin" to pin, "e" to pin + ("${guideDir}en.mdx" to "New guidelines"), "HEAD" to mapOf(".commit" to "e")),
                ),
            )
        val guide = UpstreamCheck(root, edited, http()).check(guideSource()).guides.single().text
        assertEquals(
            "[Product guidelines](https://atproto.com/guides/product-guidelines): source changed, [the change]($site/compare/pin...e)",
            guide,
        )
    }

    @Test
    fun `a guide without a source compares its main text, so navigation changes don't count`() {
        fun page(nav: String, text: String) =
            "<html><body><nav>$nav</nav><main><h1>Guide</h1>\n<p>$text</p></main><footer>$nav</footer></body></html>"
        val url = "https://atproto.com/guides/x"
        val source =
            UpstreamSource(
                id = "guide-x",
                name = "X",
                guide = GuidePin(url, contentSha256 = UpstreamCheck.mainTextSha256(page("Home", "Text"))),
            )
        assertTrue(UpstreamCheck(root, FakeGit(emptyMap()), http(url to HttpAnswer(200, page("Home Blog", "Text")))).check(source).isEmpty)
        val changed = UpstreamCheck(root, FakeGit(emptyMap()), http(url to HttpAnswer(200, page("Home", "New text")))).check(source)
        assertEquals(1, changed.guides.size)
    }

    @Test
    fun `the report keeps each item's key, so the next run can tell what is new`() {
        val report =
            UpstreamReport(
                changed = listOf(UpstreamReport.Item("changed:a@1", "a")),
                unchecked = listOf(UpstreamReport.Item("unchecked:b", "b")),
            )
        assertEquals(setOf("changed:a@1", "unchecked:b"), UpstreamReport.keysIn(report.markdown()))
        assertTrue(UpstreamReport(unchecked = report.unchecked).isEmpty)
    }

    @Test
    fun `a bump copies the files verbatim and rewrites the pin and hashes`() {
        vendor()
        val manifest = UpstreamManifest(sources = listOf(source(reviewed = "seen")))
        val git = git("pin" to emptyMap(), "next" to mapOf("community/lexicon/calendar/event.json" to eventWithPlace), head = "next")
        val updated = UpstreamUpdate(root, git, http()).run(manifest, "lexicon-community", null).source("lexicon-community")
        val copy = File(root, "lexicons/community/lexicon/calendar/event.json")
        assertEquals(eventWithPlace, copy.readText())
        assertEquals("next", updated.pin)
        assertEquals(null, updated.reviewed)
        assertEquals(UpstreamPins.sha256(copy), updated.vendor.single().sha256)
    }
}
