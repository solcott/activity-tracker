package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.security.MessageDigest
import kotlin.system.exitProcess

/**
 * The offline half of upstream tracking (dev/upstream-tracking, dev/lexicon-mirror), in `check`: every vendored file is the byte-for-byte
 * copy the manifest's hash names, every lexicon in a vendored directory is listed, and every image digest is the one the stack runs.
 */
object UpstreamPins {
    private const val BUMP = "vendored files change only with ./gradlew updateUpstream (the upstream-lexicon-bump skill)"

    /** What's wrong under [root], one line each; empty when every pin holds. */
    fun check(root: File, manifest: UpstreamManifest): List<String> = buildList {
        val listed = manifest.sources.flatMap { s -> s.vendor.map { it.to } }.toSet()
        for (source in manifest.sources) {
            for (file in source.vendor) {
                val copy = root.resolve(file.to)
                when {
                    !copy.isFile -> add("${file.to}: listed for ${source.id} in ${UpstreamManifest.PATH} but missing")
                    sha256(copy) != file.sha256 -> add("${file.to}: differs from its pinned ${source.id} copy; $BUMP")
                }
            }
            source.into?.let { into ->
                root
                    .resolve(into)
                    .walkTopDown()
                    .filter { it.isFile && it.extension == "json" }
                    .forEach {
                        val path = it.relativeTo(root).invariantSeparatorsPath
                        if (path !in listed) add("$path: in ${source.id}'s vendored directory but not listed in ${UpstreamManifest.PATH}")
                    }
            }
            source.image?.let { addAll(checkImage(root, source.id, it)) }
        }
        for (exclusion in manifest.lintExclusions) {
            when {
                exclusion.file !in listed ->
                    add("${exclusion.file}: excluded from lintLexicons but not vendored; only an upstream copy may be excluded")
                exclusion.reason.isBlank() -> add("${exclusion.file}: excluded from lintLexicons without a reason")
            }
        }
    }

    /** The digests [image]'s file runs it at, each `image[:tag]@digest`. */
    private fun checkImage(root: File, id: String, image: ImagePin): List<String> {
        val file = root.resolve(image.pinnedIn)
        val found =
            if (file.isFile)
                Regex(Regex.escape(image.name) + "(:[^@\\s]+)?@(sha256:[0-9a-f]+)")
                    .findAll(file.readText())
                    .map { it.groupValues[2] }
                    .toList()
            else null
        return when {
            found == null -> listOf("$id: ${image.pinnedIn} not found")
            found.isEmpty() -> listOf("$id: ${image.pinnedIn} doesn't run ${image.name}")
            found.all { it == image.digest } -> emptyList()
            else ->
                listOf(
                    "$id: ${image.pinnedIn} runs ${image.name}@${found.first { it != image.digest }} but ${UpstreamManifest.PATH} pins " +
                        "${image.digest}; bump both together",
                )
        }
    }

    fun sha256(file: File): String = sha256(file.readBytes())

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}

/** `checkUpstreamPins`' entry point: `<repo root> <marker file>`. */
fun main(args: Array<String>) {
    if (args.size != 2) {
        System.err.println("usage: <repo root> <marker file>")
        exitProcess(2)
    }
    val root = File(args[0])
    val findings = UpstreamPins.check(root, UpstreamManifest.load(root))
    if (findings.isNotEmpty()) {
        System.err.println("${findings.size} upstream pins don't hold:\n" + findings.joinToString("\n"))
        exitProcess(1)
    }
    File(args[1]).apply { parentFile.mkdirs() }.writeText("ok\n")
}
