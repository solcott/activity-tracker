package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.app.identity.NameReservedKind
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.OutsideVerification
import io.github.solcott.activitytracker.lexicon.app.PausedVerification
import io.github.solcott.activitytracker.lexicon.app.VerificationSource
import io.github.solcott.activitytracker.lexicon.app.VouchRelation
import io.github.solcott.activitytracker.lexicon.app.VouchVia
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * The words for outside verifications and reserved names (identity/outside-verifications, identity/reserved-names), which the profile,
 * organization and club headers, the name fields of Create club, Edit club and Edit profile, and Organization settings share, and both UIs
 * resolve: the "Verified by Bluesky" chip and its sheet, the paused chip and its sheet, the Name reserved chip and its sheet, the field's
 * warning and the settings notice. None names a reservation's owners.
 */
@Suppress("TooManyFunctions") // One per line of the chips and their sheets, which both UIs ask by name.
object VerificationTexts {
    /**
     * "Verified by Bluesky": the chip, naming the first counted verifier, after a check icon; "Verified by Utah League · NICA" for a vouch
     * a delegate wrote, naming the delegate and then its root (clubs/delegated-verification).
     */
    fun chip(verification: OutsideVerification): AppText =
        verification.via?.let { via ->
            AppText.named("verification_chip_via", AppText.written(nameOf(via)), AppText.written(verification.name))
        } ?: AppText.named("verification_chip", AppText.written(verification.name))

    /** "Verified": the chip's sheet's title. */
    val sheetTitle: AppText = AppText.named("verification_sheet_title")

    /**
     * "Bluesky verified Maya Lindqvist on Apr 21, 2026": a row of the sheet, [name] the name the header shows, dated by the day it was
     * verified in [zone], the viewer's.
     */
    fun row(verification: OutsideVerification, name: String, zone: TimeZone): AppText {
        val date = DateText.of(verification.createdAt.toLocalDateTime(zone).date)
        return if (isVouch(verification)) {
            AppText.named("vouch_row", relation(verification.relation), AppText.written(writerName(verification)), date)
        } else {
            AppText.named("verification_row", AppText.written(verification.name), AppText.written(name), date)
        }
    }

    /** Whether [verification] is a vouch (clubs/delegated-verification) rather than an outside verification. */
    fun isVouch(verification: OutsideVerification): Boolean = verification.source == VerificationSource.VOUCH

    /** "NICA verifies Utah League": under a delegated vouch's row, who vouches for the delegate; null for any other. */
    fun rootLine(verification: OutsideVerification): AppText? =
        verification.via?.let { AppText.named("vouch_root_line", AppText.written(verification.name), AppText.written(nameOf(it))) }

    /** "Open Utah League": a vouch's action, opening the organization that wrote it; null for an outside verification. */
    fun openWriter(verification: OutsideVerification): AppText? =
        if (isVouch(verification)) AppText.named("vouch_open", AppText.written(writerName(verification))) else null

    /** The organization that wrote a vouch: its delegate when one did, else the verifier itself. */
    fun writerOf(verification: OutsideVerification): Did = verification.via?.did ?: verification.verifier

    /** Whether [writerOf] is a club, so Open shows a club's page rather than an account's. */
    fun writerIsClub(verification: OutsideVerification): Boolean = verification.writerIsClub == true

    /** "Team", "Chapter", "District" or "Member": how a vouch says its subject belongs; an unknown or absent one reads as Member. */
    fun relation(relation: String?): AppText =
        AppText.named("vouch_relation_${relation?.takeIf { it in VouchRelation.all } ?: VouchRelation.MEMBER}")

    private fun writerName(verification: OutsideVerification): String = verification.via?.let(::nameOf) ?: verification.name

    private fun nameOf(via: VouchVia): String = via.displayName ?: via.handle.value

    /** Under the sheet's rows: what a verification is and when it shows. */
    val sheetNote: AppText = AppText.named("verification_sheet_note")

    /** "Bluesky's verification paused": the subject's own chip in the verified chip's place. */
    fun pausedChip(paused: PausedVerification): AppText = AppText.named("verification_paused_chip", AppText.written(pausedName(paused)))

    /**
     * "Bluesky verified you as "Maya Lindqvist" (@maya.bsky.social). It shows again when your name and handle match…": the paused chip's
     * sheet. A vouch also pauses when the subject's organization kind changes, so one given for a kind names it and waits on it too.
     */
    fun pausedBody(paused: PausedVerification): AppText {
        val who = AppText.written(pausedName(paused))
        val name = AppText.written(paused.verifiedName)
        val handle = AppText.written(paused.verifiedHandle.value)
        val kind = paused.verifiedKind?.takeIf { paused.source == VerificationSource.VOUCH }
        return if (kind != null) AppText.named("verification_paused_body_vouch", who, name, handle, OrganizationTexts.kind(kind))
        else AppText.named("verification_paused_body", who, name, handle)
    }

    /** Who wrote a paused verification: a vouch's delegate when one did, else the verifier. */
    private fun pausedName(paused: PausedVerification): String = paused.via?.let(::nameOf) ?: paused.name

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
}
