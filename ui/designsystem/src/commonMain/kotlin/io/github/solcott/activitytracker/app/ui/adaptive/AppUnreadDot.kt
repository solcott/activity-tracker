package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The mark of a row the athlete hasn't seen (a club's discussion, an Inbox comment): a small dot in the text's own ink, before its first
 * words. Decorative: the row says it's new in what it reads aloud.
 */
@Composable
fun AppUnreadDot(modifier: Modifier = Modifier) {
    Box(modifier.size(SIZE).background(MaterialTheme.colorScheme.onSurface, CircleShape))
}

private val SIZE = 6.dp
