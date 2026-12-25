package io.github.solcott.activitytracker.app.posts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.mentions.FormSheetColumn
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionTextField
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.VisibilityPicker
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.sheetGround
import io.github.solcott.activitytracker.app.ui.string

/**
 * A host's quote sheet and delete confirmation (feed/quote-posts), from its [QuoteFields]: while it's quoting a post, a sheet with the post
 * being quoted, the athlete's words, and who may see the quote; while Delete asks, its confirmation.
 */
@Composable
fun QuoteSheetHost(fields: QuoteFields) {
    fields.quoting?.let { post ->
        AppBottomSheet(onDismiss = { fields.eventSink(QuoteEvent.Cancel) }, sheetState = rememberAppSheetState()) {
            QuoteSheet(fields, LabelText.name(post.author).string(), post.text)
        }
    }
    fields.confirmDelete?.let {
        AppConfirmDialog(
            title = QuoteSheetTexts.deleteTitle.string(),
            message = QuoteSheetTexts.deleteMessage.string(),
            confirmLabel = QuoteSheetTexts.deleteConfirm.string(),
            destructive = true,
            onConfirm = {
                fields.eventSink(QuoteEvent.ConfirmDelete(true))
            },
            onDismiss = { fields.eventSink(QuoteEvent.ConfirmDelete(false)) },
        )
    }
}

/** The quote sheet's content: the post being quoted, the athlete's words, the audience, and why a quote couldn't be posted. */
@Composable
fun QuoteSheet(fields: QuoteFields, quotedAuthor: String, quotedText: String?, modifier: Modifier = Modifier) {
    MentionHost(fields.mentions, modifier, ground = sheetGround) {
        Column(Modifier.fillMaxWidth()) {
            AppSheetHeader(
                title = QuoteSheetTexts.title.string(),
                cancelLabel = QuoteSheetTexts.cancel.string(),
                onCancel = { fields.eventSink(QuoteEvent.Cancel) },
                confirmLabel = QuoteSheetTexts.post.string(),
                onConfirm = { if (fields.canPost) fields.eventSink(QuoteEvent.Post) },
                confirmEnabled = fields.canPost,
            )
            FormSheetColumn {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(quotedAuthor, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    quotedText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3) }
                }
                MentionTextField(
                    fields.text,
                    fields.mentions,
                    label = QuoteSheetTexts.field.string(),
                    modifier = Modifier.testTag(TestTags.QUOTE_TEXT),
                    enabled = !fields.posting,
                )
                if (!fields.textValid) {
                    Text(
                        QuoteSheetTexts.tooLong.string(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                VisibilityPicker(
                    selected = fields.audience,
                    onSelect = { fields.eventSink(QuoteEvent.AudienceChanged(it)) },
                    approvesFollowers = false,
                    enabled = !fields.posting,
                    options = fields.audiences,
                )
                if (fields.publicOnly) {
                    Text(
                        QuoteSheetTexts.publicOnly.string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                fields.error?.let { ErrorText(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
