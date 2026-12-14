package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.EditProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.profile.OrganizationRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationRecord
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.viewerOwnsOrAdmins
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/** What the load read, kept to seed the form once and to know which club the record named before a save. */
private data class Stored(val record: OrganizationRecord?)

@CircuitInject(OrganizationSettingsScreen::class, SessionScope::class)
@Composable
fun OrganizationSettingsPresenter(
    navigator: Navigator,
    organizations: OrganizationRepository,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    vouches: VouchRepository,
): OrganizationSettingsState {
    val reload = rememberReload()
    val discard = rememberDiscardGuard(navigator)
    val flights = rememberSingleFlight()
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var stored by rememberRetained { mutableStateOf<Stored?>(null) }
    var declared by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable { mutableStateOf(OrganizationKind.TRAIL_ORGANIZATION) }
    var club by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val about = rememberTextFieldState()
    // Whether a trust lets this organization vouch (clubs/delegated-verification); a failed read just hides the row.
    var vouchScope by rememberRetained { mutableStateOf<VouchScope?>(null) }
    LaunchedEffect(reload.key) { runSuspendCatching { vouches.own().scope }.onSuccess { vouchScope = it } }
    // Where its brand review stands (clubs/organization-accounts), from its own profile; a failed read shows no notice and the form saves.
    var brandReview by rememberRetained { mutableStateOf<String?>(null) }
    var reviewRead by rememberRetained { mutableIntStateOf(0) }
    // A brand just saved has no review until the AppView indexes its record, so it is asked again a few times.
    var awaitingReview by rememberRetained { mutableStateOf(false) }
    LaunchedEffect(reload.key, reviewRead) {
        suspend fun read() = runSuspendCatching { organizations.brandReview() }.getOrNull()
        var review = read()
        repeat(MAX_REVIEW_WAITS) {
            if (review != null || !awaitingReview) return@repeat
            delay(REVIEW_WAIT_MILLIS)
            review = read()
        }
        brandReview = review
        awaitingReview = false
    }
    val contact = rememberTextFieldState()

    val content =
        produceRetainedContentState(OrganizationSettingsLoad(), reload.key) {
            outcomeFlow {
                val record = organizations.own()
                val mine =
                    clubs
                        .myClubs()
                        .filter { it.viewerOwnsOrAdmins }
                        .map { OrganizationClubChoice(it.did.value, it.displayName.ifBlank { it.handle.value }, it.avatar) }
                // The form starts from what's stored the first time only, so a reload never undoes typing.
                if (stored == null) {
                    stored = Stored(record)
                    record?.let {
                        declared = true
                        kind = it.kind.takeIf { k -> k in OrganizationKind.all } ?: OrganizationKind.TRAIL_ORGANIZATION
                        club = it.club?.value
                        about.setTextAndPlaceCursorAtEnd(it.about.orEmpty())
                        contact.setTextAndPlaceCursorAtEnd(it.contact.orEmpty())
                    }
                }
                OrganizationSettingsLoad(
                    declared = record != null,
                    clubs = mine.toImmutableList(),
                    reservedName = organizations.reservedOwnName(),
                    handle = organizations.handle,
                )
            }
        }
    val aboutText = about.text.toString()
    val contactText = contact.text.toString()
    val textsFit =
        graphemeCount(aboutText.trim()) <= OrganizationRecord.MAX_ABOUT_GRAPHEMES &&
            graphemeCount(contactText.trim()) <= OrganizationRecord.MAX_CONTACT_GRAPHEMES
    val saving = flights.isRunning(OrganizationSettingsEvent.Save) || flights.isRunning(OrganizationSettingsEvent.ConfirmUndeclare)

    // A brand names no club: choosing Brand drops the club the record named, which the save bar lists.
    val chosenClub = club.takeUnless { kind == OrganizationKind.BRAND }
    val changes = organizationChanges(stored?.record, declared, kind, chosenClub, aboutText.trim(), contactText.trim())
    val links = rememberOrganizationClubLinks(organizations.self, clubs, signIn, flights) { error = it }

    return OrganizationSettingsState(
        content = content,
        vouchScope = vouchScope,
        brandReview = brandReview,
        declared = declared,
        stored = stored?.record != null,
        kind = kind,
        about = about,
        contact = contact,
        club = club,
        textsFit = textsFit,
        saving = saving,
        error = error,
        changes = changes,
        confirmDiscard = discard.confirming,
        confirmingUndeclare = confirming,
        clubNotices = links.notices(content.data.clubs.associate { it.did to it.name }),
        signingInAsClub = links.busy,
    ) { event ->
        when (event) {
            OrganizationSettingsEvent.OpenVerifiedOrganizations -> navigator.goTo(VerifiedOrganizationsScreen())
            OrganizationSettingsEvent.Back -> discard.back(changes.isNotEmpty(), saving = saving)
            OrganizationSettingsEvent.Discard -> discard.discard()
            OrganizationSettingsEvent.KeepEditing -> discard.keepEditing()
            OrganizationSettingsEvent.Retry -> reload.retry()
            OrganizationSettingsEvent.EditProfile -> navigator.goTo(EditProfileScreen)
            OrganizationSettingsEvent.Declare -> declared = true
            is OrganizationSettingsEvent.KindChanged -> kind = event.kind
            is OrganizationSettingsEvent.ClubChanged -> club = event.club
            OrganizationSettingsEvent.Save -> {
                if (!declared || !textsFit) return@OrganizationSettingsState
                error = null
                flights.launchAction(OrganizationSettingsEvent.Save, UiError.Kind.SaveOrganization, { error = it }) {
                    val before = stored?.record?.club
                    val chosen = chosenClub?.let(::Did)
                    organizations.save(kind, aboutText, contactText, chosen)
                    stored = Stored(organizations.own())
                    if (chosen == null) club = null
                    links.saved(chosen, left = before)
                    awaitingReview = kind == OrganizationKind.BRAND
                    reviewRead++
                }
            }
            is OrganizationSettingsEvent.SignInAsClub -> links.signIn(Did(event.club))
            is OrganizationSettingsEvent.RetryClub -> links.retry(Did(event.club))
            OrganizationSettingsEvent.Undeclare -> confirming = true
            OrganizationSettingsEvent.DismissUndeclare -> confirming = false
            OrganizationSettingsEvent.ConfirmUndeclare -> {
                confirming = false
                error = null
                flights.launchAction(OrganizationSettingsEvent.ConfirmUndeclare, UiError.Kind.Undeclare, { error = it }) {
                    val before = stored?.record?.club
                    organizations.undeclare()
                    stored = Stored(null)
                    declared = false
                    club = null
                    links.ended(before)
                }
            }
        }
    }
}

/**
 * What the form changes from [record], by name in the form's order. With no record stored, a declared organization names its kind (saving
 * it makes the organization) and each other field that isn't blank; undeclared, nothing.
 */
@Suppress("LongParameterList") // The stored record and each field of the form.
private fun organizationChanges(
    record: OrganizationRecord?,
    declared: Boolean,
    kind: String,
    club: String?,
    about: String,
    contact: String,
): ImmutableList<AppText> {
    if (!declared) return persistentListOf()
    val texts = OrganizationSettingsTexts
    return listOfNotNull(
            texts.kindLabel.takeIf { record == null || record.kind != kind },
            texts.clubLabel.takeIf { record?.club?.value != club },
            texts.about.takeIf { record?.about.orEmpty().trim() != about },
            texts.contact.takeIf { record?.contact.orEmpty().trim() != contact },
        )
        .toImmutableList()
}

/** How often, and how long apart, a brand just saved asks for its review again while the AppView indexes its record. */
internal const val MAX_REVIEW_WAITS = 10
internal const val REVIEW_WAIT_MILLIS = 1_500L
