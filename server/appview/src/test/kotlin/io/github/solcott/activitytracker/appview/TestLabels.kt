package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.labels.Label
import io.github.solcott.activitytracker.appview.labels.LabelStore
import kotlin.time.Clock
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * An unsigned label from [src], as `LabelStore` takes them after the subscriber verified them; [extra] adds fields such as `neg`, `cid` or
 * `exp`.
 */
fun testLabel(src: String, uri: String, value: String, cts: String = "2026-10-21T10:00:00Z", extra: Map<String, Any> = emptyMap()) =
    Label(mapOf("ver" to 1L, "src" to src, "uri" to uri, "val" to value, "cts" to cts) + extra)

/**
 * Stores one [testLabel] from [labeler] on [subject] at [seq] through a [LabelStore] over [db], as the labeler's subscriber would, trusting
 * [labeler] first so the label applies.
 */
@Suppress("LongParameterList") // A label's fields, and the store's.
fun applyTestLabel(
    db: Database,
    labeler: String,
    subject: String,
    value: String,
    seq: Long = 1,
    cts: String = "2026-10-21T10:00:00Z",
    extra: Map<String, Any> = emptyMap(),
    clock: Clock = Clock.System,
) = runBlocking {
    LabelSources.trusted = listOf(labeler)
    LabelStore(db, labeler, null, clock).apply(labeler, seq, listOf(testLabel(labeler, subject, value, cts, extra)))
}

/** `neg: true` when [neg], and `cid` when given, as [testLabel]'s extra fields. */
fun labelExtras(neg: Boolean = false, cid: String? = null, exp: String? = null): Map<String, Any> = buildMap {
    if (neg) put("neg", true)
    cid?.let { put("cid", it) }
    exp?.let { put("exp", it) }
}
