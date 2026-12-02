package io.github.solcott.activitytracker.data.text

import doist.x.normalize.Form
import doist.x.normalize.normalize

/**
 * [text] without diacritics, so "Côte" matches "cote": decomposed (NFD) and its combining marks dropped, the same on every platform. Case
 * is left as is.
 */
fun stripDiacritics(text: String): String = text.normalize(Form.NFD).filterNot { it.category == CharCategory.NON_SPACING_MARK }

/** [text] as a search compares it: without diacritics, lower case and trimmed, so " Pötato" matches "potato". */
fun searchKey(text: String): String = stripDiacritics(text).lowercase().trim()
