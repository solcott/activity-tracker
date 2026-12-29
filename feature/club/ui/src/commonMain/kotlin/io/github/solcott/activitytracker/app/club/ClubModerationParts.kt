package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.textfield.TextFieldState
import org.jetbrains.compose.resources.stringResource

// What club moderation leaves in the club (clubs/club-moderation): a taken-down post's dashed placeholder, a hidden one's collapse, and
// the author's notice with Appeal.

/** In a taken-down thread's or comment's place: [text] ("Taken down by Lone Peak Riders") inside a dashed outline. */
@Composable
internal fun TakenDownPlaceholder(text: String, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            modifier
                .fillMaxWidth()
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        color = outline,
                        cornerRadius = CornerRadius(PLACEHOLDER_CORNER.toPx()),
                        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH.toPx(), DASH.toPx()))),
                    )
                }
                .padding(16.dp),
    )
}

/** A thread or comment the club hid, collapsed: "Hidden by the club's moderators", then Show, which opens it. */
@Composable
internal fun HiddenCollapse(onShow: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            ClubModerationTexts.hidden.string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        AppGroupAction(ClubModerationTexts.show.string(), onShow)
    }
}

/** The author's notice over their own thread: what the club did and why, and Appeal (outlined) or where the appeal stands. */
@Composable
internal fun ModerationNoticeCard(notice: ModerationNotice, onAppeal: () -> Unit, modifier: Modifier = Modifier) {
    val appeal = ClubModerationTexts.appealState(notice.appeal)?.string()
    AppNotice(
        title = ClubModerationTexts.noticeTitle(notice).string(),
        line = listOfNotNull(ClubModerationTexts.noticeBody(notice).string(), appeal).joinToString("\n"),
        modifier = modifier,
        action =
            if (notice.offersAppeal) {
                { AppSecondaryButton(onClick = onAppeal) { Text(ClubModerationTexts.appeal.string()) } }
            } else {
                null
            },
    )
}

/** The appeal sheet: an optional [note] to the club's moderators, then Send. */
@Composable
internal fun AppealSheet(note: TextFieldState, sending: Boolean, onSend: () -> Unit, onClose: () -> Unit) {
    AppBottomSheet(onDismiss = onClose, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = ClubModerationTexts.appealTitle.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = onClose,
            confirmLabel = ClubModerationTexts.appealSend.string(),
            onConfirm = onSend,
            confirmEnabled = !sending,
        )
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(note, Modifier.fillMaxWidth(), label = ClubModerationTexts.appealNote.string(), enabled = !sending)
        }
    }
}

/** The club's rules to agree to before joining (clubs/club-moderation), numbered, then Agree and join (or request). */
@Composable
internal fun RulesSheet(state: ClubState) {
    val close = { state.eventSink(ClubEvent.CloseRules) }
    AppBottomSheet(onDismiss = close, sheetState = rememberAppSheetState()) {
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                ClubModerationTexts.rulesTitle.string(),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                ClubModerationTexts.rulesIntro(state.view?.basic?.displayName.orEmpty()).string(),
                style = MaterialTheme.typography.bodyLarge,
            )
            state.rules.forEachIndexed { index, rule ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        ClubModerationTexts.numberedRule(index + 1, rule.title).string(),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    rule.text
                        .takeIf { it.isNotBlank() }
                        ?.let {
                            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                AppTextButton(onClick = close) { Text(stringResource(Res.string.action_cancel)) }
                AppButton(onClick = { state.eventSink(ClubEvent.AgreeAndJoin) }, enabled = !state.acting) {
                    Text(state.rulesAgree.string())
                }
            }
        }
    }
}

private val PLACEHOLDER_CORNER = 12.dp
private val DASH = 4.dp
