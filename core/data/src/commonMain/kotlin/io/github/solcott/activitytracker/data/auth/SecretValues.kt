package io.github.solcott.activitytracker.data.auth

import co.touchlab.kermit.Logger
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.minutes

/** How long a sign-in waits for its browser to come back: the account's own, and one as a club. */
val PENDING_SIGN_IN_FOR = 30.minutes

/**
 * [value], decrypted with this cipher and read by [decode], or null when it can't be: the platform key was lost (a backup restore, cleared
 * site data) or the value is damaged. Logged to [log] as unreadable [what], never with the value, and read as absent.
 */
@Suppress("TooGenericExceptionCaught")
suspend fun <T> SecretCipher.decryptOrNull(value: String, log: Logger, what: String, decode: (String) -> T): T? =
    try {
        decode(decrypt(value))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.w(e) { "Discarding unreadable $what" }
        null
    }
