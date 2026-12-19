package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.net.URLClassLoader
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LexiconSetTest {
    private val dir: File = createTempDirectory("lexicons").toFile()

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    @Test
    fun `every lexicon in the repo parses and every ref resolves`() {
        val overrides =
            Overrides.load(
                File("../../core/lexicon/lexicon-overrides.json"),
                listOf(File("../../core/lexicon-atproto/lexicon-overrides.json")),
            )
        val lexicons = LexiconSet.load(File("../../lexicons"))

        assertTrue(lexicons.docs.size > 100, "${lexicons.docs.size} lexicons")
        assertEquals(emptyList(), lexicons.problems(overrides.externalDefs.keys))
    }

    @Test
    fun `a dangling ref and an id that doesn't match its path are problems`() {
        dir.resolve("com/example/like.json")
            .apply { parentFile.mkdirs() }
            .writeText(
                """{"lexicon": 1, "id": "com.example.likes", "defs": {"main": {"type": "object", "properties": {
                    "subject": {"type": "ref", "ref": "com.example.defs#gone"}}}}}""",
            )

        assertEquals(
            listOf(
                "com/example/like.json: id com.example.likes doesn't match its path (com.example.like)",
                "com/example/like.json#main: no def com.example.defs#gone",
            ),
            LexiconSet.load(dir).problems(emptySet()),
        )
    }

    @Test
    fun `a list of strings holding something else names the file`() {
        dir.resolve("com/example/colors.json")
            .apply { parentFile.mkdirs() }
            .writeText("""{"lexicon": 1, "id": "com.example.colors", "defs": {"main": {"type": "string", "knownValues": ["red", 2]}}}""")

        val error = assertFailsWith<LexiconParseException> { LexiconSet.load(dir) }
        assertEquals("com/example/colors.json#main: knownValues holds 2, not a string", error.message)
    }

    @Test
    fun `the class scan reads a folder whose path has a plus`() {
        val pkg = "io.github.solcott.activitytracker.tools.lexicon.fixture"
        val path = pkg.replace('.', '/') + "/Colors.class"
        val folder = dir.resolve("a+b")
        folder.resolve(path).apply { parentFile.mkdirs() }.writeBytes(javaClass.classLoader.getResource(path)!!.readBytes())

        val names = URLClassLoader(arrayOf(folder.toURI().toURL()), null).use { ClasspathScan.classNames(pkg, it) }

        assertEquals(listOf("$pkg.Colors"), names)
    }

    @Test
    fun `refs are read relative to their lexicon`() {
        assertEquals(DefId("com.example.thing", "circle"), DefId.of("#circle", "com.example.thing"))
        assertEquals(DefId("com.example.thing", "main"), DefId.of("com.example.thing", "com.example.other"))
        assertEquals("com.example.thing", DefId.parse("com.example.thing#main").toString())
    }
}
