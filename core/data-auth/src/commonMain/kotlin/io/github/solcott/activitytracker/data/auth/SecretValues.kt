package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import kotlin.time.Duration.Companion.minutes

/** How long a sign-in waits for its browser to come back: the account's own, and one as a club. */
val PENDING_SIGN_IN_FOR = 30.minutes

/**
 * [value], decrypted with this cipher and read by [decode], or null when it can't be: the platform key was lost (a backup restore, cleared
 * site data) or the value is damaged. Logged to [log] as unreadable [what], never with the value, and read as absent.
 */
suspend fun <T> SecretCipher.decryptOrNull(value: String, log: Logger, what: String, decode: (String) -> T): T? = runSuspendCatching {
    decode(decrypt(value))
}
    .onFailure { log.w(it) { "Discarding unreadable $what" } }
    .getOrNull()
