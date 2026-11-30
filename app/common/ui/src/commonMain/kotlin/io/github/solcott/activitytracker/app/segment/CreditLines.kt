package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

/**
 * A credit's [lines] one after another, in the caller's column: a segment's or a dive site's data credit, or a trail's photo or description
 * ([CreditLine], which the native pages draw the same way).
 */
@Composable
fun CreditLines(lines: ImmutableList<CreditLine>) {
    lines.forEach { CreditLineText(it) }
}

/**
 * One credit line, muted in [color]: a line that links whole is a link of its own, its text lined up with the lines around it and its
 * highlight reaching past them; one whose licence's name links ([CreditLine.linked]) links that name alone, in [link].
 */
@Composable
fun CreditLineText(
    line: CreditLine,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    link: Color? = null,
) {
    val text = line.text.string()
    val url = line.url
    val linked = line.linked
    when {
        url == null -> Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = color)
        linked == null -> {
            val uriHandler = LocalUriHandler.current
            Text(
                text,
                modifier
                    .highlight(placement = HighlightPlacement.Bleed)
                    .clickable(role = Role.Button) { uriHandler.openUri(url) }
                    .highlightInset(compact = true),
                style = MaterialTheme.typography.labelLarge,
                color = link ?: MaterialTheme.colorScheme.primary,
            )
        }
        else -> {
            val linkColor = link ?: MaterialTheme.colorScheme.primary
            val annotated =
                remember(text, url, linked, linkColor) {
                    buildAnnotatedString {
                        val at = text.lastIndexOf(linked)
                        if (at < 0) {
                            append(text)
                        } else {
                            append(text.substring(0, at))
                            withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = linkColor)))) { append(linked) }
                            append(text.substring(at + linked.length))
                        }
                    }
                }
            BasicText(annotated, modifier, style = MaterialTheme.typography.bodySmall.merge(TextStyle(color = color)))
        }
    }
}
