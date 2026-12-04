package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.lexicon.Did
import java.util.concurrent.CopyOnWriteArrayList
import org.slf4j.LoggerFactory

/**
 * Who hears that an account's DID document may have changed (identity/outbound-requests): the indexer reports each Jetstream `#identity`
 * event here, and every cache of identities (DID documents, signing keys, PDS URLs, `#atproto_kem` keys) and the handle sweep listen, so
 * the next use asks again. It also hears of each account the indexer sees for the first time, which only the handle sweep listens for, to
 * check its handle next ([handleDue]). Listeners must be quick and never fetch: a burst of events (a key rollout, new accounts) reaches
 * them one after another.
 */
class IdentityChanges {
    private val log = LoggerFactory.getLogger(IdentityChanges::class.java)
    private val listeners = CopyOnWriteArrayList<suspend (Did) -> Unit>()
    private val dueListeners = CopyOnWriteArrayList<suspend (Did) -> Unit>()

    fun onChange(listener: suspend (Did) -> Unit) {
        listeners += listener
    }

    /** Hears each account whose handle check is due now though its DID document didn't change: one the indexer has just seen first. */
    fun onHandleDue(listener: suspend (Did) -> Unit) {
        dueListeners += listener
    }

    /** Tells every [onChange] listener; one that fails is logged and the rest still hear. */
    suspend fun changed(did: Did) = tell(listeners, did)

    /** Tells every [onHandleDue] listener that [did]'s handle check is due now; caches of identities don't hear it. */
    suspend fun handleDue(did: Did) = tell(dueListeners, did)

    private suspend fun tell(listeners: List<suspend (Did) -> Unit>, did: Did) {
        for (listener in listeners) {
            @Suppress("TooGenericExceptionCaught") // A cache's failure mustn't stop indexing.
            try {
                listener(did)
            } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                throw e
            } catch (e: Exception) {
                log.warn("Identity change listener failed for {}: {}", did.value, e.message)
            }
        }
    }
}
