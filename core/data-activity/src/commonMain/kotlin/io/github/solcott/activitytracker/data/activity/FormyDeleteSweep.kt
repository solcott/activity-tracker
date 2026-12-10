package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Follows other apps' deletes (feed/formy-adoption), once per session while the athlete's setting is on
 * ([SharePrefsRepository.followDeletes]): the AppView lists the rkeys of the athlete's activities whose `space.for-my.activity` record
 * another app deleted (`feed.getSharedCoreDeletes`), and for each the record is read from the athlete's PDS. Only the PDS saying it isn't
 * there (`RecordNotFound`) queues the activity's ordinary delete, so a lying or stale index never deletes anything; a record still there,
 * or a read that fails, leaves the activity, and the next session asks again. The AppView drops the entry once the activity goes.
 */
@SingleIn(SessionScope::class)
@Inject
class FormyDeleteSweep(
    private val clients: SessionClients,
    private val sharePrefs: SharePrefsRepository,
    private val manager: ActivityManager,
    private val feed: FeedState,
    logger: Logger,
) {
    private val log = logger.withTag("FormyDeleteSweep")
    private val mutex = Mutex()
    private var startedThisSession = false

    /** Runs [run] the first time it's called in the session; later calls (a recomposed session) do nothing. */
    suspend fun runOncePerSession() {
        mutex.withLock {
            if (startedThisSession) return
            startedThisSession = true
        }
        run()
    }

    /** The activities deleted, by rkey. Never throws but for cancellation. */
    suspend fun run(): List<String> {
        val following = runSuspendCatching { sharePrefs.loadFollowDeletes() }.getOrNull() == true
        val listed = if (following) listed() else emptyList()
        return listed.filter { rkey ->
            runSuspendCatching { follow(rkey) }
                .onFailure { log.w(it) { "Couldn't follow another app's delete at $rkey" } }
                .getOrDefault(false)
        }
    }

    /** Deletes the activity at [rkey] once the PDS confirms the other app's record there is gone; true when it did. */
    private suspend fun follow(rkey: String): Boolean {
        // Throws on any failure but RecordNotFound, so only a confirmed absence goes on.
        if (clients.readOwnRepoRecord(Nsid.FORMY_ACTIVITY, rkey) != null) return false
        val uri = AtUri.of(clients.did, Nsid.FEED_ACTIVITY, rkey)
        val activity = if (uri in feed.deletes) null else ownActivity(uri)
        activity?.let { manager.delete(it, withRecordings = false) }
        return activity != null
    }

    /** The rkeys the AppView lists as deleted by another app; none when the call fails. */
    private suspend fun listed(): List<String> = runSuspendCatching {
        clients.appView.query(GetSharedCoreDeletes.method, NoParams).deletes.map { it.rkey }.distinct()
    }
        .onFailure { log.w(it) { "Couldn't list other apps' deletes" } }
        .getOrDefault(emptyList())

    /** The athlete's activity at [uri] as the AppView serves it; null when it's gone already. */
    private suspend fun ownActivity(uri: AtUri): ActivityView? =
        try {
            clients.appView.query(GetActivity.method, GetActivity.Params(uri)).activity
        } catch (e: XrpcException) {
            if (e.error != AppViewErrors.NOT_FOUND) throw e
            null
        }
}
