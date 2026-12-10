package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.RKEY
import io.github.solcott.activitytracker.lexicon.app.SharePrefsRecord
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Whether the athlete shares their Public activities with other apps (feed/formy-mirror): the `actor.sharePrefs` record in their `self`
 * space, off when missing or unreadable. Read once per session ([SelfSetting]); saves are queued ([SelfRecordSaves]) and shown at once, and
 * each queues the backfill or withdrawal of the athlete's for-my records ([FormyMirror]). A session whose grant predates the record
 * ([canUse]) can't turn it on, and is told to sign in again.
 */
@SingleIn(SessionScope::class)
@Inject
class SharePrefsRepository(
    private val clients: SessionClients,
    private val clock: Clock,
    saves: SelfRecordSaves,
    private val mirror: FormyMirror,
) {
    private val setting =
        SelfSetting(
            clients,
            saves,
            Nsid.ACTOR_SHARE_PREFS,
            SharePrefsRecord.serializer(),
            canUse = { canUse },
            notFound = false,
            shown = {
                current.value = it
                mirror.sharing = it
            },
        ) { record ->
            record?.formy == true
        }

    // Following other apps' deletes (feed/formy-adoption): another field of the same record, on when absent. Each save queues only the
    // field it changes, so the two never overwrite each other.
    private val follow =
        SelfSetting(
            clients,
            saves,
            Nsid.ACTOR_SHARE_PREFS,
            SharePrefsRecord.serializer(),
            canUse = { canUse },
            notFound = true,
            shown = { followDeletes.value = it },
        ) { record ->
            record?.followDeletes != false
        }

    /** Whether a change is waiting to upload. */
    val waiting: Flow<Boolean> = saves.waiting(Nsid.ACTOR_SHARE_PREFS)

    /** The setting as last read or saved this session; null until it has been read. */
    val current: StateFlow<Boolean?>
        field = MutableStateFlow<Boolean?>(null)

    /**
     * Whether an activity here is deleted when the athlete deletes, in another app, that app's record at its rkey (feed/formy-adoption), as
     * last read or saved this session; null until read. On when never set.
     */
    val followDeletes: StateFlow<Boolean?>
        field = MutableStateFlow<Boolean?>(null)

    /** Whether this session's grant lets it write the setting. */
    val canUse: Boolean
        get() = clients.canWriteToSpaces(Nsid.ACTOR_SHARE_PREFS)

    /** The setting, read once per session; null when it can't be read now (or this session can't use it). */
    suspend fun load(): Boolean? = setting.load()

    /** The setting read again, as Settings shows it on opening. */
    suspend fun refresh(): Boolean? = setting.refresh()

    /** Following deletes, read once per session; null when it can't be read now. */
    suspend fun loadFollowDeletes(): Boolean? = follow.load()

    /** Following deletes read again, as Settings shows it on opening. */
    suspend fun refreshFollowDeletes(): Boolean? = follow.refresh()

    /** Saves following deletes ([on]) and returns it, queued and shown at once. Refuses a session that can't write the record. */
    suspend fun saveFollowDeletes(on: Boolean): Boolean = follow.save {
        val before = known()
        val now = clock.now()
        queue(
            SharePrefsRecord(updatedAt = now, followDeletes = before.takeUnless { it }),
            SharePrefsRecord(updatedAt = now, followDeletes = on),
            RejectedChange.SettingsPage.ActivityDefaults,
        )
        show(on)
        on
    }

    /**
     * Saves [share] and returns it: queued, then the backfill (on) or withdrawal (off) of the athlete's for-my records queued after it,
     * which replaces any of the other still waiting. Refuses a session that can't write the record.
     */
    suspend fun save(share: Boolean): Boolean = setting.save {
        val before = known()
        val now = clock.now()
        queue(
            SharePrefsRecord(updatedAt = now, formy = before.takeIf { it }),
            SharePrefsRecord(updatedAt = now, formy = share),
            RejectedChange.SettingsPage.ActivityDefaults,
        )
        show(share)
        mirror.queueSettingChange(share)
        share
    }

    companion object {
        /** Whether the athlete's stored setting, read from their `self` space now, says share. For the outbox's operations. */
        suspend fun storedOn(clients: SessionClients): Boolean =
            clients
                .readOwn(Nsid.ACTOR_SHARE_PREFS, SharePrefsRecord.RKEY, clients.selfSpace)
                ?.let { AtJson.decodeOrNull(SharePrefsRecord.serializer(), it) }
                ?.formy == true
    }
}
