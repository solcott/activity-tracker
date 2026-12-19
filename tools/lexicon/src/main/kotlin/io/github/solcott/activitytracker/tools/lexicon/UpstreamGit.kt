package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** One commit of an upstream repository: its id and the files under the paths it was read for, each read on demand. */
class RepoSnapshot(val commit: String, private val blobs: Map<String, String>, private val read: (blob: String) -> ByteArray) {
    val paths: Set<String> = blobs.keys

    /** Whether [path] is the same file here and in [other]. */
    fun sameAs(other: RepoSnapshot, path: String): Boolean = blobs[path] == other.blobs[path]

    fun bytes(path: String): ByteArray = read(blobs[path] ?: error("$path isn't in $commit"))
}

/** Reads upstream repositories (dev/upstream-tracking): [GitCli] over the network, a fake in tests. */
interface UpstreamGit {
    /** The repository at [repo] as of [commit], or of its default branch's head when [commit] is null, under [paths]. */
    fun snapshot(repo: String, commit: String?, paths: List<String>): RepoSnapshot
}

/**
 * [UpstreamGit] by the `git` command: each repository is fetched once into its own directory under [workDir], one commit deep and without
 * blobs (`--filter=blob:none`), so a large repository costs only its trees; `cat-file` then fetches the blobs a comparison reads.
 */
class GitCli(private val workDir: File) : UpstreamGit {
    private val dirs = mutableMapOf<String, File>()

    override fun snapshot(repo: String, commit: String?, paths: List<String>): RepoSnapshot {
        val dir = dirs.getOrPut(repo) { init(repo) }
        git(dir, "fetch", "-q", "--depth", "1", "--filter=blob:none", "origin", commit ?: "HEAD")
        val id = git(dir, "rev-parse", "FETCH_HEAD").trim()
        val blobs =
            git(dir, listOf("ls-tree", "-r", id, "--") + paths)
                .lineSequence()
                .filter { it.isNotBlank() }
                .associate { line ->
                    val (meta, path) = line.split('\t', limit = 2)
                    path to meta.split(' ')[2]
                }
        return RepoSnapshot(id, blobs) { blob -> retrying { run(dir, listOf("cat-file", "blob", blob)) } }
    }

    /** Reading a blob fetches it from the host on demand, which now and then fails for a moment (GitHub especially): try again. */
    private fun <T> retrying(attempt: () -> T): T {
        repeat(RETRIES) {
            try {
                return attempt()
            } catch (_: IOException) {
                Thread.sleep(RETRY_PAUSE_MS)
            }
        }
        return attempt()
    }

    private fun init(repo: String): File {
        val dir = workDir.resolve("repo-${dirs.size}").apply { mkdirs() }
        git(dir, "init", "-q")
        git(dir, "remote", "add", "origin", repo)
        return dir
    }

    private fun git(dir: File, vararg args: String): String = git(dir, args.asList())

    private fun git(dir: File, args: List<String>): String = run(dir, args).decodeToString()

    private fun run(dir: File, args: List<String>): ByteArray {
        // Standard error goes to a file, so a chatty git can't block on a full pipe while its output is read.
        val errors = File.createTempFile("git", ".err", workDir)
        val process =
            ProcessBuilder(listOf("git") + args)
                .directory(dir)
                .redirectError(errors)
                .apply { environment()["GIT_TERMINAL_PROMPT"] = "0" }
                .start()
        val out = process.inputStream.readBytes()
        val err = errors.readText().also { errors.delete() }
        if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
            process.destroyForcibly()
            throw IOException("git ${args.first()} timed out")
        }
        if (process.exitValue() != 0) throw IOException("git ${args.first()} failed: ${err.trim().lines().lastOrNull().orEmpty()}")
        return out
    }

    private companion object {
        const val TIMEOUT_MINUTES = 5L
        const val RETRIES = 2
        const val RETRY_PAUSE_MS = 3_000L
    }
}
