package io.github.solcott.activitytracker.tools.lexicon

import io.github.solcott.activitytracker.tools.lexicon.UpstreamReport.Item
import java.io.File
import java.io.IOException
import java.net.URI
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import org.jsoup.Jsoup

/**
 * The online half of upstream tracking (dev/upstream-tracking): compares every source in the manifest with its upstream and reports what
 * moved past its pin (or its `reviewed` state). Reads only; a source that can't be checked is reported as such and the rest still are.
 */
class UpstreamCheck(private val root: File, private val git: UpstreamGit, private val http: UpstreamHttp) {
    private val pulls = TangledPulls(http)

    fun run(manifest: UpstreamManifest): UpstreamReport =
        manifest.sources.fold(UpstreamReport()) { report, source ->
            report +
                try {
                    check(source)
                } catch (e: IOException) {
                    unchecked(source, e)
                } catch (e: IllegalStateException) {
                    unchecked(source, e)
                } catch (e: kotlinx.serialization.SerializationException) {
                    unchecked(source, e)
                }
        }

    private fun unchecked(source: UpstreamSource, e: Exception) =
        UpstreamReport(unchecked = listOf(Item("unchecked:${source.id}", "**${source.id}**: ${e.message ?: e::class.simpleName}")))

    fun check(source: UpstreamSource): UpstreamReport {
        var report = UpstreamReport()
        if (source.repo != null && source.pin != null) {
            report += if (source.guide != null) guide(source, source.repo, source.guide) else lexicons(source, source.repo)
        }
        if (source.guide != null && source.repo == null) report += pageGuide(source, source.guide)
        if (source.watch.pullRequests) report += pullRequests(source)
        if (source.image != null && source.watch.releases) report += releases(source, source.image)
        return report
    }

    /** Vendored files that differ from their pin, changed vendored lexicons and new ones under the watched paths. */
    private fun lexicons(source: UpstreamSource, repo: String): UpstreamReport {
        val paths = (source.watch.paths + source.vendor.map { it.from }).distinct()
        val pin = git.snapshot(repo, source.pin, paths)
        val mismatches =
            source.vendor
                .filter { file ->
                    val copy = root.resolve(file.to)
                    file.from !in pin.paths || !copy.isFile || !copy.readBytes().contentEquals(pin.bytes(file.from))
                }
                .map {
                    Item(
                        "mismatch:${it.to}@${pin.commit}",
                        "`${it.to}` doesn't match `${it.from}` at ${source.id}'s pin ${commit(repo, pin.commit)}",
                    )
                }
        val base = source.reviewed?.let { git.snapshot(repo, it, paths) } ?: pin
        val head = git.snapshot(repo, null, paths)
        if (head.commit == base.commit) return UpstreamReport(mismatches = mismatches)
        val compare = "[${short(base.commit)}...${short(head.commit)}](${repo.trimEnd('/')}/compare/${base.commit}...${head.commit})"
        val changed =
            source.vendor.mapNotNull { file ->
                when {
                    file.from !in head.paths ->
                        Item("removed:${file.from}@${head.commit}", "`${file.from}` (${source.id}): **removed** upstream, $compare")
                    file.from !in base.paths || base.sameAs(head, file.from) -> null
                    else -> {
                        val changes = LexiconChange.between(base.bytes(file.from).decodeToString(), head.bytes(file.from).decodeToString())
                        LexiconChange.verdict(changes)?.let { verdict ->
                            val detail = changes.filter { it.kind == verdict }.take(DETAILS).joinToString("; ")
                            Item(
                                "changed:${file.from}@${head.commit}",
                                "`${file.from}` (${source.id}): **${verdict.name.lowercase()}**, $compare: $detail",
                            )
                        }
                    }
                }
            }
        val vendored = source.vendor.map { it.from }.toSet()
        val added =
            if (!source.watch.newFiles) emptyList()
            else
                (head.paths - base.paths - vendored)
                    .filter { it.endsWith(".json") && watched(source, it) }
                    .sorted()
                    .map { path ->
                        val nsid = runCatching {
                            Json.parseToJsonElement(head.bytes(path).decodeToString()).str("id")
                        }
                        Item(
                            "new:$path",
                            "`${nsid.getOrDefault(path)}` (${source.id}): [`$path`](${blob(repo, head.commit, path)}), $compare",
                        )
                    }
        return UpstreamReport(mismatches = mismatches, changed = changed, added = added)
    }

    private fun watched(source: UpstreamSource, path: String) =
        source.watch.paths.any { if (it.endsWith("/")) path.startsWith(it) else path == it }

    /** A guide whose source is in a repository: changed when any of its files under the watched paths changed, translations aside. */
    private fun guide(source: UpstreamSource, repo: String, guide: GuidePin): UpstreamReport {
        val paths = source.watch.paths.ifEmpty { listOfNotNull(guide.path) }
        val base = git.snapshot(repo, source.reviewed ?: source.pin, paths)
        val head = git.snapshot(repo, null, paths)
        val changed =
            (base.paths + head.paths).filter { !translation(it) && !(it in base.paths && it in head.paths && base.sameAs(head, it)) }
        if (changed.isEmpty()) return UpstreamReport()
        val compare = "${repo.trimEnd('/')}/compare/${base.commit}...${head.commit}"
        return UpstreamReport(
            guides =
                listOf(Item("guide:${source.id}@${head.commit}", "[${source.name}](${guide.url}): source changed, [the change]($compare)")),
        )
    }

    /** A guide with no source repository: changed when the hash of its page's main text differs from the reviewed one. */
    private fun pageGuide(source: UpstreamSource, guide: GuidePin): UpstreamReport {
        val answer = http.get(guide.url)
        if (answer.status != HTTP_OK) throw IOException("${guide.url} answered ${answer.status}")
        val hash = mainTextSha256(answer.body)
        if (hash == guide.contentSha256) return UpstreamReport()
        return UpstreamReport(
            guides =
                listOf(
                    Item("guide:${source.id}@$hash", "[${source.name}](${guide.url}): content changed (text hash `${hash.take(SHORT)}`)"),
                ),
        )
    }

    private fun pullRequests(source: UpstreamSource): UpstreamReport {
        val repo = source.repo ?: return UpstreamReport()
        if (URI(repo).host != "tangled.org") throw IOException("pull requests are read only from Tangled, not ${URI(repo).host}")
        val vendored = source.vendor.map { it.from }.toSet()
        return UpstreamReport(
            pullRequests =
                pulls.open(repo).map { pr ->
                    val touches =
                        when {
                            pr.files == null -> ", its files couldn't be read"
                            pr.files.any { it in vendored } ->
                                ", **touches a vendored file**: " + pr.files.filter { it in vendored }.joinToString { "`$it`" }
                            pr.files.any { watched(source, it) } -> ", touches a watched path"
                            else -> ""
                        }
                    val date = pr.notBefore?.let { ", not before $it" }.orEmpty()
                    Item(
                        "pr:${source.id}#${pr.number}",
                        "${source.id} [#${pr.number} ${pr.title}](${pr.link}) by ${pr.author}$date$touches",
                    )
                },
        )
    }

    /**
     * Versions of the image's GitHub repository after the pinned (or reviewed) one, newest first: its releases, or, for a repository that
     * publishes none (the PDS, the group host), its version tags, linked to its changelog where it keeps one.
     */
    private fun releases(source: UpstreamSource, image: ImagePin): UpstreamReport {
        val repo = URI(source.repo ?: throw IOException("${source.id} names no repository to read releases from"))
        if (repo.host != "github.com") throw IOException("releases are read only from GitHub, not ${repo.host}")
        val web = source.repo.trimEnd('/')
        val api = "https://api.github.com/repos${repo.path.trimEnd('/')}"
        val since = source.reviewed ?: image.release
        val published =
            http
                .json("$api/releases?per_page=$LIMIT")
                .jsonArray
                .filter { it.strOrNull("draft") != "true" && it.strOrNull("prerelease") != "true" }
                .associate { it.str("tag_name") to it.str("html_url") }
        val versions = published.ifEmpty {
            val changelog = http.get("$api/contents/CHANGELOG.md").status == HTTP_OK
            http
                .json("$api/tags?per_page=$LIMIT")
                .jsonArray
                .map { it.str("name") }
                .associateWith { tag ->
                    if (changelog) "$web/blob/$tag/CHANGELOG.md" else "$web/tree/$tag"
                }
        }
        val stable =
            versions
                .filterKeys { !Regex("(?i)-(rc|alpha|beta|pre)").containsMatchIn(it) }
                .entries
                .sortedWith { a, b -> compareVersions(b.key, a.key) }
        val newer =
            if (published.isEmpty() && image.commit != null && source.reviewed == null) {
                // Newest first, up to the first tag that isn't ahead of the commit the image was built from.
                stable.takeWhile { http.json("$api/compare/${image.commit}...${it.key}").str("status") == "ahead" }
            } else {
                stable.filter { compareVersions(it.key, since) > 0 }
            }
        val items = newer.map { (tag, link) -> Item("release:${source.id}@$tag", "${source.id} [$tag]($link), pinned $since") }
        return UpstreamReport(releases = items)
    }

    private fun blob(repo: String, commit: String, path: String) = "${repo.trimEnd('/')}/blob/$commit/$path"

    private fun commit(repo: String, commit: String) = "[${short(commit)}](${repo.trimEnd('/')}/commit/$commit)"

    companion object {
        private const val SHORT = 8
        private const val DETAILS = 3
        private const val LIMIT = 30

        private fun short(commit: String) = commit.take(SHORT)

        /** Orders version tags by their numbers (`v0.4.7001` after `v0.4.600`). */
        fun compareVersions(a: String, b: String): Int {
            val x = Regex("\\d+").findAll(a).map { it.value.toBigInteger() }.toList()
            val y = Regex("\\d+").findAll(b).map { it.value.toBigInteger() }.toList()
            return x.zip(y).map { (p, q) -> p.compareTo(q) }.firstOrNull { it != 0 } ?: x.size.compareTo(y.size)
        }

        /** A localized copy of a guide (`ja.mdx`, `Diagram.ko.tsx`): the English source is what we follow. */
        fun translation(path: String): Boolean = Regex("""(^|[/.])(?!en\.)[a-z]{2}\.(mdx|tsx)$""").containsMatchIn(path)

        /** SHA-256 of a page's `<main>` text with whitespace collapsed, so its navigation, header and footer don't count. */
        fun mainTextSha256(html: String): String {
            val document = Jsoup.parse(html)
            val main = document.selectFirst("main") ?: document.body()
            return UpstreamPins.sha256(main.text().replace(Regex("\\s+"), " ").trim().encodeToByteArray())
        }
    }
}
