package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.lexicon.AtUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class HashedRkeyTest {
    private val like = AtUri("at://did:plc:bob/com.example.feed.like/3klike")

    @Test
    fun matchesPythonVector() = runTest {
        // base64.b32encode(hashlib.sha256(text.encode()).digest()[:20]).decode().lower()
        assertEquals("f4qqjwbi5rzgf2nx2lim2b27xcd2al4w", hashedRkey(like))
        assertEquals("vjj6qty7gdbkynyeuoqsicnvifw7squh", hashedRkey("${like.value}#detail"))
    }

    @Test
    fun isAValidRecordKey() = runTest {
        val rkey = hashedRkey(AtUri("at://did:web:localhost%3A8080/com.example.feed.like/3klike"))
        assertEquals(32, rkey.length)
        assertTrue(rkey.all { it in 'a'..'z' || it in '2'..'7' }, rkey)
    }

    @Test
    fun isStableAndPerSubject() = runTest {
        assertEquals(hashedRkey(like), hashedRkey(AtUri(like.value)))
        assertNotEquals(hashedRkey(like), hashedRkey(AtUri("at://did:plc:carol/com.example.feed.like/3klike")))
    }
}
