package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle

/**
 * [content] as tall as one line of [style], centred in it: what leads a text in that style stays by its first line however many it wraps
 * to.
 */
@Composable
fun FirstLineBox(style: TextStyle, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.Center, content = content)
}
