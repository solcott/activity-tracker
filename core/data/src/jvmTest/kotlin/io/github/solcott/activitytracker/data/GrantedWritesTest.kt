package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.jsonObject

/** Which writes a scope allows, by kind (auth/permission-sets "Every collection the app writes is covered"). */
class GrantedWritesTest {
    private val alice = "did:plc:alice"
    private val club = "did:plc:club"
    private val kinds = listOf("create", "update", "delete")

    private fun granted(scope: String, did: String = alice) = GrantedWrites(scope, did)

    private fun GrantedWrites.kinds(collection: String, space: String? = null) = kinds.filter { covers(collection, it, space) }

    private fun GrantedWrites.missing(method: String, input: String) =
        missingFor("com.atproto.$method", AtJson.parseToJsonElement(input).jsonObject)

    @Test
    fun aRepoScopeCoversTheKindsItNamesAndEveryKindWithoutAny() {
        assertEquals(kinds, granted("repo:a.b.c").kinds("a.b.c"))
        assertEquals(listOf("create", "delete"), granted("repo:a.b.c?action=create&action=delete").kinds("a.b.c"))
        assertEquals(kinds, granted("repo?collection=a.b.c&collection=a.b.d").kinds("a.b.d"))
        assertEquals(emptyList(), granted("atproto repo:a.b.c").kinds("a.b.d"))
    }

    @Test
    fun wildcardsAndTheGenericScopeCoverEveryCollectionInTheRepoAlone() {
        val space = "at:space/$alice/${Nsid.SPACE_ATHLETE}/self"
        for (scope in listOf("repo:*", "transition:generic")) {
            assertEquals(kinds, granted(scope).kinds("a.b.c"), scope)
            assertEquals(emptyList(), granted(scope).kinds(Nsid.FEED_ACTIVITY, space), scope)
        }
        assertEquals(listOf("create"), granted("repo:*?action=create").kinds("a.b.c"))
    }

    @Test
    fun aSpaceScopeCoversItsCollectionsKindsAndAuthority() {
        val own = "at:space/$alice/${Nsid.SPACE_ATHLETE}/self"
        val others = "at:space/$club/${Nsid.SPACE_ATHLETE}/self"
        val some = granted("space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.FEED_LIKE}&action=read&action=create")
        assertEquals(listOf("create"), some.kinds(Nsid.FEED_LIKE, own))
        assertEquals(emptyList(), some.kinds(Nsid.FEED_ACTIVITY, own))
        assertEquals(emptyList(), some.kinds(Nsid.FEED_LIKE, others), "its own spaces unless the scope says any")
        assertEquals(emptyList(), some.kinds(Nsid.FEED_LIKE), "a space scope isn't the repo's")
        val declared = granted("space:${Nsid.SPACE_ATHLETE}?authority=*")
        assertEquals(kinds, declared.kinds(Nsid.FEED_ACTIVITY, others), "every collection the type declares")
        assertEquals(emptyList(), declared.kinds(Nsid.GRAPH_FOLLOW, others))
    }

    @Test
    fun theAthletesSignInExpandsItsSets() {
        val athlete = granted(AppScopes.athlete("did:web:appview.test", permissionSets = true))
        assertEquals(kinds, athlete.kinds(Nsid.GRAPH_FOLLOW))
        assertEquals(kinds, athlete.kinds(Nsid.CLUB_THREAD, "at:space/$club/${Nsid.SPACE_CLUB_DISCUSSION}/self"))
        assertFalse(athlete.covers(Nsid.CLUB_PIN, "create", "at:space/$club/${Nsid.SPACE_CLUB_DISCUSSION}/self"), "the club's to write")
        assertTrue(athlete.covers(Nsid.ATGRP_CONFIRMATION, "create", "at:space/$club/${Nsid.ATGRP_MEMBERS}/self"))
        assertEquals(emptyList(), athlete.kinds("app.bsky.actor.profile"))
    }

    @Test
    fun aPutNeedsCreateAndUpdate() {
        val athlete = granted(AppScopes.athlete("did:web:appview.test", permissionSets = true))
        val post = """{"collection":"${Nsid.BSKY_FEED_POST}","rkey":"3k"}"""
        assertNull(athlete.missing("repo.createRecord", post))
        assertNull(athlete.missing("repo.deleteRecord", post))
        assertEquals("repo:${Nsid.BSKY_FEED_POST}?action=update", athlete.missing("repo.putRecord", post))
        assertNull(athlete.missing("repo.getRecord", post), "not a write")
    }

    @Test
    fun aBatchIsRefusedForAnyWriteThatIsNotCovered() {
        val some = granted("repo:a.b.c repo:a.b.d?action=create")
        fun batch(vararg writes: Pair<String, String>) =
            writes.joinToString(",", """{"writes":[""", "]}") { (kind, of) ->
                """{"${'$'}type":"com.atproto.repo.applyWrites#$kind","collection":"$of","rkey":"r"}"""
            }
        assertNull(some.missing("repo.applyWrites", batch("update" to "a.b.c", "create" to "a.b.d")))
        assertEquals(
            "repo:a.b.d?action=delete",
            some.missing("repo.applyWrites", batch("delete" to "a.b.c", "delete" to "a.b.d")),
        )
    }

    @Test
    fun aSpaceWriteNamesTheMissingSpaceScope() {
        val club = granted(AppScopes.club(permissionSets = true), club)
        val space = "at:space/${this.club}/${Nsid.SPACE_CLUB_DISCUSSION}/self"
        assertNull(club.missing("space.putRecord", """{"space":"$space","collection":"${Nsid.CLUB_PIN}"}"""))
        assertEquals(
            "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_THREAD}&action=create",
            club.missing("space.putRecord", """{"space":"$space","collection":"${Nsid.CLUB_THREAD}"}"""),
        )
    }
}
