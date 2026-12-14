package io.github.solcott.activitytracker.data.units

import co.touchlab.kermit.Logger
import com.github.michaelbull.retry.policy.RetryPolicy
import com.github.michaelbull.retry.policy.binaryExponentialBackoff
import com.github.michaelbull.retry.policy.continueIf
import com.github.michaelbull.retry.policy.plus
import com.github.michaelbull.retry.retry
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.mayPassIfTried
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.app.ProfileRecord
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The signed-in athlete's unit preference, stored as `units` on their `actor.profile` record so it follows them across devices. Until
 * [refresh] reads the record (or when it has no preference), [units] is [default], which comes from the device region.
 */
@SingleIn(SessionScope::class)
@Inject
class UnitsRepository(
    private val profiles: ProfileRepository,
    logger: Logger,
    private val default: UnitSystem = UnitSystem.defaultFor(deviceRegion()),
) {
    private val log = logger.withTag("UnitsRepository")

    val units: StateFlow<UnitSystem>
        field = MutableStateFlow(default)

    /** Bumped by each [set], so a read that started before it can't put back the value it replaced. */
    private var sets = 0

    /**
     * Loads the preference: first from the profile saves queued on this device, so a units save not sent yet shows even offline, then from
     * the profile record (with those saves laid over it). A read of the record that may pass if tried again (the PDS can't be reached, say
     * the app started offline) is tried again with backoff until one succeeds, so the saved units show once the PDS answers; until then
     * [units] keeps its value. One that fails the same way every time (refused, or a record that doesn't decode) stops it. Runs until it
     * reads, fails for good, or is cancelled.
     */
    suspend fun refresh() {
        val setsBefore = sets
        runSuspendCatching { profiles.queuedProfileRecord() }
            .onSuccess { record -> show(record, setsBefore) }
            .onFailure { e -> log.w(e) { "Couldn't read queued unit preference" } }
        runSuspendCatching {
            retry(retryPolicy) {
                runSuspendCatching { profiles.ownProfileRecord() }
                    .onFailure { e -> if (e.mayPassIfTried()) log.w(e) { "Couldn't load unit preference; trying again" } }
                    .getOrThrow()
            }
        }
            .onSuccess { record -> show(record, setsBefore) }
            .onFailure { e -> log.w(e) { "Couldn't load unit preference" } }
    }

    private fun show(record: ProfileRecord?, setsBefore: Int) {
        if (sets != setsBefore) return
        UnitSystem.fromToken(record?.units)?.let { units.value = it }
    }

    /**
     * Queues saving [value] to the profile record (data/outbox), changing only its `units`, and updates [units] at once; reverts and
     * rethrows if it can't be queued.
     */
    suspend fun set(value: UnitSystem) {
        val previous = units.value
        sets++
        units.value = value
        runSuspendCatching { profiles.saveUnits(value.token) }
            .onFailure { e ->
                units.value = previous
                throw e
            }
    }

    private companion object {
        val FIRST_RETRY = 2.seconds
        val MAX_RETRY = 5.minutes
        val retryPolicy: RetryPolicy<Throwable> =
            continueIf<Throwable> { it.failure.mayPassIfTried() } +
                binaryExponentialBackoff(min = FIRST_RETRY.inWholeMilliseconds, max = MAX_RETRY.inWholeMilliseconds)
    }
}
