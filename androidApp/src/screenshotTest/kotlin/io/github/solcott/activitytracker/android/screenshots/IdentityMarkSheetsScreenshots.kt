package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.fixtures.VerificationFakes
import io.github.solcott.activitytracker.app.ui.IdentityMarkSheet
import io.github.solcott.activitytracker.app.ui.IdentitySheet

/**
 * The identity chips' sheets (identity/outside-verifications, identity/reserved-names), drawn on their own, since a sheet doesn't render in
 * a screenshot of the page that opens it.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun IdentitySheetVerified() {
    ComponentPreview {
        IdentityMarkSheet(IdentitySheet.Verified, VerificationFakes.sheets.getValue("verified"), "Maya Lindqvist")
    }
}

/** A delegated vouch (clubs/delegated-verification): how the club belongs, who verifies its verifier, and Open on the league. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun IdentitySheetVouched() {
    ComponentPreview {
        IdentityMarkSheet(IdentitySheet.Verified, VerificationFakes.sheets.getValue("vouched"), "Park City Composite", onOpen = { _, _ -> })
    }
}

/** The owner's paused verification: the name and handle it was given for, and how it shows again. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun IdentitySheetPaused() {
    ComponentPreview {
        IdentityMarkSheet(
            IdentitySheet.Paused,
            VerificationFakes.sheets.getValue("paused"),
            "Maya L.",
        )
    }
}

/** A club whose reserved name is withheld: why the page shows its handle, never naming who reserved it. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun IdentitySheetReservedClub() {
    ComponentPreview {
        IdentityMarkSheet(
            IdentitySheet.Reserved,
            VerificationFakes.sheets.getValue("reservedName"),
            "spesh-riders.bsky.social",
            club = true,
        )
    }
}

/** An account whose handle looks like a reserved name. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun IdentitySheetReservedHandle() {
    ComponentPreview {
        IdentityMarkSheet(IdentitySheet.Reserved, VerificationFakes.sheets.getValue("reservedHandle"), "specialized.bsky.social")
    }
}
