package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.GetClubs
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Whether the athlete's activities show in club feeds (clubs/club-feed): [hideByDefault] starts each new activity kept off them, and
 * [hiddenClubs]' feeds show none of their activities. And whether they're in club stats (clubs/club-stats): [statsHidden] leaves every
 * club's totals and boards, and [statsHiddenClubs] those clubs'. And which clubs that show their members list them to non-members
 * ([listedClubs]; clubs/club-membership), none by default.
 */
data class ClubFeedChoices(
    val hideByDefault: Boolean = false,
    val hiddenClubs: Set<Did> = emptySet(),
    val statsHidden: Boolean = false,
    val statsHiddenClubs: Set<Did> = emptySet(),
    val listedClubs: Set<Did> = emptySet(),
) {
    fun shownIn(club: Did): Boolean = club !in hiddenClubs

    /** Whether [club]'s stats list the athlete: neither left for every club nor for it. */
    fun listedInStats(club: Did): Boolean = !statsHidden && club !in statsHiddenClubs

    /** Whether [club], if it shows its members, lists the athlete to non-members. */
    fun shownToNonMembers(club: Did): Boolean = club in listedClubs

    /** These choices with [club]'s feed showing the athlete's activities or not. */
    fun withShownIn(club: Did, show: Boolean): ClubFeedChoices = copy(hiddenClubs = if (show) hiddenClubs - club else hiddenClubs + club)

    /** These choices with [club]'s stats listing the athlete or not. */
    fun withListedInStats(club: Did, listed: Boolean): ClubFeedChoices =
        copy(statsHiddenClubs = if (listed) statsHiddenClubs - club else statsHiddenClubs + club)

    /** These choices with [club] listing the athlete to its non-members or not. */
    fun withShownToNonMembers(club: Did, shown: Boolean): ClubFeedChoices =
        copy(listedClubs = if (shown) listedClubs + club else listedClubs - club)

    companion object {
        /** No record: every club's feed shows their activities. */
        val DEFAULT = ClubFeedChoices()
    }
}

/**
 * How a new activity's Show in club feeds starts (clubs/club-feed): [offered] only to an athlete in a club, and off ([hidden]) when they
 * keep activities off club feeds by default.
 */
data class ClubFeedStart(val offered: Boolean = false, val hidden: Boolean = false)

/**
 * The athlete's club feed choices: the `actor.clubPrefs` record in their `self` space. Read once per session (again after a failed read,
 * and on [refresh]). Saves are queued ([SelfRecordSaves]) and shown at once; only the clubs a save added or removed change when it's sent,
 * so a club another device turned off stays off. A session that can't write the record is refused before anything is queued.
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // One setter per club choice, over the one queued record.
class ClubPrefsRepository(private val clients: SessionClients, private val clock: Clock, private val saves: SelfRecordSaves) {
    private val mutex = Mutex()

    /** Whether a change is waiting to upload. */
    val waiting: Flow<Boolean> = saves.waiting(Nsid.ACTOR_CLUB_PREFS)

    /** The choices as last read or saved this session; null until read. */
    val current: StateFlow<ClubFeedChoices?>
        field = MutableStateFlow<ClubFeedChoices?>(null)

    /** Whether this session may write the choices: not one signed in before its `space:` grant listed them. */
    val canUse: Boolean
        get() = clients.canWriteToSpaces(Nsid.ACTOR_CLUB_PREFS)

    /** The choices, read once per session; the defaults when they can't be read now. */
    suspend fun load(): ClubFeedChoices = mutex.withLock { current.value ?: read()?.also { current.value = it } } ?: ClubFeedChoices.DEFAULT

    /**
     * Whether the athlete is in a club, asked of the AppView until it says yes (a failed ask counts as no): one who joins their first club
     * this session is offered the choice on their next activity.
     */
    suspend fun inAnyClub(): Boolean =
        inClub ||
            (runSuspendCatching { clients.appView.query(GetClubs.method, GetClubs.Params(limit = 1)).clubs.isNotEmpty() }.getOrNull()
                    ?: false)
                .also { inClub = it }

    private var inClub = false

    /** How a new activity's Show in club feeds starts: offered in a club, and from the default. */
    suspend fun startForNewActivity(): ClubFeedStart = ClubFeedStart(offered = inAnyClub(), hidden = load().hideByDefault)

    /** The choices read again, as Settings shows them on opening: another device may have changed them. */
    suspend fun refresh(): ClubFeedChoices =
        mutex.withLock { read()?.also { current.value = it } ?: current.value } ?: ClubFeedChoices.DEFAULT

    /** Saves whether new activities start shown in club feeds. Throws if it can't be saved, keeping the earlier choice. */
    suspend fun setShowByDefault(show: Boolean): ClubFeedChoices = save { it.copy(hideByDefault = !show) }

    /** Saves whether [club]'s feed shows the athlete's activities. Throws if it can't be saved, keeping the earlier choice. */
    suspend fun setShownIn(club: Did, show: Boolean): ClubFeedChoices = save { it.withShownIn(club, show) }

    /** Saves whether every club's stats leave the athlete out. Throws if it can't be saved, keeping the earlier choice. */
    suspend fun setStatsHidden(hidden: Boolean): ClubFeedChoices = save { it.copy(statsHidden = hidden) }

    /** Saves whether [club]'s stats list the athlete. Throws if it can't be saved, keeping the earlier choice. */
    suspend fun setClubStatsHidden(club: Did, hidden: Boolean): ClubFeedChoices = save { it.withListedInStats(club, !hidden) }

    /**
     * Saves whether [club] lists the athlete to its non-members (when it shows its members). Throws if it can't be saved, keeping the
     * earlier choice.
     */
    suspend fun setListedIn(club: Did, listed: Boolean): ClubFeedChoices = save { it.withShownToNonMembers(club, listed) }

    private suspend fun save(change: (ClubFeedChoices) -> ClubFeedChoices): ClubFeedChoices = mutex.withLock {
        clients.requireSpacesFor(Visibility.SELF, Nsid.ACTOR_CLUB_PREFS)
        // What the athlete last saw: only what this save changes from it is sent, so another device's choices since are kept.
        val before = current.value ?: read() ?: error("Club choices can't be read now")
        val changed = change(before)
        // Past the record's limit a newly left club couldn't be stored, so the change is refused rather than shown as saved.
        require(changed.hiddenClubs.size <= ClubPrefsRecord.MAX_HIDDEN_CLUBS || changed.hiddenClubs.size <= before.hiddenClubs.size) {
            "At most ${ClubPrefsRecord.MAX_HIDDEN_CLUBS} clubs can be turned off"
        }
        require(
            changed.statsHiddenClubs.size <= ClubPrefsRecord.MAX_HIDDEN_CLUBS ||
                changed.statsHiddenClubs.size <= before.statsHiddenClubs.size,
        ) {
            "At most ${ClubPrefsRecord.MAX_HIDDEN_CLUBS} clubs' stats can be left"
        }
        require(changed.listedClubs.size <= ClubPrefsRecord.MAX_HIDDEN_CLUBS || changed.listedClubs.size <= before.listedClubs.size) {
            "At most ${ClubPrefsRecord.MAX_HIDDEN_CLUBS} clubs can list you"
        }
        val choices =
            changed.copy(
                hiddenClubs = changed.hiddenClubs.sortedBy { it.value }.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS).toSet(),
                statsHiddenClubs = changed.statsHiddenClubs.sortedBy { it.value }.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS).toSet(),
                listedClubs = changed.listedClubs.sortedBy { it.value }.take(ClubPrefsRecord.MAX_HIDDEN_CLUBS).toSet(),
            )
        val now = clock.now()
        saves.save(
            Nsid.ACTOR_CLUB_PREFS,
            ClubPrefsRecord.serializer(),
            recordOf(before, now),
            recordOf(choices, now),
            RejectedChange.SettingsPage.Clubs,
        )
        current.value = choices
        choices
    }

    private fun recordOf(choices: ClubFeedChoices, at: Instant) =
        ClubPrefsRecord(
            updatedAt = at,
            hideByDefault = choices.hideByDefault.takeIf { it },
            hiddenClubs = choices.hiddenClubs.toList().ifEmpty { null },
            statsHidden = choices.statsHidden.takeIf { it },
            statsHiddenClubs = choices.statsHiddenClubs.toList().ifEmpty { null },
            listedClubs = choices.listedClubs.toList().ifEmpty { null },
        )

    /** The stored choices; null when they can't be read now. No record, or one that doesn't decode, is the defaults. */
    private suspend fun read(): ClubFeedChoices? =
        if (!canUse) null
        else
            saves.readSetting(
                Nsid.ACTOR_CLUB_PREFS,
                ClubPrefsRecord.RKEY,
                ClubPrefsRecord.serializer(),
                notFound = ClubFeedChoices.DEFAULT,
            ) { record ->
                record?.let {
                    ClubFeedChoices(
                        hideByDefault = it.hideByDefault == true,
                        hiddenClubs = it.hiddenClubs.orEmpty().toSet(),
                        statsHidden = it.statsHidden == true,
                        statsHiddenClubs = it.statsHiddenClubs.orEmpty().toSet(),
                        listedClubs = it.listedClubs.orEmpty().toSet(),
                    )
                } ?: ClubFeedChoices.DEFAULT
            }
}
