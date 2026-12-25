package io.github.solcott.activitytracker.appview

import java.security.MessageDigest

/** The SHA-256 of [value]'s UTF-8 bytes, as lower-case hex. */
internal fun sha256Hex(value: String): String = MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).toHexString()
