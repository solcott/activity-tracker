import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import org.gradle.api.Task

/** A file as a task found it: when it was last modified, and a hash of its content. */
internal data class FileStamp(val modified: Long, val hash: String)

private fun File.contentHash(): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(readBytes()))

/** A [FileStamp] of each of [files] that exists. */
internal fun fileStamps(files: Iterable<File>): Map<File, FileStamp> =
    files.filter { it.isFile }.associateWith { FileStamp(it.lastModified(), it.contentHash()) }

/** Sets each of [before]'s files whose content is what it was back to when it was last modified, and returns how many. */
internal fun restoreUnchangedTimestamps(before: Map<File, FileStamp>): Int = before.count { (file, stamp) ->
    file.isFile && file.lastModified() != stamp.modified && file.contentHash() == stamp.hash && file.setLastModified(stamp.modified)
}

private const val STAMP_FIELDS = 3

/**
 * Makes this task leave the modification time of an output alone when it rewrites the file with the content it already had. For a task
 * whose outputs a tool outside Gradle reads by time: Gradle itself compares content, so it needs none of this.
 *
 * [skip] names outputs to leave out, for one large enough that hashing it twice costs more than a new time on it does.
 *
 * The outputs are read when the task runs, from the task its action is handed, never held by the action: the configuration cache stores
 * what an action holds by resolving it before any task has run, and a task may only know its outputs once the tasks before it have (the
 * export's copy reads them from a list its export step writes, so a first build of a checkout failed to store).
 */
internal fun Task.keepUnchangedTimestamps(skip: (File) -> Boolean = { false }) {
    val stampsFile = temporaryDir.resolve("timestamps.txt")
    doFirst {
        val stamps = fileStamps(this.outputs.files.asFileTree.files.filterNot(skip))
        stampsFile.writeText(stamps.entries.joinToString("\n") { (file, stamp) -> "${stamp.modified}\t${stamp.hash}\t${file.path}" })
    }
    doLast {
        val before =
            stampsFile
                .readLines()
                .map { it.split("\t", limit = STAMP_FIELDS) }
                .filter { it.size == STAMP_FIELDS }
                .associate { (modified, hash, path) -> File(path) to FileStamp(modified.toLong(), hash) }
        val kept = restoreUnchangedTimestamps(before)
        logger.info("Kept the modification time of {} of {} outputs, whose content did not change.", kept, before.size)
    }
}
