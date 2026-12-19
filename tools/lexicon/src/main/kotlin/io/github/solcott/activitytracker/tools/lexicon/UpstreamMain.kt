package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.nio.file.Files
import kotlin.system.exitProcess
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * `checkUpstream`'s and `updateUpstream`'s entry point:
 * - `check <repo root> <report.md> <summary.json>` prints the report and writes it and a JSON summary (`empty`, `unchecked`, `keys`);
 * - `update <repo root> <source id> [commit]`.
 */
fun main(args: Array<String>) {
    val root = File(args.getOrNull(1) ?: usage())
    val work = Files.createTempDirectory("upstream").toFile()
    val git = GitCli(work)
    val http = JdkHttp(System.getenv("GITHUB_TOKEN")?.takeIf { it.isNotBlank() })
    val manifest = UpstreamManifest.load(root)
    try {
        when (args[0]) {
            "check" -> {
                if (args.size != CHECK_ARGS) usage()
                val report = UpstreamCheck(root, git, http).run(manifest)
                val markdown = report.markdown()
                println(markdown)
                File(args[2]).apply { parentFile.mkdirs() }.writeText(markdown)
                val summary = buildJsonObject {
                    put("empty", report.isEmpty)
                    put("unchecked", report.unchecked.size)
                    put("keys", JsonArray(report.keys.sorted().map(::JsonPrimitive)))
                }
                File(args[CHECK_ARGS - 1]).writeText("$summary\n")
            }
            "update" -> {
                if (args.size != UPDATE_ARGS && args.size != UPDATE_ARGS + 1) usage()
                val updated = UpstreamUpdate(root, git, http).run(manifest, args[2], args.getOrNull(UPDATE_ARGS))
                root.resolve(UpstreamManifest.PATH).writeText(updated.encode())
                val source = updated.source(args[2])
                println("${source.id} is now at ${source.pin ?: source.guide?.contentSha256}; ./gradlew check verifies the pins")
            }
            else -> usage()
        }
    } finally {
        work.deleteRecursively()
    }
}

private const val CHECK_ARGS = 4
private const val UPDATE_ARGS = 3

private fun usage(): Nothing {
    System.err.println("usage: check <repo root> <report.md> <summary.json> | update <repo root> <source id> [commit]")
    exitProcess(2)
}
