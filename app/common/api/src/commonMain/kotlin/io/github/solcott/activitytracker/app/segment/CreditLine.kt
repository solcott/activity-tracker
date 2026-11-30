package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText

/**
 * One line of a credit: a segment's or a dive site's data credit, or a trail's official photo or description (segments/segment-records,
 * segments/path-media). It says [text], and links to [url] when it has one: the whole line, or only [linked] when it's set, the part of the
 * line naming the licence ("Photo: Draper City · CC BY 4.0", "CC BY 4.0" linking to its deed). Every credit is a list of these, which both
 * UIs draw one way (`CreditLines`).
 */
@Immutable data class CreditLine(val text: AppText, val url: String? = null, val linked: String? = null)
