package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The app's permission sets (auth/permission-sets, design D4) against what the app writes and calls: the athlete set names exactly
 * [AppScopes.ATHLETE_REPO_COLLECTIONS] and [AppScopes.ATHLETE_APPVIEW_METHODS], each set's space grants match the spelled-out scopes, and
 * nothing in a set falls outside the app's namespace, which the PDS would drop.
 */
class PermissionSetCoverageTest {
    private val lexicons = File("../../lexicons")

    private fun permissions(nsid: String): List<JsonObject> {
        val file = lexicons.resolve(nsid.replace('.', '/') + ".json")
        val main = Json.parseToJsonElement(file.readText()).jsonObject["defs"]!!.jsonObject["main"]!!.jsonObject
        assertEquals("permission-set", main["type"]!!.jsonPrimitive.content, nsid)
        for (field in listOf("title", "detail", "description")) assertTrue(
            main[field]?.jsonPrimitive?.content.orEmpty().isNotBlank(),
            field,
        )
        return main["permissions"]!!.jsonArray.map { it.jsonObject }
    }

    private fun JsonObject.strings(name: String): List<String> = (this[name] as? JsonArray).orEmpty().map { it.jsonPrimitive.content }

    private fun List<JsonObject>.ofResource(resource: String) = filter { it["resource"]!!.jsonPrimitive.content == resource }

    private fun List<JsonObject>.space(type: String) = ofResource("space").single { it["spaceType"]!!.jsonPrimitive.content == type }

    /** The collections a spelled-out `space:` scope for [type] names. */
    private fun spelledOutCollections(scope: String, type: String): List<String> =
        scope
            .split(' ')
            .single { it.startsWith("space:$type?") }
            .substringAfter('?')
            .split('&')
            .filter { it.startsWith("collection=") }
            .map { it.substringAfter('=') }

    @Test
    fun `the athlete set names every collection athletes write in their repo, and only those`() {
        val repo = permissions(Nsid.AUTH_ATHLETE).ofResource("repo").single()

        assertEquals(AppScopes.ATHLETE_REPO_COLLECTIONS, repo.strings("collection").sorted())
        assertTrue(AthleteSpaceType.collections.all { it in AppScopes.ATHLETE_REPO_COLLECTIONS }, "a public space record lives in the repo")
    }

    @Test
    fun `the athlete set names every AppView method athletes call, with the include's audience`() {
        val rpc = permissions(Nsid.AUTH_ATHLETE).ofResource("rpc").single()

        assertEquals(AppScopes.ATHLETE_APPVIEW_METHODS.sorted(), rpc.strings("lxm").sorted())
        assertEquals(AppScopes.ATHLETE_APPVIEW_METHODS.distinct(), AppScopes.ATHLETE_APPVIEW_METHODS)
        assertTrue(rpc["inheritAud"]!!.jsonPrimitive.boolean, "the AppView's DID differs per deployment")
        assertFalse("aud" in rpc, "a set's rpc permission with a fixed aud is dropped")
        for (method in AppScopes.ATHLETE_APPVIEW_METHODS) {
            val type = Json.parseToJsonElement(lexicons.resolve(method.replace('.', '/') + ".json").readText())
            val main = type.jsonObject["defs"]!!.jsonObject["main"]!!.jsonObject["type"]!!.jsonPrimitive.content
            assertTrue(main == "query" || main == "procedure", "$method is a method")
        }
    }

    @Test
    fun `the athlete set's space grants match the athlete space and the member's discussion grant`() {
        val permissions = permissions(Nsid.AUTH_ATHLETE)

        val athlete = permissions.space(Nsid.SPACE_ATHLETE)
        assertEquals(AthleteSpaceType.collections.sorted(), athlete.strings("collection").sorted())
        assertEquals("*", athlete["authority"]!!.jsonPrimitive.content)
        assertEquals(listOf("read", "read_self", "create", "update", "delete"), athlete.strings("action"))
        assertEquals(listOf("create", "update", "delete"), athlete.strings("manage"))
        val discussion = permissions.space(Nsid.SPACE_CLUB_DISCUSSION)
        assertEquals(
            spelledOutCollections(AppScopes.CLUB_DISCUSSION_SCOPE, Nsid.SPACE_CLUB_DISCUSSION).sorted(),
            discussion.strings("collection").sorted(),
        )
        assertEquals("*", discussion["authority"]!!.jsonPrimitive.content)
    }

    @Test
    fun `the club set grants what the spelled-out club scope does under the app's namespace`() {
        val permissions = permissions(Nsid.AUTH_CLUB)

        for (type in listOf(Nsid.SPACE_CLUB, Nsid.SPACE_CLUB_DISCUSSION, Nsid.SPACE_CLUB_TRAILS)) {
            val spaces = permissions.ofResource("space").filter { it["spaceType"]!!.jsonPrimitive.content == type }
            val scopes = spaces.map { space ->
                val params = listOf("collection", "action", "manage").flatMap { name -> space.strings(name).map { "$name=$it" } }
                "space:$type?" + params.joinToString("&")
            }
            assertEquals(AppScopes.CLUB_SCOPE.split(' ').filter { it.startsWith("space:$type?") }, scopes, type)
            for (space in spaces) assertEquals("self", space["authority"]!!.jsonPrimitive.content, "a club writes only its own spaces")
        }
        val repo = permissions.ofResource("repo").single()
        assertEquals(listOf(Nsid.ACTOR_VOUCH), repo.strings("collection"), "a club's repo holds its vouches and nothing else of ours")
        assertEquals(AppScopes.CLUB_VOUCH_SCOPE, "repo:${Nsid.ACTOR_VOUCH}?" + repo.strings("action").joinToString("&") { "action=$it" })
        assertTrue(AppScopes.CLUB_VOUCH_SCOPE in AppScopes.CLUB_SCOPE.split(' '))
        val rpc = permissions.ofResource("rpc").single()
        assertEquals(listOf(Nsid.CLUB_NOTIFY_CLUB), rpc.strings("lxm"))
        assertEquals("*", rpc["aud"]!!.jsonPrimitive.content)
    }

    @Test
    fun `nothing in a set falls outside the app's namespace`() {
        for (set in listOf(Nsid.AUTH_ATHLETE, Nsid.AUTH_CLUB)) {
            val permissions = permissions(set)
            assertEquals(setOf("repo", "space", "rpc"), permissions.map { it["resource"]!!.jsonPrimitive.content }.toSet() + "repo", set)
            val names =
                permissions.ofResource("repo").flatMap { it.strings("collection") } +
                    permissions.ofResource("rpc").flatMap { it.strings("lxm") } +
                    permissions.ofResource("space").map { it["spaceType"]!!.jsonPrimitive.content }
            assertEquals(emptyList(), names.filterNot { it.startsWith("${Nsid.NAMESPACE}.") }, set)
        }
    }

    @Test
    fun `with the sets the sign-in asks for no transition scope, and without them it's unchanged`() {
        val did = "did:web:localhost%3A8081"
        val athlete = AppScopes.athlete(did, permissionSets = true).split(' ')

        assertEquals("atproto", athlete.first())
        assertTrue("include:${Nsid.AUTH_ATHLETE}?aud=did:web:localhost%253A8081%23activity_appview" in athlete, athlete.toString())
        assertTrue(athlete.none { it.startsWith("transition:") }, athlete.toString())
        assertTrue("repo:app.bsky.feed.post?action=create&action=delete" in athlete, "posting a Public activity to Bluesky")
        assertTrue(AppScopes.club(permissionSets = true).split(' ').none { it.startsWith("transition:") })
        assertEquals(AppScopes.DEFAULT_SCOPE, AppScopes.athlete(did, permissionSets = false))
        assertEquals(AppScopes.CLUB_SCOPE, AppScopes.club(permissionSets = false))
        assertEquals(AppScopes.DECLARED_SCOPE, AppScopes.declared(did, permissionSets = false))
        val declared = AppScopes.declared(did, permissionSets = true).split(' ')
        val asked = athlete + AppScopes.club(true).split(' ') + AppScopes.CLUB_SCOPE.split(' ')
        assertTrue(declared.containsAll(asked), "the metadata declares every scope a sign-in asks for, the club fallback's too")
    }

    @Test
    fun `the blob scope accepts every uploaded type, with no raw plus the PDS would read as a space`() {
        val blob = AppScopes.athlete("did:web:localhost%3A8081", permissionSets = true).split(' ').single { it.startsWith("blob?") }
        val accepted = blob.substringAfter('?').split('&').map { it.substringAfter("accept=") }

        assertFalse('+' in blob, blob)
        assertEquals(AppScopes.UPLOADED_BLOB_TYPES, accepted.map { it.replace("%2B", "+") })
    }
}
