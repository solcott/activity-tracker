package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/**
 * How this platform hands a page's link on (ui/share-link): the system share sheet on Android ([copies] false), the clipboard on desktop
 * and web ([copies] true, after which the page says "Link copied"). [share] starts it and returns at once.
 */
@Immutable class LinkSharer(val copies: Boolean, val share: (String) -> Unit)

/** This platform's [LinkSharer]. */
@Composable expect fun rememberLinkSharer(): LinkSharer
