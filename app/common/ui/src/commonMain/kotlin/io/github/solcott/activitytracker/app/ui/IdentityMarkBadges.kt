package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState

/**
 * The header's identity chips (identity/outside-verifications, identity/reserved-names), placed in its badge row after the domain badge: "✓
 * Verified by Bluesky", or, on the subject's own page while nothing counts, "Bluesky's verification paused", then "Name reserved". Each is
 * a neutral [MarkBadge] that opens a short sheet: the verifiers with their dates, the pause and how it ends, or why the page shows its
 * handle. [name] is the name the header shows, which the verified sheet's rows name; [club] picks the club's wording of the reserved sheet.
 * Emits nothing when [marks] has no chip. iOS draws the same as `IdentityMarkBadges`.
 */
@Composable
fun IdentityMarkBadges(marks: IdentityMarks, name: String, club: Boolean = false) {
    var open by rememberSaveable { mutableStateOf<IdentitySheet?>(null) }
    val verifier = marks.verifier
    val paused = marks.pausedVerification
    val reserved = marks.nameReserved
    if (verifier != null) Chip(VerificationTexts.chip(verifier), AppIcon.Check) { open = IdentitySheet.Verified }
    if (paused != null) Chip(VerificationTexts.pausedChip(paused), null) { open = IdentitySheet.Paused }
    if (reserved != null) Chip(VerificationTexts.nameReservedChip, null) { open = IdentitySheet.Reserved }

    open?.let { sheet ->
        AppBottomSheet(onDismiss = { open = null }, sheetState = rememberAppSheetState()) {
            IdentityMarkSheet(sheet, marks, name, club = club)
        }
    }
}

/**
 * The body of an identity chip's sheet ([IdentityMarkBadges]): the verifiers with the name and date each verified, then what a verification
 * is; the pause and how it ends; or why the page shows its handle, never naming who reserved the name. iOS draws the same as
 * `IdentityMarkSheet`.
 */
@Composable
fun IdentityMarkSheet(sheet: IdentitySheet, marks: IdentityMarks, name: String, modifier: Modifier = Modifier, club: Boolean = false) {
    Column(
        modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (sheet) {
            IdentitySheet.Verified -> {
                SheetTitle(VerificationTexts.sheetTitle)
                marks.verifiedBy.forEach {
                    Text(VerificationTexts.row(it, name, LocalTimeZone.current).string(), style = MaterialTheme.typography.bodyLarge)
                }
                Text(
                    VerificationTexts.sheetNote.string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IdentitySheet.Paused ->
                marks.pausedVerification?.let {
                    SheetTitle(VerificationTexts.pausedChip(it))
                    Text(VerificationTexts.pausedBody(it).string(), style = MaterialTheme.typography.bodyLarge)
                }
            IdentitySheet.Reserved -> {
                SheetTitle(VerificationTexts.nameReservedChip)
                Text(
                    VerificationTexts.nameReservedBody(marks.nameReserved ?: NameReservedKind.Name, club).string(),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/**
 * A chip that opens its sheet. Its hit area reaches the platform's minimum touch size beyond the badge, as every small clickable's does.
 */
@Composable
private fun Chip(text: AppText, icon: AppIcon?, onClick: () -> Unit) {
    MarkBadge(text.string(), Modifier.clickable(role = Role.Button, onClick = onClick), icon = icon)
}

@Composable
private fun SheetTitle(title: AppText) {
    Text(title.string(), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
}
