package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.atproto.crypto.base32
import io.github.solcott.activitytracker.atproto.crypto.sha256
import io.github.solcott.activitytracker.lexicon.AtUri

/**
 * A record key derived from [uri]: the first 20 bytes of SHA-256 over it, as lowercase unpadded base32 (32 characters, all valid in a
 * record key). A record about one subject kept under the key its subject gives is one per subject, so writing it is an idempotent put and
 * removing it a delete with no lookup. Suspends because WebCrypto, the web's only SHA-256, has no blocking hash.
 */
suspend fun hashedRkey(uri: AtUri): String = hashedRkey(uri.value)

/** A record key derived from [text], as [hashedRkey] derives one from an AT-URI. */
suspend fun hashedRkey(text: String): String = sha256(text.encodeToByteArray()).copyOf(HASHED_RKEY_BYTES).base32()

private const val HASHED_RKEY_BYTES = 20
