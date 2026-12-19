package io.github.solcott.activitytracker.tools.lexicon

import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** An open pull request: [files] is null when its changes couldn't be read. */
data class PullRequest(
    val number: String,
    val title: String,
    val author: String,
    val link: String,
    val notBefore: String?,
    val files: Set<String>?,
)

/**
 * Open pull requests on Tangled (dev/upstream-tracking). A Tangled repository is an atproto identity of its own, which the repository's git
 * URL redirects to (`<knot>/<repo DID>/…`). Its open pull requests come from Tangled's AppView (`org.tangled.repo.listPulls`), each
 * revision of one is an `org.tangled.review.patch` record in the repository's PDS, and the knot that hosts the revision's source repository
 * diffs its base and head (`org.tangled.git.getDiff`), which names the files it touches. Nothing needs signing in.
 */
class TangledPulls(private val http: UpstreamHttp, private val appView: String = "https://api.tangled.org") {
    fun open(repo: String): List<PullRequest> {
        val did = repoDid(repo)
        val pulls = http.json("$appView/xrpc/org.tangled.repo.listPulls?subject=${enc(did)}&status=open&limit=$LIMIT").arr("items")
        if (pulls.isEmpty()) return emptyList()
        val patches by lazy { patches(did) }
        return pulls.map { item ->
            val pull = item.jsonObject
            val value = pull.obj("value")
            val number = pull.str("uri").substringAfterLast('/')
            val body = value["body"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull.orEmpty()
            PullRequest(
                number = number,
                title = value.obj("title").str("text"),
                author = handle(pull.str("author")),
                link = "${repo.trimEnd('/')}/pulls/$number",
                notBefore = notBefore(body),
                files = runCatching { patches[number]?.let { files(did, it) } }.getOrNull(),
            )
        }
    }

    /** The repository's own DID, from where its git URL redirects. */
    private fun repoDid(repo: String): String {
        val answer = http.get("${repo.trimEnd('/')}/info/refs?service=git-upload-pack")
        val location = answer.location ?: throw IOException("$repo didn't redirect to its knot (answered ${answer.status})")
        return URI(location).path.split('/').firstOrNull { it.startsWith("did:") } ?: throw IOException("$repo redirected to $location")
    }

    /** Each pull request's latest revision, by number. */
    private fun patches(did: String): Map<String, JsonObject> {
        val pds = pds(did)
        val all = mutableListOf<JsonObject>()
        var cursor: String? = null
        do {
            val page =
                http
                    .json(
                        "$pds/xrpc/com.atproto.repo.listRecords?repo=${enc(did)}&collection=org.tangled.review.patch&limit=100" +
                            cursor.orEmpty().let { if (it.isEmpty()) "" else "&cursor=${enc(it)}" },
                    )
                    .jsonObject
            val records = page["records"]?.jsonArray.orEmpty()
            records.forEach { all += it.obj("value") }
            cursor = page["cursor"]?.jsonPrimitive?.contentOrNull?.takeIf { records.isNotEmpty() }
        } while (cursor != null)
        return all.filter { it["ticket"] != null }
            .groupBy { it.str("ticket") }
            .mapValues { (_, revisions) -> revisions.maxBy { it["createdAt"]?.jsonPrimitive?.content.orEmpty() } }
    }

    private fun files(did: String, patch: JsonObject): Set<String> {
        val source = patch["source"]?.jsonObject?.get("repo")?.jsonPrimitive?.contentOrNull ?: did
        val base = patch.obj("base").str("oid")
        val head = patch.obj("head").str("oid")
        val diffs = http.json("${pds(source)}/xrpc/org.tangled.git.getDiff?repo=${enc(source)}&base=$base&head=$head").jsonObject["diffs"]
        return (diffs as? JsonArray)
            .orEmpty()
            .flatMap { diff ->
                listOf("lhsSrc", "rhsSrc").mapNotNull { side ->
                    diff.jsonObject[side]?.jsonObject?.get("path")?.jsonPrimitive?.contentOrNull
                }
            }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    private val documents = mutableMapOf<String, JsonObject>()

    private fun document(did: String): JsonObject = documents.getOrPut(did) { http.json("$PLC/$did").jsonObject }

    /** Where [did]'s records live: its `#atproto_pds` service (a Tangled repository's knot). */
    private fun pds(did: String): String {
        val services = document(did)["service"]?.jsonArray.orEmpty().map { it.jsonObject }
        val service = services.firstOrNull { it["id"]?.jsonPrimitive?.content == "#atproto_pds" } ?: services.firstOrNull()
        val endpoint = service?.get("serviceEndpoint")?.jsonPrimitive?.content ?: throw IOException("$did names no PDS")
        return endpoint.trimEnd('/')
    }

    /** [did]'s handle, or the DID when it can't be read. */
    private fun handle(did: String): String = runCatching {
        document(did).arr("alsoKnownAs").map { it.jsonPrimitive.content }.first { it.startsWith("at://") }.removePrefix("at://")
    }
        .getOrDefault(did)

    companion object {
        private const val PLC = "https://plc.directory"
        private const val LIMIT = 100

        /** A pull request's "do not merge before …" date, as its description states it. */
        fun notBefore(body: String): String? =
            Regex("""(?i)(?:do not|don't|won't|will not|not) (?:be )?merged? (?:before|until) ([^.*\n]+)""")
                .find(body)
                ?.groupValues
                ?.get(1)
                ?.trim()

        private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8)
    }
}
