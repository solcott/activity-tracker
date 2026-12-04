package io.github.solcott.activitytracker.atproto

import io.ktor.http.encodeURLParameter
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Ktor's `encodeURLParameter` percent-encodes a loopback client id's and an authorization URL's parameters as the hand-written encoder it
 * replaced did: RFC 3986's unreserved characters as they are, every other UTF-8 byte as `%XX` in upper case, and a space as `%20`.
 */
class UrlParameterEncodingTest {
    @Test
    fun keepsUnreservedCharacters() {
        val unreserved = "ABCXYZabcxyz0189-._~"
        assertEquals(unreserved, unreserved.encodeURLParameter())
    }

    @Test
    fun encodesReservedCharactersInUpperCase() {
        assertEquals(
            "http%3A%2F%2F127.0.0.1%3A8080%2Fcb%3Fa%3Db%26c%3Dd%20e%2Bf%23g%21%2A%27%28%29%40%24%2C%3B%25",
            "http://127.0.0.1:8080/cb?a=b&c=d e+f#g!*'()@$,;%".encodeURLParameter(),
        )
    }

    @Test
    fun encodesUnicodeAsUtf8Bytes() {
        assertEquals("caf%C3%A9%20%E2%98%83%20%F0%9F%8F%94", "café ☃ 🏔".encodeURLParameter())
    }
}
