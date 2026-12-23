package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.CourseCrossing
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * One organization a race's course crosses (segments/trail-updates), as the Course closures sheet names it: its [name], its [role] ("Land
 * manager" or "Steward"), its verified [domain] and [avatar], and the course segments it covers in course order ([segments]).
 */
@Immutable
data class CourseCrossingRow(val name: String, val role: AppText, val segments: AppText, val domain: String?, val avatar: String?) {
    /** The row's line: "Land manager · Clark's and Rush". */
    val line: AppText
        get() = AppText.dotted(role, segments)

    companion object {
        fun of(crossing: CourseCrossing): CourseCrossingRow =
            CourseCrossingRow(
                name = CourseGrantTexts.nameOf(crossing.org),
                role = CourseGrantTexts.role(crossing.role),
                segments = AppText.joined(crossing.segments.map { AppText.written(it.name) }) ?: AppText.written(""),
                domain = crossing.org.domain?.value,
                avatar = crossing.org.avatar,
            )
    }
}

/**
 * What the Race card's Course closures row and its sheet say (segments/trail-updates, design 4A), for both UIs: the grant's state badge,
 * verify first, who the course crosses, the grant window and the request's fields.
 */
@Suppress("TooManyFunctions") // One per line of the row and the sheet, which both UIs ask by name.
object CourseGrantTexts {
    /** The states the row shows: the AppView's (`courseGrantView#state`) and these two of the form's. */
    const val NOT_ASKED = "notAsked"
    const val WAITING = "waiting"
    const val APPROVED = "approved"
    const val REJECTED = "rejected"
    const val REVOKED = "revoked"
    const val CHANGED = "changed"

    /**
     * The grant's state as the row shows it, from the AppView's [served] grant and the form: Not asked while the form doesn't [asked];
     * Waiting for a request not yet decided (or saved); "Changed · waiting" when the AppView says the course or window changed after a
     * decision, or the form [changed] them since a decision; else the decision. An unknown state reads as waiting.
     */
    fun state(served: CourseGrantView?, asked: Boolean, changed: Boolean): String {
        val decided = served?.state?.takeIf { it == APPROVED || it == REJECTED || it == REVOKED }
        return when {
            !asked -> NOT_ASKED
            served == null -> WAITING
            decided != null && changed -> CHANGED
            decided != null -> decided
            served.changed == true -> CHANGED
            else -> WAITING
        }
    }

    /** [state]'s badge: Waiting and Changed with the clock, Approved with the check, Declined and Revoked with the cross. */
    fun badge(state: String): StatusMark =
        when (state) {
            APPROVED -> StatusMark(AppText.named("course_grant_state_approved"), StatusKind.Open)
            REJECTED -> StatusMark(AppText.named("course_grant_state_rejected"), StatusKind.Cancelled)
            REVOKED -> StatusMark(AppText.named("course_grant_state_revoked"), StatusKind.Cancelled)
            CHANGED -> StatusMark(AppText.named("course_grant_state_changed"), StatusKind.Pending)
            WAITING -> StatusMark(AppText.named("course_grant_state_waiting"), StatusKind.Pending)
            else -> StatusMark(AppText.named("course_grant_state_not_asked"), StatusKind.NotAsked)
        }

    /** Every state the row can show, for the text-name tests. */
    val states: ImmutableList<String> = persistentListOf(NOT_ASKED, WAITING, APPROVED, REJECTED, REVOKED, CHANGED)

    /**
     * Whether [club]'s organization is verified (segments/trail-updates), from what the club's view already carries: the organization it
     * acts for (`staffOf`) or, for a club that is itself a race organizer, the club, with a domain that verifies, a class (an operator's or
     * a verified domain's) or a counted outside verification. The AppView keeps no request from one that isn't.
     */
    fun isVerified(club: ClubViewBasic): Boolean {
        val org = club.staffOf
        return if (org != null) isVerified(org)
        else club.domain != null || club.organizationClass != null || !club.verifiedBy.isNullOrEmpty()
    }

    fun isVerified(org: OrganizationView): Boolean = org.domain != null || org.organizationClass != null || !org.verifiedBy.isNullOrEmpty()

    /** "Land manager" or "Steward", a crossing's `role`. */
    fun role(role: String): AppText =
        AppText.named(if (role == ROLE_LAND_MANAGER) "course_grant_role_land_manager" else "course_grant_role_steward")

    /** An organization's name as the sheet shows it: its display name, else its handle. */
    fun nameOf(org: OrganizationView): String = org.displayName ?: org.handle.value

    private const val ROLE_LAND_MANAGER = "landManager"

    val title: AppText = AppText.named("course_grant_title")

    /** What asking gives and who decides while the race hasn't asked, else what [state] means and what comes next. */
    fun intro(state: String): AppText =
        AppText.named(
            when (state) {
                NOT_ASKED -> "course_grant_intro"
                APPROVED -> "course_grant_intro_approved"
                REJECTED -> "course_grant_intro_rejected"
                REVOKED -> "course_grant_intro_revoked"
                CHANGED -> "course_grant_intro_changed"
                else -> "course_grant_intro_waiting"
            },
        )

    val verifyFirst: AppText = AppText.named("course_grant_verify_first")
    val verifyFirstLine: AppText = AppText.named("course_grant_verify_first_line")
    val crosses: AppText = AppText.named("course_grant_crosses")
    val crossesNone: AppText = AppText.named("course_grant_crosses_none")
    val window: AppText = AppText.named("course_grant_window")
    val grace: AppText = AppText.named("course_grant_grace")
    val contact: AppText = AppText.named("course_grant_contact")
    val contactHint: AppText = AppText.named("course_grant_contact_hint")
    val about: AppText = AppText.named("course_grant_about")
    val aboutHint: AppText = AppText.named("course_grant_about_hint")
    val ask: AppText = AppText.named("course_grant_ask")
    val withdraw: AppText = AppText.named("course_grant_withdraw")
    val onSave: AppText = AppText.named("course_grant_on_save")
}
