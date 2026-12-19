package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UpstreamPinsTest {
    private val root = createTempDirectory("upstream").toFile()

    @AfterTest fun cleanUp() = root.deleteRecursively().let {}

    private fun write(path: String, text: String) = root.resolve(path).apply { parentFile.mkdirs() }.writeText(text)

    private val event = """{"lexicon": 1, "id": "community.lexicon.calendar.event"}"""

    private fun manifest(
        sha: String = UpstreamPins.sha256(event.toByteArray()),
        digest: String = "sha256:aaa",
    ) =
        UpstreamManifest(
            sources =
                listOf(
                    UpstreamSource(
                        id = "community",
                        name = "Community",
                        repo = "https://example.test/community",
                        pin = "abc",
                        into = "lexicons/community/",
                        vendor = listOf(VendoredFile("calendar/event.json", "lexicons/community/calendar/event.json", sha)),
                    ),
                    UpstreamSource(
                        id = "group-host",
                        name = "Group host",
                        image = ImagePin("ghcr.io/example/group-host", "v1.0.0", digest = digest, pinnedIn = "docker/compose.yaml"),
                    ),
                ),
        )

    private fun stack() {
        write("lexicons/community/calendar/event.json", event)
        write("lexicons/community/README.md", "Licence")
        write("docker/compose.yaml", "services:\n  group-host:\n    image: ghcr.io/example/group-host@sha256:aaa\n")
    }

    @Test
    fun `untouched copies pass`() {
        stack()
        assertEquals(emptyList(), UpstreamPins.check(root, manifest()))
    }

    @Test
    fun `a hand edit to a vendored lexicon fails, naming the file`() {
        stack()
        write("lexicons/community/calendar/event.json", event.replace("1", "1 "))

        val findings = UpstreamPins.check(root, manifest())

        assertEquals(1, findings.size, findings.toString())
        assertTrue(findings.single().startsWith("lexicons/community/calendar/event.json: differs"), findings.single())
        assertTrue("updateUpstream" in findings.single())
    }

    @Test
    fun `a listed file that is missing fails`() {
        stack()
        root.resolve("lexicons/community/calendar/event.json").delete()

        assertTrue(UpstreamPins.check(root, manifest()).single().contains("missing"))
    }

    @Test
    fun `a lexicon added beside the vendored ones fails`() {
        stack()
        write("lexicons/community/extra.json", "{}")

        assertEquals(
            listOf("lexicons/community/extra.json: in community's vendored directory but not listed in lexicons/upstream.json"),
            UpstreamPins.check(root, manifest()),
        )
    }

    @Test
    fun `an image bumped in Compose alone fails, naming the source`() {
        stack()
        write("docker/compose.yaml", "    image: ghcr.io/example/group-host@sha256:bbb\n")

        val finding = UpstreamPins.check(root, manifest()).single()

        assertTrue(finding.startsWith("group-host:"), finding)
        assertTrue("sha256:bbb" in finding && "sha256:aaa" in finding, finding)
    }

    @Test
    fun `an image pinned by tag and digest passes`() {
        stack()
        write("docker/pds.Dockerfile", "FROM ghcr.io/example/group-host:0.4.600@sha256:aaa\n")
        val manifest =
            manifest().let { m ->
                m.copy(sources = m.sources.map { s -> s.image?.let { s.copy(image = it.copy(pinnedIn = "docker/pds.Dockerfile")) } ?: s })
            }

        assertEquals(emptyList(), UpstreamPins.check(root, manifest))
    }

    @Test
    fun `a vendored file may be excluded from the lint with a reason`() {
        stack()
        val manifest = manifest().copy(lintExclusions = listOf(LintExclusion("lexicons/community/calendar/event.json", "goat rejects it.")))

        assertEquals(emptyList(), UpstreamPins.check(root, manifest))
    }

    @Test
    fun `excluding one of ours from the lint fails, naming the file`() {
        stack()
        write("lexicons/app/activitytracker/feed/activity.json", "{}")
        val manifest =
            manifest().copy(lintExclusions = listOf(LintExclusion("lexicons/app/activitytracker/feed/activity.json", "Too strict.")))

        assertEquals(
            listOf(
                "lexicons/app/activitytracker/feed/activity.json: excluded from lintLexicons but not vendored; " +
                    "only an upstream copy may be excluded",
            ),
            UpstreamPins.check(root, manifest),
        )
    }

    @Test
    fun `an exclusion needs a reason`() {
        stack()
        val manifest = manifest().copy(lintExclusions = listOf(LintExclusion("lexicons/community/calendar/event.json", " ")))

        assertTrue(UpstreamPins.check(root, manifest).single().endsWith("without a reason"))
    }

    @Test
    fun `two sources can't vendor the same file`() {
        val file = VendoredFile("a.json", "lexicons/a.json", "0")
        assertFailsWith<IllegalArgumentException> {
            UpstreamManifest(
                sources = listOf(UpstreamSource("a", "A", vendor = listOf(file)), UpstreamSource("b", "B", vendor = listOf(file))),
            )
        }
    }

    @Test
    fun `the committed manifest is in its written form and its pins hold`() {
        val repo = File("../..").canonicalFile
        val text = repo.resolve(UpstreamManifest.PATH).readText()
        val manifest = UpstreamManifest.parse(text)

        assertEquals(text, manifest.encode(), "Rewrite lexicons/upstream.json in the form UpstreamManifest.encode() writes")
        assertEquals(emptyList(), UpstreamPins.check(repo, manifest))
    }
}
