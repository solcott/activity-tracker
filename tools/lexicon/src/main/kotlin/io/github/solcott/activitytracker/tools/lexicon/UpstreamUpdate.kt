package io.github.solcott.activitytracker.tools.lexicon

import java.io.File

/**
 * Moves a source to a new pin (dev/upstream-tracking): copies each vendored file verbatim from upstream at [to] (head when null) and
 * rewrites the entry's pin and hashes, clearing `reviewed`. A guide moves its pin (or its page's text hash). An image is bumped by hand
 * with its Compose file, per `docker.md`. Returns the new manifest.
 */
class UpstreamUpdate(private val root: File, private val git: UpstreamGit, private val http: UpstreamHttp) {
    fun run(manifest: UpstreamManifest, id: String, to: String?): UpstreamManifest {
        val source = manifest.source(id)
        val updated =
            when {
                source.guide != null && source.repo == null -> {
                    val answer = http.get(source.guide.url)
                    check(answer.status == HTTP_OK) { "${source.guide.url} answered ${answer.status}" }
                    source.copy(guide = source.guide.copy(contentSha256 = UpstreamCheck.mainTextSha256(answer.body)), reviewed = null)
                }
                source.repo != null && source.pin != null -> {
                    val snapshot = git.snapshot(source.repo, to, source.vendor.map { it.from })
                    val files =
                        source.vendor.map { file ->
                            check(file.from in snapshot.paths) {
                                "${file.from} isn't in ${source.id} at ${snapshot.commit}; drop it from the manifest first"
                            }
                            val bytes = snapshot.bytes(file.from)
                            root.resolve(file.to).apply { parentFile.mkdirs() }.writeBytes(bytes)
                            file.copy(sha256 = UpstreamPins.sha256(bytes))
                        }
                    source.copy(pin = snapshot.commit, vendor = files, reviewed = null)
                }
                else ->
                    error("${source.id} is an image: bump its digest in ${source.image?.pinnedIn} and the manifest together (docker.md)")
            }
        return manifest.copy(sources = manifest.sources.map { if (it.id == id) updated else it })
    }
}
