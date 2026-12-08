package io.github.solcott.activitytracker.data.profile

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.activity.TrainingVisibility
import io.github.solcott.activitytracker.data.activity.readOwnRepoRecord
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import io.github.solcott.activitytracker.lexicon.app.RKEY
import kotlin.time.Clock

/** The athlete's training visibility as their profile and their queued profile saves hold it. */
@ContributesBinding(SessionScope::class)
@Inject
class ProfileTrainingVisibility(private val db: AppDatabase, private val clients: SessionClients, private val clock: Clock) :
    TrainingVisibility {
    override suspend fun saved(): String? = clients.ownTrainingVisibility()

    override suspend fun queued(): String? = db.queuedTrainingVisibility(clients.did.value, clock)
}

/**
 * Where the signed-in athlete's training details are as saved now, from their PDS rather than the AppView: a visibility, or null when they
 * have none. Training held in two places (a failed move) counts at the wider.
 */
internal suspend fun SessionClients.ownTrainingVisibility(): String? {
    val (details, visibility) = ownDetails(ownProfileRecord(), if (canUseSpaces) tiers.own() else emptyMap())
    return if (DetailGroup.Training.isSet(details)) DetailGroup.Training.visibility(visibility) else null
}

/** The signed-in athlete's own profile record, read from their PDS (not the AppView, which may lag); null if they have none. */
internal suspend fun SessionClients.ownProfileRecord(): ProfileRecord? =
    readOwnRepoRecord(Nsid.ACTOR_PROFILE, ProfileRecord.RKEY)?.let { AtJson.decodeFromJsonElement(ProfileRecord.serializer(), it.value) }
