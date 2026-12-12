package io.github.solcott.activitytracker.app.host

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.record.RecordingPill
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.RecordedSport
import io.github.solcott.activitytracker.location.RecordingState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * The session's hold on the recorder (record/gps-recording, ui/app-shell), so the host names no platform type: an unfinished recording
 * offered back when the session opens, the recording in progress as the shell's pill shows it, and its pause and resume.
 */
interface RecordingControl {
    /** Brings back what was being recorded for [did] before the app stopped, and says whether Record should open on it. */
    suspend fun recover(did: Did): Boolean

    /**
     * The recording in progress of [did]'s (or of no account's) as the pill shows it, its time moving each second while it runs; null while
     * none.
     */
    fun live(did: Did): Flow<RecordingPill?>

    fun pause()

    fun resume()

    /** No recorder: nothing to recover, nothing recording. */
    object None : RecordingControl {
        override suspend fun recover(did: Did): Boolean = false

        override fun live(did: Did): Flow<RecordingPill?> = flowOf(null)

        override fun pause() = Unit

        override fun resume() = Unit
    }
}

/** [RecordingControl] over the app's recorder. */
@ContributesBinding(SessionScope::class)
@Inject
class RecorderControl(private val recorder: ActivityRecorder, private val clock: Clock) : RecordingControl {
    override suspend fun recover(did: Did): Boolean {
        recorder.recover(did.value)
        val state = recorder.state.value
        return state.recovered || state.inProgressFor(did.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun live(did: Did): Flow<RecordingPill?> =
        combine(recorder.state, recorder.sport) { state, sport -> Live(state, sport) }
            .flatMapLatest { live ->
                val state = live.state
                when {
                    state.status == RecordingState.Status.Idle || (state.did != null && state.did != did.value) -> flowOf(null)
                    state.status == RecordingState.Status.Paused -> flowOf(pill(live))
                    // Running: the time moves on the second, so each tick lands as its whole second turns.
                    else ->
                        flow {
                            while (true) {
                                emit(pill(live))
                                val elapsed = state.elapsed(clock.now())
                                delay(1.seconds - (elapsed - elapsed.inWholeSeconds.seconds))
                            }
                        }
                }
            }
            .distinctUntilChanged()

    private fun pill(live: Live): RecordingPill =
        RecordingPill(
            elapsedSeconds = live.state.elapsed(clock.now()).inWholeSeconds,
            distanceMeters = live.state.distanceMeters,
            sport = live.sport?.sport,
            paused = live.state.status == RecordingState.Status.Paused,
        )

    override fun pause() = recorder.pause()

    override fun resume() = recorder.resume()

    private class Live(val state: RecordingState, val sport: RecordedSport?)
}
