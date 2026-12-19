package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * `lexicons/upstream.json`: every upstream source the app depends on and doesn't own, each with its one pin (dev/upstream-tracking). A
 * source is a repository we copy lexicons from, a container image the local stack runs, an atproto guide we follow, or more than one of
 * these (the group host is both a lexicon source and an image).
 */
@Serializable
data class UpstreamManifest(
    @SerialName("\$comment") val comment: String? = null,
    val sources: List<UpstreamSource>,
    /**
     * Vendored files `lintLexicons` skips, each with the reason: an upstream file goat rejects, which we can't fix by editing our copy.
     * Only vendored files may be listed (dev/lexicon-mirror).
     */
    val lintExclusions: List<LintExclusion> = emptyList(),
) {
    init {
        val ids = sources.map { it.id }
        require(ids.size == ids.toSet().size) { "$PATH: source ids repeat: ${repeated(ids)}" }
        val targets = sources.flatMap { s -> s.vendor.map { it.to } }
        require(targets.size == targets.toSet().size) { "$PATH: more than one source vendors ${repeated(targets)}" }
    }

    fun source(id: String): UpstreamSource = sources.firstOrNull { it.id == id } ?: error("lexicons/upstream.json has no source '$id'")

    /** The manifest as it is written: two-space JSON with a final newline. */
    fun encode(): String = json.encodeToString(serializer(), this) + "\n"

    companion object {
        const val PATH = "lexicons/upstream.json"

        @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
        private val json = Json {
            ignoreUnknownKeys = false
            prettyPrint = true
            prettyPrintIndent = "  "
            explicitNulls = false
            encodeDefaults = false
        }

        fun load(root: File): UpstreamManifest = parse(root.resolve(PATH).readText())

        private fun repeated(values: List<String>) = values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys

        fun parse(text: String): UpstreamManifest = json.decodeFromString(serializer(), text)
    }
}

@Serializable
data class UpstreamSource(
    /** Short, stable name, as `updateUpstream -Psource=` and the weekly issue use it. */
    val id: String,
    val name: String,
    /** The git repository (HTTPS), or for a guide the site's source repository when it has one. */
    val repo: String? = null,
    /** The commit our copies match; null for an image-only source, whose pin is [image]'s digest. */
    val pin: String? = null,
    /** An upstream state someone reviewed and chose not to take: a commit, a release tag or a guide's content hash. */
    val reviewed: String? = null,
    val license: String? = null,
    /** The directory under the repo root that only vendored copies may live in (its `*.json` must all be listed by some source). */
    val into: String? = null,
    val vendor: List<VendoredFile> = emptyList(),
    val image: ImagePin? = null,
    val guide: GuidePin? = null,
    val watch: Watch = Watch(),
)

/** A vendored [file] (its path from the repo root) that `lintLexicons` skips, and why. */
@Serializable data class LintExclusion(val file: String, val reason: String)

/** One file copied verbatim: from [from] in the source's repository at its pin to [to] here, whose bytes hash to [sha256]. */
@Serializable data class VendoredFile(val from: String, val to: String, val sha256: String)

/** A container image the local stack runs, pinned by [digest] in [pinnedIn] (a Compose file or a Dockerfile). */
@Serializable
data class ImagePin(
    val name: String,
    /** The release tag the digest was built from, which the watch compares newer releases with. */
    val release: String,
    /**
     * The source commit the image was built from, for a repository whose version tags don't follow the image's (the PDS): newer tags are
     * then those ahead of it, not those numbered higher.
     */
    val commit: String? = null,
    val digest: String,
    val pinnedIn: String,
)

/**
 * An atproto guide we follow. [path] is its source file in the site's repository ([UpstreamSource.repo] at [UpstreamSource.pin]) when it
 * has one; otherwise [contentSha256] is the hash of the page's normalized main text, as last reviewed.
 */
@Serializable data class GuidePin(val url: String, val path: String? = null, val contentSha256: String? = null)

/** What the weekly watch reports for a source. */
@Serializable
data class Watch(
    /** Paths in the source's repository (directories end in `/`) whose changes are reported. */
    val paths: List<String> = emptyList(),
    /** Report lexicons added under [paths] that aren't vendored here. */
    val newFiles: Boolean = false,
    val pullRequests: Boolean = false,
    /** Report releases newer than the image's. */
    val releases: Boolean = false,
)
