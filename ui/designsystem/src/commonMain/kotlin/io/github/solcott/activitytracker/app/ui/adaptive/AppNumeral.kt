package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A numbered row's grey numeral disc (sign-in's promises, a sent report's next steps; DESIGN.md "Sign-in"): [number] semibold on the
 * surface's highest tone, in ink, never the brand colour.
 */
@Composable
fun AppNumeral(number: Int, modifier: Modifier = Modifier) {
    Box(
        modifier.size(28.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}
