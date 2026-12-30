package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.produceRetainedState
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubModerationScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ReviewAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.CommentRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModEventView
import io.github.solcott.activitytracker.lexicon.atgrp.ModStatus
import io.github.solcott.activitytracker.lexicon.atgrp.ModSubjectView
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjectHistory
import io.github.solcott.activitytracker.lexicon.atproto.SpaceRecordUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventRecord
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.errorOrNull
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.json.JsonElement

/**
 * A club's review (clubs/club-moderation): reads its open reports from the club's host as the club, oldest first, and steps through them
 * one at a time. Each answer labels, removes or bans as the club and resolves the report at the host, then the next opens; Skip leaves one
 * open for next time. After the last, the page says All reviewed.
 */
@CircuitInject(ClubReviewScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // One event each.
fun ClubReviewPresenter(
    screen: ClubReviewScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    moderation: ClubModerationRepository,
    profiles: ProfileRepository,
    signIn: ClubSignIn,
): ClubReviewState {
    val reload = rememberReload()
    val detailReload = rememberReload()
    var index by rememberRetained { mutableIntStateOf(0) }
    var answered by rememberRetained { mutableIntStateOf(0) }
    var skipped by rememberRetained { mutableIntStateOf(0) }
    var answeredSubjects by rememberRetained { mutableStateOf(persistentListOf<String>()) }
    var confirming by rememberRetained { mutableStateOf<ReviewConfirm?>(null) }
    var notesOpen by rememberRetained { mutableStateOf(false) }
    var historyOpen by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var pending by rememberRetained { mutableStateOf<ReviewConfirm?>(null) }
    val flights = rememberSingleFlight()

    val clubContent = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = clubContent.data
    val clubDid = club?.basic?.did
    val rules = club?.rules.orEmpty().toImmutableList()
    // Null until the club is read and this device's session as it is looked up. Read once per composition: a loader that read the state
    // itself could see the answer before the key below changes for it, and ask for the reports twice.
    val canReview = produceRetainedState<Boolean?>(null, clubDid, reload.key) { value = clubDid?.let { moderation.canReview(it) } }.value
    val clubFailure = clubContent.errorOrNull?.takeIf { club == null }

    val queue =
        produceRetainedContentState<ImmutableList<OpenReport>>(persistentListOf(), clubDid, canReview, clubFailure, reload.key) {
            val did = clubDid
            when {
                clubFailure != null -> flowOf(Outcome.Error(clubFailure, Origin.Network))
                canReview == false -> emptyFlow()
                did == null || canReview == null -> heldLoad()
                else ->
                    outcomeFlow {
                        val open = moderation.openReports(did).map(::openReportOf)
                        // Opened on one report (a wide window's side pane, or a link): start there.
                        screen.subject?.let { subject ->
                            open.indexOfFirst { it.subject == subject }.takeIf { it >= 0 }?.let { index = it }
                        }
                        open.toImmutableList()
                    }
            }
        }
    val reports = queue.data
    val current = reports.getOrNull(index)

    val detail =
        produceRetainedContentState<ReviewDetail?>(null, clubDid, current?.subject, detailReload.key) {
            val did = clubDid
            val report = current
            if (did == null || report == null) flowOf()
            else
                outcomeFlow {
                    ReviewDetails.of(did, report, moderation.history(did, report.subject), rules) { profileOf(profiles, clubs, it) }
                }
        }

    fun next(wasAnswered: Boolean) {
        if (wasAnswered) answered++ else skipped++
        index++
        confirming = null
        notesOpen = false
        historyOpen = false
    }

    fun send(confirm: ReviewConfirm) {
        val did = clubDid ?: return
        val report = current ?: return
        val rule = confirm.rule?.let { uri -> rules.firstOrNull { it.uri == uri }?.title }
        error = null
        flights.launch(ANSWERING) {
            runSuspendCatching {
                // Only the detail read for this report says why, never one still showing from the report before it.
                val reasonType = detail.data?.takeIf { it.reportSubject == report.subject }?.labelReasonType
                moderation.answer(did, report.subject, authorOf(report), confirm.answer, rule, reasonType)
            }
                .onSuccess {
                    pending = null
                    if (report.subject !in answeredSubjects) answeredSubjects = answeredSubjects.adding(report.subject)
                    next(wasAnswered = true)
                }
                .onFailure { e ->
                    // Only a missing scope waits for a sign-in to send the answer again; any other failure lets the review go on.
                    pending = confirm.takeIf { e is ClubModerationScopeMissingException }
                    when (e) {
                        // The session as the club predates moderation: sign in as it again, then send the same answer.
                        is ClubModerationScopeMissingException -> Unit
                        else -> error = uiErrorOf(UiError.Kind.AnswerClubReport, e)
                    }
                }
        }
    }

    val signInFlow =
        rememberClubSignInFlow(clubDid, signIn, flights, onSignedIn = { pending?.let(::send) ?: reload.retry() }) { error = it }

    return ClubReviewState(
        club = screen.club,
        clubName = club?.basic?.displayName,
        queue = queue,
        index = index,
        detail = detail,
        rules = rules,
        confirming = confirming,
        notesOpen = notesOpen,
        historyOpen = historyOpen,
        answering = flights.isRunning(ANSWERING),
        answered = answered,
        skipped = skipped,
        answeredSubjects = answeredSubjects,
        canReview = canReview != false && pending == null,
        signingIn = signInFlow.signingIn,
        error = error,
    ) { event ->
        when (event) {
            ClubReviewEvent.Back -> navigator.pop()
            is ClubReviewEvent.Answer ->
                if (current != null && detail.data != null) {
                    when (event.answer) {
                        ReviewAnswer.KEEP,
                        ReviewAnswer.HIDE -> send(ReviewConfirm(event.answer))
                        ReviewAnswer.TAKE_DOWN -> confirming = ReviewConfirm(event.answer, detail.data?.citedRuleUri(rules))
                        ReviewAnswer.REVERSE -> if (detail.data?.appeal?.label != null) confirming = ReviewConfirm(event.answer)
                        ReviewAnswer.REMOVE,
                        ReviewAnswer.BAN -> confirming = ReviewConfirm(event.answer)
                    }
                }
            is ClubReviewEvent.PickRule -> confirming = confirming?.copy(rule = event.rule)
            ClubReviewEvent.Confirm -> confirming?.let(::send)
            ClubReviewEvent.CancelConfirm -> confirming = null
            ClubReviewEvent.Skip -> if (current != null && !flights.isRunning(ANSWERING)) next(wasAnswered = false)
            is ClubReviewEvent.Select ->
                reports
                    .indexOfFirst { it.subject == event.subject }
                    .takeIf { it >= 0 && !flights.isRunning(ANSWERING) }
                    ?.let {
                        index = it
                        confirming = null
                        notesOpen = false
                        historyOpen = false
                    }
            ClubReviewEvent.ToggleHistory -> historyOpen = !historyOpen
            ClubReviewEvent.ShowNotes -> notesOpen = true
            ClubReviewEvent.HideNotes -> notesOpen = false
            ClubReviewEvent.Retry -> if (queue.data.isEmpty() || clubDid == null) reload.retry() else detailReload.retry()
            ClubReviewEvent.SignInAsClub -> signInFlow.start()
            ClubReviewEvent.DismissError -> error = null
        }
    }
}

/** An answer on its way. */
private object ANSWERING

private fun openReportOf(view: ModSubjectView): OpenReport =
    OpenReport(
        subject = view.subject,
        kind = ReviewDetails.kindOf(view.subject),
        firstReportedAt = view.createdAt,
        reportCount = view.reportCount ?: 1,
        author =
            view.actor?.did?.value ?: ClubModerationRepository.authorOf(view.subject).value.takeUnless { view.subject.startsWith("did:") },
    )

private fun authorOf(report: OpenReport): Did = report.author?.let(::Did) ?: ClubModerationRepository.authorOf(report.subject)

/**
 * [did]'s profile as the AppView serves it, else, for an account it doesn't serve (no profile here, or not an athlete), just its verified
 * handle, so a review names the account rather than showing its DID; null when neither is known.
 */
private suspend fun profileOf(profiles: ProfileRepository, clubs: ClubRepository, did: Did): ProfileViewBasic? =
    runSuspendCatching { profiles.profile(did.value) }
        .getOrNull()
        ?.let { ProfileViewBasic(did = it.did, handle = it.handle, displayName = it.displayName, avatar = it.avatar) }
        ?: clubs.verifiedHandle(did)?.let { ProfileViewBasic(did = did, handle = it) }

/** The URI of the rule [ReviewDetail.citedRule] names, so Take down starts with it chosen. */
private fun ReviewDetail.citedRuleUri(rules: List<ClubRuleView>): String? = citedRule?.let { title ->
    rules.firstOrNull { it.title == title }?.uri
}

/** How a subject's history at the club's host reads in the review. */
internal object ReviewDetails {
    /** What kind of thing [subject] is: an account, or a record by its collection. */
    fun kindOf(subject: String): ReviewSubjectKind =
        if (subject.startsWith("did:")) ReviewSubjectKind.Member
        else
            when (runCatching { SpaceRecordUri(subject).collection }.getOrNull()) {
                Nsid.CLUB_THREAD -> ReviewSubjectKind.Thread
                Nsid.FEED_COMMENT -> ReviewSubjectKind.Comment
                Nsid.CALENDAR_EVENT -> ReviewSubjectKind.Event
                else -> ReviewSubjectKind.Other
            }

    /**
     * The review's detail for [report] in [club] from its [history] (oldest first) and the club's [rules], looking authors up with
     * [profileOf].
     */
    suspend fun of(
        club: Did,
        report: OpenReport,
        history: QuerySubjectHistory.Output,
        rules: List<ClubRuleView>,
        profileOf: suspend (Did) -> ProfileViewBasic?,
    ): ReviewDetail {
        val events = history.events.sortedBy { it.createdAt }
        val lastResolved = events.indexOfLast { it.isResolution() }
        val since = events.drop(lastResolved + 1)
        val appeal =
            ClubModerationNotices.lastAppeal(since)
                ?.copy(label = ClubModerationRepository.liveActionLabels(club, events).lastOrNull()?.value)
        val reported = since.mapNotNull { it.event as? ModEvent.Report }
        val open = reported.ifEmpty {
            // A host that sends no report events still says how many: one unnamed reason. An appeal reopens a subject with none.
            if (appeal != null) emptyList() else List(report.reportCount) { ModEvent.Report(reasonType = "") }
        }
        val reasons =
            open.groupingBy { it.reasonType }.eachCount().entries.sortedByDescending { it.value }.map { ReviewReason(it.key, it.value) }
        val notes = since.mapNotNull { view ->
            (view.event as? ModEvent.Report)?.reason?.trim()?.ifEmpty { null }?.let { ReviewNote(it, view.createdAt) }
        }
        // An appeal reopens a subject with no reports of its own: an answer to it says why with the reports the club last answered.
        val answered =
            if (reported.isEmpty() && appeal != null && lastResolved >= 0) {
                val before = events.take(lastResolved)
                before.drop(before.indexOfLast { it.isResolution() } + 1).mapNotNull { it.event as? ModEvent.Report }
            } else {
                open
            }
        val cited =
            open
                .mapNotNull { it.rule }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.key
                ?.let { uri ->
                    rules.firstOrNull { it.uri == uri }?.title
                }
        return ReviewDetail(
            subject = subjectOf(report, history.record?.value, profileOf),
            reasons = reasons.toImmutableList(),
            notes = notes.toImmutableList(),
            history = historyOf(events).toImmutableList(),
            citedRule = cited,
            appeal = appeal,
            labelReasonType = topReasonType(answered),
            reportSubject = report.subject,
        )
    }

    /** The reason most of [reports] gave, leaving out unnamed ones; null when none named one. */
    fun topReasonType(reports: List<ModEvent.Report>): String? =
        reports.map { it.reasonType }.filter { it.isNotBlank() }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

    /** Each earlier resolution with how many reports it answered, newest first. */
    fun historyOf(events: List<ModEventView>): List<ReviewHistoryEntry> {
        val entries = mutableListOf<ReviewHistoryEntry>()
        var reports = 0
        for (view in events) {
            when (val event = view.event) {
                is ModEvent.Report -> reports++
                is ModEvent.Status ->
                    if (event.status == ModStatus.RESOLVED) {
                        entries += ReviewHistoryEntry(outcomeOf(event.note), reports.coerceAtLeast(1), view.createdAt)
                        reports = 0
                    }
                else -> Unit
            }
        }
        return entries.reversed()
    }

    /** The answer a resolution's note names, as `ClubModerationRepository.answer` writes it. */
    fun outcomeOf(note: String?): ReviewOutcome =
        when (note?.substringBefore(';')?.trim()) {
            "keep" -> ReviewOutcome.Kept
            "hide" -> ReviewOutcome.Hidden
            "take_down" -> ReviewOutcome.TakenDown
            "remove" -> ReviewOutcome.Removed
            "ban" -> ReviewOutcome.Banned
            "reverse" -> ReviewOutcome.Reversed
            else -> ReviewOutcome.Resolved
        }

    private fun ModEventView.isResolution(): Boolean = (event as? ModEvent.Status)?.status == ModStatus.RESOLVED

    private suspend fun subjectOf(report: OpenReport, value: JsonElement?, profileOf: suspend (Did) -> ProfileViewBasic?): ReviewSubject =
        when {
            report.kind == ReviewSubjectKind.Member -> ReviewSubject.Member(profileOf(Did(report.subject)), report.subject)
            value == null -> ReviewSubject.Unavailable(report.kind)
            else -> decodedSubject(report.kind, report.author?.let { profileOf(Did(it)) }, value)
        }

    /** A post's record [value] as the review draws it, or unavailable when it doesn't decode as its [kind]. */
    private fun decodedSubject(kind: ReviewSubjectKind, author: ProfileViewBasic?, value: JsonElement): ReviewSubject = runCatching {
        when (kind) {
            ReviewSubjectKind.Thread ->
                AtJson.decodeFromJsonElement(ClubThreadRecord.serializer(), value).let {
                    ReviewSubject.Thread(author, it.title, it.text)
                }
            ReviewSubjectKind.Comment ->
                AtJson.decodeFromJsonElement(CommentRecord.serializer(), value).let { ReviewSubject.Comment(author, it.text, null) }
            ReviewSubjectKind.Event ->
                AtJson.decodeFromJsonElement(CalendarEventRecord.serializer(), value).let { event ->
                    ReviewSubject.Event(event.name, event.startsAt, event.locations.orEmpty().firstNotNullOfOrNull(::placeName))
                }
            else -> ReviewSubject.Unavailable(kind)
        }
    }
        .getOrElse { ReviewSubject.Unavailable(kind) }

    private fun placeName(location: CalendarLocation): String? =
        when (location) {
            is CalendarLocation.Uri -> location.name
            is CalendarLocation.Address -> location.name
            is CalendarLocation.Fsq -> location.name
            is CalendarLocation.Geo -> location.name
            else -> null
        }
}
