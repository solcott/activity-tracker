package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.AtJson
import java.io.File
import java.net.URLDecoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The record writes an OAuth [scope] allows [did]'s session, by kind, as a PDS or group host decides them (auth/permission-sets), so a fake
 * can refuse one the real sign-in doesn't cover. An `include:` is expanded from [lexicons]; `transition:generic` covers the repo and no
 * space; a `repo:` or `space:` grant with no `action` covers every kind, and a `space:` one with no `collection` those its type declares.
 */
class GrantedWrites(scope: String, private val did: String, private val lexicons: File = File("../../lexicons")) {
    private val scopes = scope.split(' ').filter { it.isNotBlank() }
    private val grants = scopes.flatMap(::grantsOf)

    /**
     * The scope [method] (`com.atproto.repo.putRecord`…) with [input] needs and this session lacks, as a PDS names it in its
     * `ScopeMissingError`; null when the write is covered, or isn't a record write. A put needs create and update, since it writes a record
     * whether or not one is there; a batch is refused whole for any one of its writes.
     */
    fun missingFor(method: String, input: JsonObject): String? {
        val space = input.text("space")
        fun missing(collection: String, vararg actions: String) =
            actions
                .firstOrNull { !covers(collection, it, space) }
                ?.let { action ->
                    if (space == null) "repo:$collection?action=$action" else "space:${typeOf(space)}?collection=$collection&action=$action"
                }
        val collection = input.text("collection").orEmpty()
        return when (method.removePrefix("com.atproto.repo.").removePrefix("com.atproto.space.")) {
            "putRecord" -> missing(collection, CREATE, UPDATE)
            "createRecord" -> missing(collection, CREATE)
            "deleteRecord" -> missing(collection, DELETE)
            "applyWrites" ->
                input.getValue("writes").jsonArray.firstNotNullOfOrNull {
                    val write = it.jsonObject
                    missing(write.text("collection").orEmpty(), write.text("\$type").orEmpty().substringAfter('#'))
                }
            else -> null
        }
    }

    /**
     * Whether a write of [action] to [collection] is covered, in the repo, or in [space] when given (`at:space/<authority>/<type>/<key>`).
     */
    fun covers(collection: String, action: String, space: String? = null): Boolean =
        if (space == null) {
            "transition:generic" in scopes || grants.any { it.type == null && it.covers(collection, action) }
        } else {
            val authority = space.removePrefix("at:space/").substringBefore('/')
            grants.any {
                it.type == typeOf(space) &&
                    it.covers(collection, action) &&
                    (it.authority == "*" || it.authority == authority || it.authority == "self" && authority == did)
            }
        }

    /** Whether an upload of [mimeType] is covered: by a `blob:` scope naming it or every type of its kind, or by `transition:generic`. */
    fun allowsBlob(mimeType: String): Boolean =
        "transition:generic" in scopes ||
            scopes
                .filter { it.startsWith("blob") }
                .flatMap { scope ->
                    listOf(scope.substringBefore('?').substringAfter(':', "")) +
                        scope.substringAfter('?', "").split('&').map { URLDecoder.decode(it.substringAfter("accept="), Charsets.UTF_8) }
                }
                .any { it == mimeType || it == "*/*" || it == "${mimeType.substringBefore('/')}/*" }

    private fun typeOf(space: String) = space.removePrefix("at:space/").split('/').getOrNull(1).orEmpty()

    /** One `repo` permission ([type] null) or `space` permission; a null [actions] is every kind of write. */
    private data class Grant(val type: String?, val authority: String, val collections: List<String>, val actions: List<String>?) {
        fun covers(collection: String, action: String) =
            (collection in collections || "*" in collections) && (actions == null || action in actions)
    }

    private fun grantsOf(scope: String): List<Grant> {
        val name = scope.substringBefore('?')
        val params =
            scope
                .substringAfter('?', "")
                .split('&')
                .filter { '=' in it }
                .groupBy({ it.substringBefore('=') }, { URLDecoder.decode(it.substringAfter('='), Charsets.UTF_8) })
        val named = name.substringAfter(':', "").takeIf { it.isNotEmpty() }
        return when (name.substringBefore(':')) {
            "include" -> setPermissions(checkNotNull(named) { "an include names its set: $scope" })
            "repo" -> listOf(Grant(null, "self", listOfNotNull(named) + params["collection"].orEmpty(), params["action"]))
            "space" ->
                listOf(spaceGrant(checkNotNull(named) { scope }, params["authority"]?.single(), params["collection"], params["action"]))
            else -> emptyList()
        }
    }

    private fun setPermissions(nsid: String): List<Grant> =
        main(nsid)
            .getValue("permissions")
            .jsonArray
            .map { it.jsonObject }
            .mapNotNull {
                when (it.text("resource")) {
                    "repo" -> Grant(null, "self", it.texts("collection").orEmpty(), it.texts("action"))
                    "space" -> spaceGrant(it.text("spaceType").orEmpty(), it.text("authority"), it.texts("collection"), it.texts("action"))
                    else -> null
                }
            }

    private fun spaceGrant(type: String, authority: String?, collections: List<String>?, actions: List<String>?) =
        Grant(type, authority ?: "self", collections ?: main(type).texts("collections").orEmpty(), actions)

    private fun main(nsid: String): JsonObject =
        AtJson.parseToJsonElement(lexicons.resolve(nsid.replace('.', '/') + ".json").readText())
            .jsonObject
            .getValue("defs")
            .jsonObject
            .getValue("main")
            .jsonObject

    private fun JsonObject.text(name: String): String? = this[name]?.jsonPrimitive?.contentOrNull

    private fun JsonObject.texts(name: String): List<String>? = (this[name] as? JsonArray)?.map { it.jsonPrimitive.content }

    private companion object {
        const val CREATE = "create"
        const val UPDATE = "update"
        const val DELETE = "delete"
    }
}
