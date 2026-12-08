package io.github.solcott.activitytracker.data

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Holds the data layer's domains to one order (dev/module-boundaries): a file may import another domain's declarations only from a lower
 * layer, whether the domain is in `:core-data` or in a module beneath it (`:core-data-feedstate`, `-auth`, `-moderation`, `-recording`).
 * Imports are resolved against those modules' own top-level declarations, since packages are split across modules (`data.activity` is also
 * in `:core-data-base`): an import that resolves elsewhere is not a domain edge.
 */
class DomainLayersTest {
    @Test
    fun domainsImportOnlyFromLowerLayers() {
        val found = DomainLayers.check(DomainLayers.loadAll(File("..")))
        val problems =
            found.unknownDomains.map { "a domain package the layer table doesn't list: $it" } +
                found.cycles.map { "a cycle among layer ${DomainLayers.TOP_DOMAINS} domains: ${it.joinToString(" -> ")}" } +
                found.violations.map {
                    "${it.file} imports ${it.import} (${it.from}, layer ${it.fromLayer}) -> (${it.to}, layer ${it.toLayer})"
                }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n", prefix = "Domain layers:\n"))
    }

    @Test
    fun lowerLayerImportingHigherFails() {
        val found = check("activity" to "import $DATA.feed.FeedRepository", "feed" to "class FeedRepository")
        assertEquals(listOf("activity" to "feed"), found.violations.map { it.from to it.to })
    }

    @Test
    fun sameLayerImportFails() {
        val found = check("auth" to "import $DATA.account.AccountRunner", "account" to "class AccountRunner")
        assertEquals(listOf("auth" to "account"), found.violations.map { it.from to it.to })
    }

    @Test
    fun higherLayerImportingLowerPasses() {
        val found =
            check(
                "feed" to "import $DATA.activity.OwnActivity\nimport $DATA.activity.upload",
                "activity" to "data class OwnActivity(val a: Int)\ninternal suspend fun SessionClients.upload(x: Int) = x",
            )
        assertTrue(found.violations.isEmpty(), found.violations.toString())
    }

    @Test
    fun importResolvingOutsideCoreDataPasses() {
        // Nothing in these sources declares `Unrelated`, as nothing in `:core-data` declares what lives in `:core-data-base`.
        val found = check("activity" to "import $DATA.feed.Unrelated", "feed" to "class FeedRepository")
        assertTrue(found.violations.isEmpty(), found.violations.toString())
    }

    @Test
    fun unknownDomainFails() {
        val found = check("weather" to "class Forecast")
        assertEquals(setOf("weather"), found.unknownDomains)
    }

    @Test
    fun cycleAmongTopDomainsFails() {
        val found = check("gear" to "import $DATA.invites.Invite\nclass Gear", "invites" to "import $DATA.gear.Gear\nclass Invite")
        assertTrue(found.violations.isEmpty(), found.violations.toString())
        assertEquals(1, found.cycles.size)
    }

    @Test
    fun domainModuleImportingHigherLayerFails() {
        val root = Files.createTempDirectory("data-layers").toFile()
        try {
            fun write(module: String, path: String, text: String) =
                File(root, "$module/src/commonMain/kotlin/$path").apply { parentFile.mkdirs() }.writeText(text)
            write("data", "a/Activity.kt", "package $DATA.activity\n\nclass OwnActivity\n")
            write("data-auth", "b/Auth.kt", "package $DATA.auth\n\nimport $DATA.activity.OwnActivity\n\nclass Auth\n")
            write("data-base", "c/Base.kt", "package $DATA.auth\n\nimport $DATA.activity.OwnActivity\n\nclass Ignored\n")
            val found = DomainLayers.check(DomainLayers.loadAll(root))
            assertEquals(listOf("auth" to "activity"), found.violations.map { it.from to it.to })
            assertEquals("data-auth/commonMain/kotlin/b/Auth.kt".replace('/', File.separatorChar), found.violations.single().file)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun activityModuleImportingFeedFails() {
        val root = Files.createTempDirectory("data-layers").toFile()
        try {
            fun write(module: String, path: String, text: String) =
                File(root, "$module/src/commonMain/kotlin/$path").apply { parentFile.mkdirs() }.writeText(text)
            write("data", "a/Feed.kt", "package $DATA.feed\n\nclass FeedRepository\n")
            write(
                "data-activity",
                "b/Activity.kt",
                "package $DATA.activity\n\nimport $DATA.feed.FeedRepository\n\nclass ActivityRepository\n",
            )
            val found = DomainLayers.check(DomainLayers.loadAll(root))
            assertEquals(listOf("activity" to "feed"), found.violations.map { it.from to it.to })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun feedModuleImportingProfileFails() {
        val root = Files.createTempDirectory("data-layers").toFile()
        try {
            fun write(module: String, path: String, text: String) =
                File(root, "$module/src/commonMain/kotlin/$path").apply { parentFile.mkdirs() }.writeText(text)
            write("data", "a/Profile.kt", "package $DATA.profile\n\nclass ProfileRepository\n")
            write("data-feed", "b/Feed.kt", "package $DATA.feed\n\nimport $DATA.profile.ProfileRepository\n\nclass FeedRepository\n")
            val found = DomainLayers.check(DomainLayers.loadAll(root))
            assertEquals(listOf("feed" to "profile"), found.violations.map { it.from to it.to })
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun profileModuleImportingClubsFails() {
        val root = Files.createTempDirectory("data-layers").toFile()
        try {
            fun write(module: String, path: String, text: String) =
                File(root, "$module/src/commonMain/kotlin/$path").apply { parentFile.mkdirs() }.writeText(text)
            write("data", "a/Clubs.kt", "package $DATA.clubs\n\nclass ClubRepository\n")
            write("data-profile", "b/Profile.kt", "package $DATA.profile\n\nimport $DATA.clubs.ClubRepository\n\nclass ProfileRepository\n")
            val found = DomainLayers.check(DomainLayers.loadAll(root))
            assertEquals(listOf("profile" to "clubs"), found.violations.map { it.from to it.to })
        } finally {
            root.deleteRecursively()
        }
    }

    private fun check(vararg sources: Pair<String, String>) =
        DomainLayers.check(sources.map { (domain, body) -> DomainLayers.Source("$domain/F.kt", "package $DATA.$domain\n\n$body\n") })

    private companion object {
        const val DATA = "io.github.solcott.activitytracker.data"
    }
}

/** The layer check, apart from the test so its cases can feed it sources in memory. */
internal object DomainLayers {
    /** From the bottom; `:core-data-base` (any package) is below them all. */
    val LAYERS: Map<String, Int> =
        mapOf(
            "feedstate" to 2,
            "account" to 2,
            "auth" to 2,
            "moderation" to 2,
            "recording" to 2,
            "activity" to 3,
            "feed" to 4,
            "profile" to 5,
            "clubs" to 6,
            "divesites" to 6,
            "export" to 6,
            "gear" to 6,
            "importsave" to 6,
            "invites" to 6,
            "segments" to 6,
            "sport" to 6,
            "units" to 6,
            "di" to TEST_SUPPORT,
        )

    /** The layer whose domains may use each other, as long as they don't form a cycle. */
    const val TOP_DOMAINS = 6

    /** The test-support graphs' layer, which also holds `jvmMain`'s `Test*` helpers whatever their package. */
    private const val TEST_SUPPORT = 7

    private fun isTestSupport(path: String): Boolean = path.startsWith("jvmMain/") && path.substringAfterLast('/').startsWith("Test")

    data class Source(val path: String, val text: String)

    data class Violation(val file: String, val import: String) {
        var from = ""
        var to = ""
        var fromLayer = 0
        var toLayer = 0
    }

    data class Found(val violations: Set<Violation>, val unknownDomains: Set<String>, val cycles: List<List<String>>)

    private const val DATA = "io.github.solcott.activitytracker.data."
    private val PACKAGE = Regex("""^package\s+([\w.]+)""", RegexOption.MULTILINE)
    private val IMPORT = Regex("""^import\s+([\w.]+)(?:\s+as\s+\w+)?\s*$""", RegexOption.MULTILINE)
    private val DECLARATION =
        Regex(
            """^(?:(?:public|internal|private|protected|data|sealed|abstract|open|enum|value|inline|annotation|const|suspend|""" +
                """expect|actual|operator|infix)\s+)*""" +
                """(?:fun\s+interface|class|interface|object|fun|val|var|typealias)\s+(?:<[^>]*>\s*)?(?:[\w.<>?, ]+\.)?(\w+)""",
            RegexOption.MULTILINE,
        )

    /**
     * The sources of every data module under [modules]'s children: `data` (`:core-data`) and each `data-*` but `data-base`, which names no
     * domain. Files outside `data` are keyed by their module, so equal paths in two modules stay apart.
     */
    fun loadAll(modules: File): List<Source> =
        modules
            .listFiles()
            .orEmpty()
            .filter { it.isDirectory && (it.name == "data" || (it.name.startsWith("data-") && it.name != "data-base")) }
            .sortedBy { it.name }
            .flatMap { module -> load(File(module, "src"), prefix = if (module.name == "data") "" else module.name + File.separator) }

    /** Every non-test Kotlin file under [src] (a module's `src`), its path relative to [src]. */
    fun load(src: File, prefix: String = ""): List<Source> =
        src.listFiles()
            .orEmpty()
            .filter { it.isDirectory && it.name.endsWith("Main") }
            .flatMap { set -> set.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() }
            .map { Source(prefix + it.relativeTo(src).path, it.readText()) }

    fun check(sources: List<Source>): Found {
        val packageOf = sources.associate { it.path to (PACKAGE.find(it.text)?.groupValues?.get(1).orEmpty()) }
        val declared = HashMap<String, MutableSet<String>>()
        for (source in sources) {
            val pkg = packageOf.getValue(source.path)
            DECLARATION.findAll(source.text).forEach { declared.getOrPut(pkg) { mutableSetOf() } += it.groupValues[1] }
        }
        val violations = mutableSetOf<Violation>()
        val topEdges = HashMap<String, MutableSet<String>>()
        val placed = sources.mapNotNull { source ->
            val from = domainOf(packageOf.getValue(source.path))
            val fromLayer = if (isTestSupport(source.path)) TEST_SUPPORT else LAYERS[from]
            if (from == null || fromLayer == null) null else Triple(source, from, fromLayer)
        }
        for ((source, from, fromLayer) in placed) {
            val edges = IMPORT.findAll(source.text).mapNotNull { edgeOf(it.groupValues[1], declared) }.filter { it.to != from }
            for (edge in edges) {
                when {
                    edge.toLayer < fromLayer -> Unit
                    edge.toLayer == fromLayer && fromLayer >= TOP_DOMAINS -> topEdges.getOrPut(from) { mutableSetOf() } += edge.to
                    else ->
                        violations +=
                            Violation(source.path, edge.import).also {
                                it.from = from
                                it.to = edge.to
                                it.fromLayer = fromLayer
                                it.toLayer = edge.toLayer
                            }
                }
            }
        }
        return Found(violations, packageOf.values.mapNotNull(::domainOf).toSet() - LAYERS.keys, cycles(topEdges))
    }

    /** An import of another domain's declaration: what it names and that domain with its layer. */
    private class Edge(val import: String, val to: String, val toLayer: Int)

    /** The domain [import] reaches, or null when it names nothing `:core-data` declares in a domain the table lists. */
    private fun edgeOf(import: String, declared: Map<String, Set<String>>): Edge? {
        val to = resolve(import, declared)?.let(::domainOf) ?: return null
        return LAYERS[to]?.let { Edge(import, to, it) }
    }

    /** The data package of [pkg]'s domain (`data.activity.trim` is `activity`), or null outside `data.<domain>`. */
    private fun domainOf(pkg: String): String? = pkg.takeIf { it.startsWith(DATA) }?.removePrefix(DATA)?.substringBefore('.')

    /** The package of `:core-data` that declares what [import] names, or null when `:core-data` declares no such thing. */
    private fun resolve(import: String, declared: Map<String, Set<String>>): String? {
        val parts = import.split('.')
        for (i in parts.size - 1 downTo 1) {
            val pkg = parts.subList(0, i).joinToString(".")
            if (parts[i] in declared[pkg].orEmpty()) return pkg
        }
        return null
    }

    private fun cycles(edges: Map<String, Set<String>>): List<List<String>> {
        val found = mutableListOf<List<String>>()
        val done = mutableSetOf<String>()
        fun visit(node: String, path: List<String>) {
            if (node in path) {
                found += path.dropWhile { it != node } + node
                return
            }
            if (!done.add(node)) return
            edges[node].orEmpty().forEach { visit(it, path + node) }
        }
        edges.keys.sorted().forEach { visit(it, emptyList()) }
        return found
    }
}
