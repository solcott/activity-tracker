package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The words for outside verifications and reserved names (identity/outside-verifications, identity/reserved-names), which the profile,
 * organization and club headers, the name fields of Create club, Edit club and Edit profile, and Organization settings share, and both UIs
 * resolve: the "Verified by Bluesky" chip and its sheet, the paused chip and its sheet, the Name reserved chip and its sheet, the field's
 * warning and the settings notice. None names a reservation's owners.
 */
object VerificationTexts {
    /** "Verified by Bluesky": the chip, naming the first counted verifier, after a check icon. */
    fun chip(verification: OutsideVerification): AppText = AppText.named("verification_chip", AppText.written(verification.name))

    /** "Verified": the chip's sheet's title. */
    val sheetTitle: AppText = AppText.named("verification_sheet_title")

    /**
     * "Bluesky verified Maya Lindqvist on Apr 21, 2026": a row of the sheet, [name] the name the header shows, dated by the day it was
     * verified in [zone], the viewer's.
     */
    fun row(verification: OutsideVerification, name: String, zone: TimeZone): AppText =
        AppText.named(
            "verification_row",
            AppText.written(verification.name),
            AppText.written(name),
            DateText.of(verification.createdAt.toLocalDateTime(zone).date),
        )

    /** Under the sheet's rows: what a verification is and when it shows. */
    val sheetNote: AppText = AppText.named("verification_sheet_note")

    /** "Bluesky's verification paused": the subject's own chip in the verified chip's place. */
    fun pausedChip(paused: PausedVerification): AppText = AppText.named("verification_paused_chip", AppText.written(paused.name))

    /** "Bluesky verified you as "Maya Lindqvist" (@maya.bsky.social). It shows again when…": the paused chip's sheet. */
    fun pausedBody(paused: PausedVerification): AppText =
        AppText.named(
            "verification_paused_body",
            AppText.written(paused.name),
            AppText.written(paused.verifiedName),
            AppText.written(paused.verifiedHandle.value),
        )

    /** "Name reserved": the chip on a page whose name is withheld or whose handle is marked. */
    val nameReservedChip: AppText = AppText.named("name_reserved_chip")

    /**
     * The Name reserved chip's sheet: why the page shows its handle ([NameReservedKind.Name]), or why search skips it
     * ([NameReservedKind.Handle]).
     */
    fun nameReservedBody(kind: NameReservedKind, club: Boolean): AppText =
        when {
            kind == NameReservedKind.Handle -> AppText.named("name_reserved_handle_body")
            club -> AppText.named("name_reserved_body_club")
            else -> AppText.named("name_reserved_body_account")
        }

    /**
     * The name field's warning, in the warning tone, while [reserved] (the reservation's name as written) is reserved for someone else: a
     * club's says it will show as its handle; an account's names its [handle].
     */
    fun fieldWarning(reserved: String, club: Boolean, handle: String? = null): AppText =
        if (club || handle == null) AppText.named("name_reserved_field_club", AppText.written(reserved))
        else AppText.named("name_reserved_field_account", AppText.written(reserved), AppText.written(handle))

    /** "Your name is reserved": Organization settings' notice while the account's name is reserved for someone else. */
    val noticeTitle: AppText = AppText.named("name_reserved_notice_title")

    /** ""Specialized" is reserved. Unless this account belongs to Specialized, it will show as @spesh.bsky.social.": the notice's body. */
    fun noticeBody(reserved: String, handle: String): AppText =
        AppText.named("name_reserved_notice_body", AppText.written(reserved), AppText.written(handle))

    /** "Edit profile": the notice's action. */
    val editProfile: AppText = AppText.named("profile_edit")

    /** The date a verifier verified, by its record: the UTC calendar date, since a verification names a moment and no zone. */
}
