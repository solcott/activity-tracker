@file:OptIn(ExperimentalWasmJsInterop::class)

package io.github.solcott.activitytracker.lexicon

@Suppress("UnusedParameter") // Read by the JavaScript.
private fun segmentEnds(text: String): JsArray<JsNumber> =
    js("Array.from(new Intl.Segmenter(undefined, { granularity: 'grapheme' }).segment(text), (s) => s.index + s.segment.length)")

internal actual fun graphemeEnds(text: String): List<Int> {
    val ends = segmentEnds(text)
    return List(ends.length) { checkNotNull(ends[it]).toInt() }
}
