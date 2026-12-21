package io.github.solcott.activitytracker.data.auth

import io.github.solcott.activitytracker.data.db.KnownAccountDao
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** The accounts this device offers at sign-in (auth/handle-typeahead): remembered on sign-in, at most ten, newest first. */
class KnownAccountsTest {
    private val db = inMemoryDatabase()

    private class StepClock : Clock {
        var now = Instant.fromEpochMilliseconds(1_000)

        override fun now(): Instant = now.also { now = Instant.fromEpochMilliseconds(it.toEpochMilliseconds() + 1_000) }
    }

    private val known = KnownAccounts(db, StepClock())

    @Test
    fun aSignInIsRememberedNewestFirst() = runTest {
        known.remember(Did("did:plc:alice"), Handle("alice.test"))
        known.remember(Did("did:plc:bob"), Handle("bob.test"))

        assertEquals(listOf("bob.test", "alice.test"), known.accounts.first().map { it.handle.value })
    }

    @Test
    fun signingInAgainUnderANewHandleReplacesTheRowAndKeepsTheProfile() = runTest {
        known.remember(Did("did:plc:alice"), Handle("alice.test"))
        known.refresh(Did("did:plc:alice"), Handle("alice.test"), "Alice", "https://cdn.test/a.webp")
        known.remember(Did("did:plc:bob"), Handle("bob.test"))

        known.remember(Did("did:plc:alice"), Handle("alice.example"))

        val accounts = known.accounts.first()
        assertEquals(listOf("alice.example", "bob.test"), accounts.map { it.handle.value }, "one row per DID, moved to the top")
        assertEquals("Alice", accounts.first().displayName)
        assertEquals("https://cdn.test/a.webp", accounts.first().avatarUrl)
    }

    @Test
    fun theEleventhDropsTheOldest() = runTest {
        repeat(KnownAccountDao.MAX + 1) { known.remember(Did("did:plc:a$it"), Handle("a$it.test")) }

        val dids = known.accounts.first().map { it.did.value }
        assertEquals(KnownAccountDao.MAX, dids.size)
        assertEquals("did:plc:a${KnownAccountDao.MAX}", dids.first())
        assertEquals(false, "did:plc:a0" in dids)
    }

    @Test
    fun forgettingRemovesOnlyThatAccount() = runTest {
        known.remember(Did("did:plc:alice"), Handle("alice.test"))
        known.remember(Did("did:plc:bob"), Handle("bob.test"))

        known.forget(Did("did:plc:alice"))

        assertEquals(listOf("did:plc:bob"), known.accounts.first().map { it.did.value })
    }

    @Test
    fun aRefreshNeverBringsBackAForgottenAccountNorTakesAnUnverifiedHandle() = runTest {
        known.remember(Did("did:plc:alice"), Handle("alice.test"))
        known.forget(Did("did:plc:alice"))
        known.refresh(Did("did:plc:alice"), Handle("alice.test"), "Alice", null)
        assertEquals(emptyList(), known.accounts.first(), "a profile read after forgetting doesn't remember again")

        known.remember(Did("did:plc:bob"), Handle("bob.test"))
        known.refresh(Did("did:plc:bob"), Handle.INVALID, " ", null)
        val bob = known.accounts.first().single()
        assertEquals("bob.test", bob.handle.value, "an unverified handle keeps the last good one")
        assertEquals(null, bob.displayName, "a blank name is no name")
    }
}
