@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** The tabs open on this origin, over the Web Locks API and a BroadcastChannel. The browser frees a closed or crashed tab's locks. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class BrowserTabs : AppTabs {
    private val broadcast = openChannel(PREFIX)

    override val shared = true

    override suspend fun <T> withLock(name: String, block: suspend () -> T): T {
        val held = checkNotNull(acquire(name, ifFree = false)) { "The browser gave no lock for $name" }
        try {
            return block()
        } finally {
            release(held)
        }
    }

    override suspend fun <T : Any> tryLock(name: String, block: suspend () -> T?): T? {
        val held = acquire(name, ifFree = true) ?: return null
        try {
            return block()
        } finally {
            release(held)
        }
    }

    override suspend fun lead(name: String, leads: (Boolean) -> Unit): Nothing {
        val stop = startLeading("$PREFIX/$name", leads)
        try {
            awaitCancellation()
        } finally {
            release(stop)
            leads(false)
        }
    }

    override val messages: Flow<String> = callbackFlow {
        val listener = listen(broadcast) { trySend(it) }
        awaitClose { stopListening(broadcast, listener) }
    }

    override fun send(message: String) = post(broadcast, message)

    /** What [release] lets go of lock [name] with; null when it's taken and only wanted [ifFree]. */
    private suspend fun acquire(name: String, ifFree: Boolean): JsAny? = suspendCancellableCoroutine { waiting ->
        val request =
            requestLock(
                "$PREFIX/$name",
                ifFree,
                // One granted just as the caller is cancelled is let go of at once.
                granted = { held -> waiting.resume(held) { _, unused, _ -> unused?.let(::release) } },
                failed = { reason -> if (waiting.isActive) waiting.resumeWithException(IllegalStateException("Lock $name: $reason")) },
            )
        waiting.invokeOnCancellation { cancelRequest(request) }
    }

    private companion object {
        const val PREFIX = "activity-tracker"
    }
}

/** Asks for the lock and returns what cancels the wait. The lock is held until the function given to [granted] is called ([release]). */
@Suppress("UnusedParameter") // Used by the JS body.
private fun requestLock(name: String, ifFree: Boolean, granted: (JsAny?) -> Unit, failed: (String) -> Unit): JsAny =
    js(
        """{
  const waiting = new AbortController();
  navigator.locks
    .request(name, ifFree ? { ifAvailable: true } : { signal: waiting.signal }, (lock) => {
      if (!lock) { granted(null); return undefined; }
      return new Promise((resolve) => granted(resolve));
    })
    .catch((e) => failed(String(e)));
  return waiting;
}""",
    )

/**
 * Waits for the lock, or takes it from the tab holding it whenever this one is shown, then tells [leads]; a tab it's taken from hears so
 * and waits again. Only being shown takes it, so two windows side by side don't pass it back and forth. Returns what gives it up
 * ([release]).
 */
@Suppress("UnusedParameter") // Used by the JS body.
private fun startLeading(name: String, leads: (Boolean) -> Unit): JsAny =
    js(
        """{
  let stopped = false, leading = false, asked = 0, waiting = null, letGo = null;
  const ask = (steal) => {
    if (stopped) return;
    if (waiting) waiting.abort();
    waiting = steal ? null : new AbortController();
    const ours = ++asked;
    navigator.locks
      .request(name, steal ? { steal: true } : { signal: waiting.signal }, () => {
        if (stopped || ours !== asked) return undefined;
        waiting = null;
        leading = true;
        leads(true);
        return new Promise((resolve) => { letGo = resolve; });
      })
      .catch(() => {
        if (ours !== asked || !leading) return;
        leading = false;
        leads(false);
        ask(false);
      });
  };
  const shown = () => { if (document.visibilityState === 'visible' && !leading) ask(true); };
  document.addEventListener('visibilitychange', shown);
  ask(document.visibilityState === 'visible');
  return () => {
    stopped = true;
    document.removeEventListener('visibilitychange', shown);
    if (waiting) waiting.abort();
    if (letGo) letGo();
  };
}""",
    )

@Suppress("UnusedParameter") // Used by the JS body.
private fun cancelRequest(request: JsAny): Unit = js("request.abort()")

@Suppress("UnusedParameter") // Used by the JS body.
private fun release(held: JsAny): Unit = js("held()")

@Suppress("UnusedParameter") // Used by the JS body.
private fun openChannel(name: String): JsAny = js("new BroadcastChannel(name)")

@Suppress("UnusedParameter") // Used by the JS body.
private fun listen(channel: JsAny, onMessage: (String) -> Unit): JsAny =
    js(
        """{
  const listener = (event) => onMessage(String(event.data));
  channel.addEventListener('message', listener);
  return listener;
}""",
    )

@Suppress("UnusedParameter") // Used by the JS body.
private fun stopListening(channel: JsAny, listener: JsAny): Unit = js("channel.removeEventListener('message', listener)")

@Suppress("UnusedParameter") // Used by the JS body.
private fun post(channel: JsAny, message: String): Unit = js("channel.postMessage(message)")
