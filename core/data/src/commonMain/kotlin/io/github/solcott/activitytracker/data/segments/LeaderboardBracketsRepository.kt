package io.github.solcott.activitytracker.data.segments

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.SelfSetting
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.LeaderboardBracketsRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The athlete's choice of age, weight and gender leaderboards (segments/leaderboard-brackets): the `actor.leaderboardBrackets` record (rkey
 * `self`) in their `self` space, which exists only while the choice is on and holds only the [LeaderboardBrackets] computed here from their
 * own details, never the details. Saves are queued ([SelfRecordSaves]) and shown at once, like [SegmentPrefsRepository]'s; turning it off
 * queues deleting the record. While it's on, [refreshOnSave] keeps the brackets current for the session.
 */
@SingleIn(SessionScope::class)
@Inject
class LeaderboardBracketsRepository(
    private val clients: SessionClients,
    private val profiles: ProfileRepository,
    private val clock: Clock,
    logger: Logger,
    saves: SelfRecordSaves,
) {
    private val logger = logger.withTag("LeaderboardBracketsRepository")

    private val setting =
        SelfSetting(
            clients,
            saves,
            Nsid.ACTOR_LEADERBOARD_BRACKETS,
            LeaderboardBracketsRecord.serializer(),
            canUse = { canUse },
            notFound = Choice(on = false, brackets = null),
            shown = { choice ->
                current.value = choice.on
                stored = choice.brackets
            },
        ) { record ->
            // A record that doesn't decode has no brackets, so the next refresh rewrites it.
            Choice(on = true, record?.let { LeaderboardBrackets(it.ageGroup, it.weightClass, it.gender) })
        }

    /** Whether a change is waiting to upload. */
    val waiting: Flow<Boolean> = saves.waiting(Nsid.ACTOR_LEADERBOARD_BRACKETS)

    /** Whether the choice is on, as last read or saved this session; null until it has been read. */
    val current: StateFlow<Boolean?>
        field = MutableStateFlow<Boolean?>(null)

    /** The brackets as stored, as last read or written this session; null when off or not read. */
    private var stored: LeaderboardBrackets? = null

    /** Whether this session can use the choice: not one signed in before its `space:` grant listed the record. */
    val canUse: Boolean
        get() = clients.canWriteToSpaces(Nsid.ACTOR_LEADERBOARD_BRACKETS)

    /** The choice, read once per session; null when it can't be read now (or this session can't use it). */
    suspend fun load(): Boolean? = setting.load()?.on

    /** The choice read again, as Settings shows it on opening: another device may have changed it. Null when it can't be read now. */
    suspend fun reload(): Boolean? = setting.refresh()?.on

    /**
     * Turns the choice on, queuing the brackets from the athlete's details as they're stored now, or off, queuing the record's delete, and
     * returns it. Throws if the details can't be read, keeping the choice saved before, and refuses a session that can't write it.
     */
    suspend fun save(on: Boolean): Boolean = setting.save {
        if (on) {
            write(bracketsOf(profiles.ownProfile().details))
        } else {
            delete(RejectedChange.SettingsPage.SegmentsAndGroups)
            show(Choice(on = false, brackets = null))
        }
        on
    }

    /**
     * For the session: once at its start, from the details as stored, and after each profile save ([ProfileRepository.savedDetails]), from
     * the details saved, rewrites the brackets while the choice is on and only when one changed (a birthday, an edit). Best effort: a
     * failure is logged and left for the next session or save.
     */
    suspend fun refreshOnSave() {
        profiles.savedDetails.collect { details ->
            if (!canUse) return@collect
            runSuspendCatching { refresh(details) }.onFailure { e -> logger.w(e) { "Couldn't refresh the leaderboard brackets" } }
        }
    }

    /** Rewrites the brackets from [details] (or the details as stored, when null) if the choice is on and one of them changed. */
    internal suspend fun refresh(details: ProfileDetails? = null) {
        if (setting.load()?.on != true) return
        setting.save {
            // Turned off since it was read: nothing to rewrite.
            if (shownNow?.on != true) return@save
            val brackets = bracketsOf(details ?: profiles.ownProfile().details)
            if (brackets != stored) write(brackets)
        }
    }

    private fun bracketsOf(details: ProfileDetails): LeaderboardBrackets =
        LeaderboardBrackets.of(details, clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date)

    private suspend fun SelfSetting<LeaderboardBracketsRecord, Choice>.Saving.write(brackets: LeaderboardBrackets) {
        val now = clock.now()
        queue(stored?.let { recordOf(it, now) }, recordOf(brackets, now), RejectedChange.SettingsPage.SegmentsAndGroups)
        show(Choice(on = true, brackets))
    }

    private fun recordOf(brackets: LeaderboardBrackets, at: Instant) =
        LeaderboardBracketsRecord(
            updatedAt = at,
            ageGroup = brackets.ageGroup,
            weightClass = brackets.weightClass,
            gender = brackets.gender,
        )

    /** The record as read or saved: whether it exists, and its brackets. */
    private class Choice(val on: Boolean, val brackets: LeaderboardBrackets?)
}
