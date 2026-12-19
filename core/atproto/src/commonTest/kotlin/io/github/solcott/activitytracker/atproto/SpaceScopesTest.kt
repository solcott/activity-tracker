package io.github.solcott.activitytracker.atproto

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [SpaceScopes] over space types it's handed, naming nothing of any app's. */
class SpaceScopesTest {
    private val scopes = SpaceScopes(mapOf("com.example.space.box" to listOf("com.example.thing")))

    @Test
    fun aBareGrantCoversTheTypesDeclaredCollectionsOnly() {
        val granted = "atproto space:com.example.space.box"
        assertTrue(scopes.canWrite(granted, "com.example.space.box", "com.example.thing"))
        assertFalse(scopes.canWrite(granted, "com.example.space.box", "com.example.other"), "not declared")
    }

    @Test
    fun aBareGrantForAnUndeclaredTypeCoversAnyCollection() {
        assertTrue(scopes.canWrite("space:com.example.space.crate", "com.example.space.crate", "com.example.other"))
    }

    @Test
    fun grantsMatchTheWholeType() {
        val granted = "space:com.example.space.box?collection=*&action=create&manage=create"
        assertFalse(scopes.canWrite(granted, "com.example.space.boxes", "com.example.thing"))
        assertFalse(scopes.canCreate(granted, "com.example.space.boxes"))
        assertTrue(scopes.canCreate(granted, "com.example.space.box"))
    }
}
