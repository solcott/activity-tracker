package io.github.solcott.activitytracker.lexicon

/**
 * Where each of [text]'s grapheme clusters (what a reader sees as one character: "é" as `e` and a combining accent, a flag, a ZWJ family
 * emoji) ends, as UTF-16 indices in order. Each platform's own Unicode text segmentation draws them: `java.text.BreakIterator` on the JVM
 * and Android (the AppView's too), Foundation's composed character sequences on iOS, `Intl.Segmenter` on the web.
 */
internal expect fun graphemeEnds(text: String): List<Int>

/** How many grapheme clusters [text] holds: what a lexicon's `maxGraphemes` counts, as the AppView counts it. */
fun graphemeCount(text: String): Int = graphemeEnds(text).size
