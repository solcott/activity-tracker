import java.io.File
import org.gradle.api.Task

/** Where the Kotlin plugin keeps an incremental native link's machine code, under the module's build directory. */
internal const val INCREMENTAL_LINK_CACHE = "kotlin-native-ic-cache"

/**
 * Makes this link start from an empty [cache] when the link before it didn't finish. The incremental link (`kotlin.incremental.native`)
 * keeps the machine code of every Kotlin file by name and doesn't notice one that moved to another module: it fails with "File … is not
 * found in cache", on every build until the cache is deleted. So a link leaves a marker while it runs, and one that finds the marker of a
 * link that failed or was stopped clears the cache first: building again is the whole fix. That link is a full one (about 90 s), also when
 * the last one failed for a reason of its own.
 */
internal fun Task.clearCacheAfterFailedLink(cache: File) {
    val marker = temporaryDir.resolve("unfinished")
    doFirst {
        if (marker.exists() && cache.exists()) {
            logger.lifecycle("The last link didn't finish: linking from an empty incremental cache.")
            // Emptied, not removed: Gradle made the directory for the task before this ran.
            cache.listFiles().orEmpty().forEach { it.deleteRecursively() }
        }
        marker.apply { parentFile.mkdirs() }.writeText("")
    }
    doLast { marker.delete() }
}
