package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic

/**
 * A feed card's author line (activities, import batches, posts): [author]'s avatar, blurred when their account's labels say so (the card's
 * own labels blur only its media, never the avatar), beside their name, anything [beside] it (a visibility badge), and the lines [below] it
 * (when, and with whom). [detail] instead follows the name on its line, muted and wrapping under it ("· Today at 7:12 AM · with Carol"
 * after "Bob", feed/feed-cards). With [onClick] the line opens the athlete. [avatarSize] is the avatar's: 32dp on a card, smaller in a
 * byline under what someone wrote (a club report's subject), larger heading a thread.
 */
@Composable
fun AuthorHeader(
    author: ProfileViewBasic,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    avatarSize: Dp = 32.dp,
    beside: @Composable RowScope.() -> Unit = {},
    detail: String? = null,
    below: @Composable ColumnScope.() -> Unit = {},
) {
    val name = LabelText.name(author).string()
    Row(
        modifier.then(
            if (onClick != null) {
                // A line of its own, not running text, so it keeps the minimum touch height (48dp on a phone) while its padding stays
                // compact beside the avatar.
                Modifier.highlight(placement = HighlightPlacement.Bleed)
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = LocalMinimumInteractiveComponentSize.current)
                    .highlightInset(compact = true)
            } else {
                Modifier
            },
        ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(author.avatar, name, avatarSize, blur = ModerationDecision.mediaOf(null, author.labels))
        Column(Modifier.weight(1f, fill = false)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (detail == null) {
                    Text(name, style = MaterialTheme.typography.labelLarge)
                } else {
                    val muted = MaterialTheme.colorScheme.onSurfaceVariant
                    val small = MaterialTheme.typography.bodySmall
                    Text(
                        buildAnnotatedString {
                            append(name)
                            withStyle(SpanStyle(color = muted, fontSize = small.fontSize, fontWeight = FontWeight.Normal)) {
                                append(" ")
                                append(detail)
                            }
                        },
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                beside()
            }
            below()
        }
    }
}
