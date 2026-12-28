package io.github.solcott.activitytracker.data.feedstate

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Streams the athlete rebuilt this session (a combined activity's new sources or members), by activity URI. The AppView serves the old
 * streams until Jetstream brings it the new records, so its reads are laid over with these until it serves the same data, as
 * [LocalRewrites] does for records.
 */
class LocalStreams {
    /** Null for an activity whose streams went (a manual entry whose sets were all removed). */
    private val streams = MutableStateFlow(emptyMap<String, GetActivityStreams.Output?>())

    fun set(uri: AtUri, output: GetActivityStreams.Output) = streams.update { it + (uri.value to output) }

    /** Shows [uri] with no streams, until the AppView has none for it either. */
    fun remove(uri: AtUri) = streams.update { it + (uri.value to null) }

    /** Drops what was [set] or [remove]d for [uri], whose change was discarded: the AppView's streams show again. */
    fun forget(uri: AtUri) = streams.update { it - uri.value }

    /** Whether [uri] has streams [set] or [remove]d here that the AppView hasn't caught up with. */
    fun holds(uri: AtUri): Boolean = uri.value in streams.value

    /** What [uri] shows from here; null when it shows no streams, or [holds] nothing. */
    fun held(uri: AtUri): GetActivityStreams.Output? = streams.value[uri.value]

    /**
     * [served] (null when the AppView has none for [uri]), or the streams the athlete rebuilt [uri] with, until the AppView serves them.
     */
    fun applyTo(uri: AtUri, served: GetActivityStreams.Output?): GetActivityStreams.Output? {
        val held = streams.value
        if (uri.value !in held) return served
        val mine = held[uri.value]
        val caughtUp = served?.data == mine?.data
        if (caughtUp) streams.update { it - uri.value }
        return if (caughtUp) served else mine
    }
}
