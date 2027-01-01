package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.di.SpacesSupport
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDefaultsRecord
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailVisibilities
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.capped
import io.github.solcott.activitytracker.lexicon.app.known
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.resolved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Who an activity and each of its [DetailCategory]s are shown to: [Visibility] values, no category wider than the activity. A category
 * missing from [details] is at [DetailCategory.defaultWhenUnset] ([tiers]): the activity's, but Only me for gear.
 */
data class VisibilityChoice(val activity: String = Visibility.PUBLIC, val details: Map<String, String> = emptyMap()) {
    /** Every [DetailCategory.all] at its visibility, capped at the activity's. */
    val tiers: Map<String, String>
        get() = DetailCategory.tiers(activity, details)

    /** This choice with every category narrowed to the activity if it's wider. */
    fun capped(): VisibilityChoice = copy(activity = Visibility.known(activity), details = tiers)

    /**
     * This choice with the activity at [visibility]. Each category keeps what was chosen for it, which [tiers] caps at the activity: a
     * narrowing narrows wider categories with it, and widening again gives them back, never past their own choice. A category left unset
     * keeps the activity's tier as it was, so a widening never widens it on its own.
     */
    fun withActivity(visibility: String): VisibilityChoice =
        copy(activity = Visibility.known(visibility), details = DetailCategory.all.associateWith { chosen(it) })

    /** This choice with [category] at [visibility], capped at the activity; the other categories keep what was chosen for them. */
    fun withCategory(category: String, visibility: String): VisibilityChoice =
        copy(
            details =
                DetailCategory.all.associateWith { chosen(it) } + (category to Visibility.capped(Visibility.known(visibility), activity)),
        )

    /** This choice with each of [categories] at the activity's tier. */
    fun matchingActivity(categories: Collection<String>): VisibilityChoice =
        categories.fold(this) { choice, category -> choice.withCategory(category, activity) }

    /** This choice with each of [categories] at its tier in [defaults], capped at this activity; the activity's own tier stays. */
    fun withDefaultsFor(categories: Collection<String>, defaults: VisibilityChoice): VisibilityChoice =
        categories.fold(this) { choice, category -> choice.withCategory(category, defaults.tiers.getValue(category)) }

    /** What was chosen for [category], uncapped, or its tier at the activity when unset. */
    private fun chosen(category: String): String =
        details[category]?.let(Visibility::known) ?: DetailCategory.defaultWhenUnset(category, Visibility.known(activity))

    /** Whether some category is narrower than the activity, so publishing needs details records in the tier spaces. */
    val splits: Boolean
        get() = tiers.values.any { it != Visibility.known(activity) }

    // Two choices that show everything to the same viewers are equal, however their categories are spelled out.
    override fun equals(other: Any?): Boolean =
        other is VisibilityChoice && Visibility.known(activity) == Visibility.known(other.activity) && tiers == other.tiers

    override fun hashCode(): Int = Visibility.known(activity).hashCode() * HASH_PRIME + tiers.hashCode()

    companion object {
        val PUBLIC = VisibilityChoice()
        private const val HASH_PRIME = 31
    }
}

/**
 * The athlete's default visibilities for new activities and their detail categories: the `actor.activityDefaults` record in their `self`
 * space, so every device they sign in on starts from the same ones. Read with the owner's session and kept for the session, and on this
 * device for when they can't be read ([lastKnown]). With no record they're Public, as they are for a session that can choose nothing else;
 * unreadable and never read here, they're unknown (null), never Public: the athlete then chooses who sees a new activity. Saves are queued
 * ([SelfRecordSaves]) and shown at once: a new activity on this device starts from them before they're sent, and the Activity defaults page
 * says they're waiting to upload. A session that can't write the record is refused before anything is queued.
 */
@SingleIn(SessionScope::class)
@Inject
class ActivityDefaults(
    private val db: AppDatabase,
    private val clients: SessionClients,
    private val clubPrefs: ClubFeedDefaults,
    saves: SelfRecordSaves,
) {
    private val setting =
        SelfSetting(
            clients,
            saves,
            Nsid.ACTOR_ACTIVITY_DEFAULTS,
            ActivityDefaultsRecord.serializer(),
            canUse = { clients.canUseSpaces },
            notFound = VisibilityChoice.PUBLIC,
            shown = { current.value = it },
            found = ::choiceOf,
        )

    /** Whether the athlete can choose anything but Public: not in a session signed in before access to their spaces. */
    val canChoose: Boolean
        get() = clients.canUseSpaces

    /** Whether a change is waiting to upload. */
    val waiting: Flow<Boolean> = saves.waiting(Nsid.ACTOR_ACTIVITY_DEFAULTS)

    /** Whether [canChoose] is false because the athlete's PDS doesn't host spaces, which signing in again can't change. */
    val spacesUnsupported: Boolean
        get() = clients.spacesSupport.value == SpacesSupport.Unsupported

    /** How a new activity's Show in club feeds starts (clubs/club-feed); not offered, and shown, when it can't be read. */
    suspend fun clubFeed(): ClubFeedStart = runSuspendCatching { clubPrefs.startForNewActivity() }.getOrDefault(ClubFeedStart())

    /**
     * The defaults read again, as Settings shows them on opening (another device may have changed them), or as last known; null when they
     * have never been read and can't be now.
     */
    suspend fun refresh(): VisibilityChoice? = setting.refresh().also { keep() }

    /** The last defaults read or saved this session; null until [load] has run once. */
    val current: StateFlow<VisibilityChoice?>
        field = MutableStateFlow<VisibilityChoice?>(null)

    /** The defaults, read once per session (again after a failed read), or null when they can't be read now. */
    suspend fun loadIfReadable(): VisibilityChoice? = setting.load().also { keep() }

    /**
     * What a new activity starts from (feed/activity-visibility): [loadIfReadable], else [lastKnown]; null when neither is known, so the
     * athlete has to choose. Public for a session that can choose nothing else.
     */
    suspend fun load(): VisibilityChoice? = if (canChoose) loadIfReadable() ?: lastKnown() else VisibilityChoice.PUBLIC

    /** The defaults this device last read or saved for the athlete, without asking their PDS; null when it never has. */
    suspend fun lastKnown(): VisibilityChoice? =
        current.value ?: runSuspendCatching { KeptActivityDefaults.read(db, clients.did) }.getOrNull()?.let(::choiceOf)

    private val keeping = Mutex()
    private var kept: VisibilityChoice? = null

    /** Keeps [current] on this device for [lastKnown]. Failing to only means asking the athlete later, so it never fails a read or save. */
    private suspend fun keep() {
        keeping.withLock {
            val shown = current.value?.takeIf { it != kept } ?: return
            runSuspendCatching { KeptActivityDefaults.keep(db, clients.did, recordOf(shown)) }.onSuccess { kept = shown }
        }
    }

    /**
     * Saves [choice] (each category capped at the activity) and returns what was saved: queued, and shown from now on. Only what changed
     * from the defaults as last shown is sent, laid over the record as stored then. Refuses a session that can't write the record, and
     * fails while the defaults have never been read: every category would then be sent, over what another device chose.
     */
    suspend fun save(choice: VisibilityChoice): VisibilityChoice =
        setting
            .save {
                val before = known()
                val capped = choice.capped()
                queue(recordOf(before), recordOf(capped), RejectedChange.SettingsPage.ActivityDefaults)
                show(capped)
                capped
            }
            .also { keep() }

    /** [choice] as stored, every category spelled out at its tier, so two choices differ only where they differ. */
    private fun recordOf(choice: VisibilityChoice) =
        ActivityDefaultsRecord(visibility = Visibility.known(choice.activity), details = DetailVisibilities.of(choice.tiers))

    /**
     * The record's choice, Public where it says nothing or doesn't decode (null: any client can write it). A category with no default
     * starts at [DetailCategory.defaultWhenUnset], and an old `chartsVisibility` is ignored ([ActivityDefaultsRecord.resolved]).
     */
    private fun choiceOf(record: ActivityDefaultsRecord?): VisibilityChoice =
        record?.resolved()?.let { (activity, details) -> VisibilityChoice(activity, details) } ?: VisibilityChoice.PUBLIC
}
