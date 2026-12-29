package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.ActivityFileException
import io.github.solcott.activitytracker.activityfile.ActivityFileReader
import io.github.solcott.activitytracker.activityfile.BatchReader
import io.github.solcott.activitytracker.activityfile.ByteArrayImportSource
import io.github.solcott.activitytracker.activityfile.EntryRef
import io.github.solcott.activitytracker.activityfile.ImportSource
import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.activityfile.SkipReason
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.activityfile.UnsupportedActivityFileException
import io.github.solcott.activitytracker.activityfile.localZone
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.calendar.RangePick
import io.github.solcott.activitytracker.app.detail.ActivityPage
import io.github.solcott.activitytracker.app.detail.ActivityPageContent
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.edit.rememberDetailsForm
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.mentions.saying
import io.github.solcott.activitytracker.app.of
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.app.visibility.rememberNewActivityVisibility
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.CombineSuggestions
import io.github.solcott.activitytracker.data.activity.DuplicateOf
import io.github.solcott.activitytracker.data.activity.FormyFallback
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.SegmentedPolyline
import io.github.solcott.activitytracker.data.activity.SharedActivity
import io.github.solcott.activitytracker.data.activity.matchSpan
import io.github.solcott.activitytracker.data.activity.trim.ActivityTrimmer
import io.github.solcott.activitytracker.data.activity.trim.KeptSpan
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.activity.trim.trimmed
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.db.ImportSaveEntity
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.importsave.ImportCounts
import io.github.solcott.activitytracker.data.importsave.ImportSaveRunner
import io.github.solcott.activitytracker.data.importsave.ImportSaveStore
import io.github.solcott.activitytracker.data.importsave.ImportSaves
import io.github.solcott.activitytracker.data.profile.OwnProfile
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.applyDeviceThresholds
import io.github.solcott.activitytracker.data.training.ThresholdChange
import io.github.solcott.activitytracker.data.training.ThresholdUpdates
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Job
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetAt
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

@CircuitInject(ImportActivityScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per event; a single file and a batch share the screen.
fun ImportActivityPresenter(
    screen: ImportActivityScreen,
    navigator: Navigator,
    activities: ActivityRepository,
    manager: ActivityManager,
    reader: ActivityFileReader,
    typeChoices: ActivityTypeChoices,
    gearChoices: GearChoices,
    newDeviceChoices: NewDeviceChoices,
    profiles: ProfileRepository,
    feed: FeedRepository,
    defaults: ActivityDefaults,
    units: UnitsRepository,
    suggestions: CombineSuggestions,
    saveStore: ImportSaveStore,
    saves: ImportSaves,
    saveRunner: ImportSaveRunner,
    drafts: TrimDrafts,
    auth: AuthRepository,
    photoReminder: PhotoReminderSetting,
    mentions: OwnTextMentions,
): ImportActivityState {
    // Retained, so the import is as it was when a screen opened over it (the trim) closes. The parsed file isn't saveable; after
    // process death the athlete picks it again. A single activity, or for adding a recording, a logbook's several.
    var file by rememberRetained { mutableStateOf<ImportFile?>(null) }
    // The file as it's kept with every activity saved from it; null when it's too large to keep (originalTooLarge).
    var source by rememberRetained { mutableStateOf<SourceFile?>(null) }
    var originalTooLarge by rememberRetained { mutableStateOf(false) }
    // Several activities: the picked files, read again as needed, and what's kept of each activity.
    var batchFiles by rememberRetained { mutableStateOf<BatchReader?>(null) }
    var scanned by rememberRetained { mutableStateOf<ScannedBatch?>(null) }
    var readProgress by rememberRetained { mutableStateOf<ReadProgress?>(null) }
    var readJob by rememberRetained { mutableStateOf<Job?>(null) }
    // Where each of a batch's zone-less files was, by file; this device's zone until the athlete says.
    var fileZones by rememberRetained { mutableStateOf(emptyMap<Int, String>()) }
    var filter by rememberRetained { mutableStateOf(BatchFilter.All) }
    // The month grid's range and month (feed/batch-import): they narrow what's shown, never what's saved.
    var pick by rememberRetained { mutableStateOf(RangePick.None) }
    var gridMonth by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var opened by rememberRetained { mutableStateOf<Int?>(null) }
    var openedActivity by rememberRetained { mutableStateOf<ImportedActivity?>(null) }
    var openedError by rememberRetained { mutableStateOf<UiError?>(null) }
    // The picked files a batch was read from, which its save keeps.
    var pickedSources by rememberRetained { mutableStateOf<List<ImportSource>>(emptyList()) }
    // The batch save this screen started, followed by id: it's persisted and runs app-wide, outliving the screen (feed/batch-import).
    var savingBatch by rememberSaveable { mutableStateOf<String?>(null) }
    var savingDevices by rememberRetained { mutableStateOf<NewDevicesSaved?>(null) }
    var batchSaved by rememberRetained { mutableStateOf<BatchSaved?>(null) }
    // Which of the activities import, what to do with duplicates, and the athlete's changes to a batch's activities.
    var selection by rememberRetained { mutableStateOf(BatchSelection()) }
    // The duplicate (or recording being added) compared with what it repeats (feed/duplicate-compare), by index; a retry reads it again.
    var comparing by rememberRetained { mutableStateOf<Int?>(null) }
    val compareAttempt = rememberReload()
    val typeChoice = typeChoices.produce(ActivityType(Sport.OTHER))
    val type = typeChoice.selected
    val openedType = typeChoices.produce(ActivityType(Sport.OTHER))
    val openedTitle = rememberTextFieldState()
    // The import is saved: what's left to say before leaving, and how it leaves. That is told the navigator, not keeping one: a turned
    // phone's next activity has another.
    var afterImport by rememberRetained { mutableStateOf<AfterImport?>(null) }
    var leave by rememberRetained { mutableStateOf<(suspend (Navigator) -> Unit)?>(null) }
    val title = rememberTextFieldState()
    val details = rememberDetailsForm(mentions)
    val reminder = rememberPhotoReminder(photoReminder)
    // The title the last file filled in, so a file without one clears it but not what the athlete typed.
    var fileTitle by rememberRetained { mutableStateOf<String?>(null) }
    // Where a zone-less file's clock was; null for this device's zone.
    var zoneId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // Bringing in another app's shared activity (feed/formy-adoption): the record as read, and the app's name from its shared view.
    var sharedRead by rememberRetained { mutableStateOf<SharedActivity?>(null) }
    var sharedName by rememberRetained { mutableStateOf<String?>(null) }
    var savedSuggestions by rememberRetained { mutableStateOf<ImmutableList<SavedSuggestion>?>(null) }
    val flights = rememberSingleFlight()
    val saveCounts by saveStore.counts.collectAsState(null)
    val savesRunning by saves.running.collectAsState()
    val saveFailures by saves.failures.collectAsState()
    val ownSave = savingBatch?.let { id -> saveCounts?.firstOrNull { it.batchId == id } }
    val saveFailed = savingBatch?.takeIf { it !in savesRunning }?.let(saveFailures::get)
    val saveProgress =
        ownSave
            ?.takeIf { saveFailed == null && it.state == ImportSaveEntity.STATE_RUNNING }
            ?.let { SaveProgress(it.done + it.skipped, it.total) }
    // Followed from Save until the screen has summed it up, unless it stopped short: Save would come back with all of it selected and
    // import
    // it a second time.
    val stoppedShort = saveFailed != null || ownSave?.state == ImportSaveEntity.STATE_STOPPED
    val following = savingBatch != null && !stoppedShort
    val saving = flights.isRunning(ImportActivityEvent.Save::class) || saveProgress != null || following

    val zone = remember(zoneId) { zoneId?.let(TimeZone::of) ?: TimeZones.device() }
    val zoneOf = remember(fileZones) { { file: Int -> fileZones[file]?.let(TimeZone::of) ?: TimeZones.device() } }
    // Adding a recording to an activity: it, once loaded, and of a logbook only the entry nearest it.
    val adding = rememberAddingRecording(feed, screen, file, zone) { error = it }
    val picked = adding.offered
    val imported = singleActivity(picked)
    val placed = remember(imported, zone) { imported?.let { (name, activity) -> NamedActivity(name, activity.inZone(zone)) } }
    val placedBatch = remember(scanned, zoneOf) { scanned?.placed(zoneOf) }
    val zones = remember(file) { file?.activities?.firstNotNullOfOrNull { it.localStart }?.let(::zoneOptions) }
    // Searched around the activities as read: the search's margin covers any zone the athlete places them in.
    val spans =
        remember(picked, scanned) { (scanned?.items?.map { it.summary } ?: picked?.activities)?.map { it.matchSpan() }?.toImmutableList() }
    val own = rememberOwnActivities(feed, spans, search = !adding.requested)
    // Matched where the athlete placed the clock: a zone change can make or break a duplicate.
    val matches =
        remember(placed, placedBatch, own) {
            importMatches(placedBatch?.let { scanned?.spans(it) } ?: listOfNotNull(placed?.activity).spans(), own)
        }
    val tooFar = adding.tooFar(placed?.activity)
    // Keyed on the zone too: a zone with the same offset leaves the activity as it was.
    val preview = remember(placed, zones, zone, matches, selection) { singlePreview(placed, zone, zones, matches, selection) }
    // A single file's activity is offered for trimming before it's saved (feed/activity-trim). Offering it again (a new zone or type, or
    // coming back from the trim) keeps the chosen span; a new file starts it whole (clear).
    val trimDraft =
        rememberRetained(placed, type) { mutableStateOf(placed?.activity?.let { ActivityDraft.fromImport(it, type, title = null) }) }.value
    var trimmable by rememberRetained { mutableStateOf(false) }
    SideEffect(trimDraft) { trimmable = trimDraft != null && drafts.offer(IMPORT_DRAFT, trimDraft) }
    val trimSpan by remember { drafts.span(IMPORT_DRAFT) }.collectAsState(null)
    val trimKept = remember(trimDraft, trimSpan) { trimDraft?.let { d -> trimSpan?.let { keptLine(d, it) } } }
    // The feed card choice (feed/feed-cards) offers the previews the activity will save with: for the type and trim chosen, so a ski day
    // offers its runs once it's a ski day, and a trim that leaves one lap stops offering splits.
    val previewRecord = remember(trimDraft, trimSpan) { trimDraft?.let { previewRecordOf(trimSpan?.let(it::trimmed) ?: it) } }
    SideEffect(previewRecord) { details.previewFrom(previewRecord) }
    val athlete = rememberOwnProfile(profiles)
    val batchSelected =
        remember(scanned, selection, matches) {
            scanned?.items?.indices?.filter { selection.isSelected(it, matches.getOrNull(it)) }.orEmpty()
        }
    // What each activity's file says about its gear: a batch's selected activities share the gear, which starts from the first one's.
    val gearSources =
        remember(placed, placedBatch, batchSelected) {
            placed?.activity?.let { persistentListOf(GearSource.of(it)) }
                ?: batchSelected.mapNotNull { placedBatch?.getOrNull(it)?.let(GearSource::of) }.toImmutableList()
        }
    // A batch's gear starts from the defaults for its first selected activity's type.
    val gearType = scanned?.let { batch -> batchSelected.firstOrNull()?.let { batch.items[it].type(selection.overrides[it]) } } ?: type
    val gear = gearChoices.produce(gearType, gearSources)
    val newDevices = newDeviceChoices.produce(gear, gearSources)
    val held =
        remember(placed, scanned, batchSelected, type) {
            scanned?.let { batch ->
                val items = batchSelected.map { batch.items[it] }
                ImportCategories(items.flatMap { it.categories }.toImmutableSet(), items.any { it.runningForm })
            } ?: importCategories(placed?.activity, type, null) { false }
        }
    val offered = gear.offering(held.categories)
    val visibility =
        rememberNewActivityVisibility(defaults, offered, runningForm = held.runningForm) { athlete?.followPolicy == FollowPolicy.APPROVE }
    val training = athlete?.details?.training
    val thresholdChanges = remember(placed, training, type.sport) { pendingThresholds(training, placed?.activity, type.sport) }
    val defaultTitle =
        placed
            ?.activity
            ?.takeIf { it.title == null }
            ?.let { DefaultTitle(partOfDay(it.startedAt.toLocalDateTime(it.localZone(zone)).hour), type) }
    val unitSystem by units.units.collectAsState()
    // What the activity's page will show its owner, rebuilt for the type and visibility chosen (the hero follows the sport) and cut to
    // the trim chosen, so its start, stats and charts are what saving publishes.
    val page by
        produceState<ActivityPageContent?>(
            null,
            placed,
            type,
            training,
            thresholdChanges,
            visibility.current,
            adding,
            unitSystem,
            trimSpan,
        ) {
            value = placed?.let { (_, activity) ->
                val whole = importDraft(activity, type, title = null, training, thresholdChanges, source = null)
                val draft = trimSpan?.let { whole.trimmed(it) } ?: whole
                ActivityPage.fromDraft(adding.placed(draft.withVisibility(visibility.current)), unitSystem)
            }
        }
    val rows =
        remember(scanned, placedBatch, matches, selection, visibility.current, zoneOf) {
            scanned?.let { batch -> batchRows(batch, placedBatch.orEmpty(), matches, selection, visibility.current.activity, zoneOf) }
        }
    // One of a batch's activities, opened: read again from its file, shown as it would publish with the type the athlete gives it.
    val openedFile = opened?.let { scanned?.items?.getOrNull(it) }?.file
    val openedZones = remember(openedActivity) { openedActivity?.localStart?.let(::zoneOptions) }
    val openedPage by
        produceState<ActivityPageContent?>(null, openedActivity, openedType.selected, training, visibility.current, unitSystem) {
            value = openedActivity?.let { activity ->
                val draft = importDraft(activity, openedType.selected, title = null, training, emptyList(), source = null)
                ActivityPage.fromDraft(draft.withVisibility(visibility.current), unitSystem)
            }
        }
    val batch = rows?.let { rowList ->
        val scan = checkNotNull(scanned)
        val openedRow = opened?.let(rowList::getOrNull)
        ImportBatch(
            rows = rowList,
            filter = filter,
            pick = pick,
            month = gridMonth,
            clocks = batchClocks(scan, placedBatch.orEmpty(), zoneOf),
            skipped = scan.skipped,
            ignoredFiles = scan.ignored,
            exports = scan.exports.toImmutableList(),
            originalsTooLarge = scan.files.filter { it.originalTooLarge }.map { it.name }.toImmutableList(),
            originalsBytes = batchSelected.map { scan.items[it].file }.distinct().sumOf { scan.files[it].originalBytes },
            preview =
                openedRow?.let { row ->
                    ImportItemPreview(
                        index = row.index,
                        title = openedTitle,
                        type = openedType.field,
                        defaultTitle = row.defaultTitle.copy(type = openedType.selected),
                        preview =
                            openedActivity?.let { activity ->
                                val fileZone = zoneOf(checkNotNull(openedFile))
                                activity.toPreview(row.fileName, fileZone, openedZones).copy(duplicate = row.duplicate)
                            },
                        page = openedPage.takeIf { openedActivity != null },
                        error = openedError,
                        matched =
                            row.duplicate?.let { duplicate ->
                                duplicate.existing ?: duplicate.inBatchIndex?.let(rowList::getOrNull)?.compared()
                            },
                    )
                },
            progress = saveProgress,
            saveFailure =
                saveFailed?.let { e ->
                    SaveFailure(uiErrorOf(UiError.Kind.SaveActivity, e), saved = ownSave?.done ?: 0, total = ownSave?.total ?: 0)
                },
        )
    }

    // One of a batch's activities, by index, read again from its file and placed in its file's zone.
    suspend fun readItem(index: Int): ImportedActivity {
        val scan = checkNotNull(scanned)
        val item = scan.items[index]
        val batchFile = scan.files[item.file]
        batchFile.shared?.let {
            return activities.readShared(it.uri, reader, zone).read.activity
        }
        val read = reader.readFile(checkNotNull(batchFiles).read(batchFile.ref).bytes).activities[item.entry]
        return if (batchFile.zoneless) read.inZone(zoneOf(item.file)) else read
    }

    // The athlete's activity as Compare's other side: its streams once sent, else what its record sums up.
    suspend fun ownSide(own: OwnActivity, zone: TimeZone): CompareSide = own.compareSide(zone, own.cid?.let { feed.streams(own.uri)?.data })

    val compareTarget = comparing?.let { index ->
        val scan = scanned
        if (scan == null) {
            val single = placed?.activity ?: return@let null
            val fileZone = single.localZone(zone)
            val target = adding.target
            val duplicate = preview?.duplicate
            val own = target ?: (matches.firstOrNull()?.of as? DuplicateOf.Existing)?.activity ?: return@let null
            CompareTarget(
                index = 0,
                type = type,
                duplicate = duplicate.takeIf { target == null },
                otherWhere = CompareWhere.Log,
                otherTitle = own.record.title,
                otherDefaultTitle = null,
                key = listOf(single, fileZone, own.uri),
                // Measured against the logged route as it was stored: trimmed by the privacy zones.
                readFile = { FileSide(single.compareSide(CompareWhere.File, zone), activities.publishedPolylineOf(single.samples)) },
                readOther = { ownSide(own, fileZone) },
            )
        } else {
            val row = rows?.getOrNull(index) ?: return@let null
            val duplicate = row.duplicate ?: return@let null
            val fileZone = zoneOf(scan.items[index].file)
            val of = matches.getOrNull(index)?.of
            val earlier = (of as? DuplicateOf.InBatch)?.index?.let { rows.getOrNull(it) }
            val own = (of as? DuplicateOf.Existing)?.activity
            CompareTarget(
                index = index,
                type = row.type,
                duplicate = duplicate,
                otherWhere = if (earlier != null) CompareWhere.Batch else CompareWhere.Log,
                otherTitle = earlier?.title ?: own?.record?.title,
                otherDefaultTitle = earlier?.defaultTitle,
                key = listOf(index, scan, fileZones, earlier?.index, own?.uri),
                readFile = {
                    val read = readItem(index)
                    val side = read.compareSide(CompareWhere.File, fileZone)
                    // An earlier row is read untrimmed too; a logged activity's route was stored trimmed by the privacy zones.
                    if (earlier != null) FileSide(side) else FileSide(side, activities.publishedPolylineOf(read.samples))
                },
                readOther = {
                    when {
                        earlier != null -> {
                            val earlierZone = zoneOf(scan.items[earlier.index].file)
                            readItem(earlier.index).compareSide(CompareWhere.Batch, earlierZone, fileName = earlier.fileName)
                        }
                        else -> ownSide(checkNotNull(own), readItem(index).localZone(fileZone))
                    }
                },
            )
        }
    }
    val compare = rememberDuplicateCompare(compareTarget, compareAttempt.key)

    // The save this screen started ended: show what it saved, then what's left to offer. A failed one stays to save again.
    LaunchedEffect(savingBatch, savesRunning, saveCounts) {
        val id = savingBatch ?: return@LaunchedEffect
        if (id in savesRunning || saveCounts == null || saveStore.save(id) != null) return@LaunchedEffect
        val devices = savingDevices
        // Its own flight, which a restart of this effect leaves running. The save is followed until the screen has moved on from it.
        flights.launch(ImportActivityEvent.Saved::class) {
            val (saved, skipped) = saveStore.importCounts(id) ?: ImportCounts(0, 0)
            val small = saved <= MAX_SUGGESTED
            val next: suspend (Navigator) -> Unit = { _ ->
                // Summed up once it's saved on the device: sending it may wait behind an older import, or for the PDS's limits.
                batchSaved = BatchSaved(saved, skipped)
                savingBatch = null
                savingDevices = null
                // Suggestions ask the AppView about each saved activity: only for a batch small enough to look through, once it's sent. A
                // large one is the session's pacer's to send, whatever screen is open (data/outbox).
                if (small) {
                    runSuspendCatching { activities.sync() }
                    savedSuggestions = savedSuggestionsFor(saveStore.savedRecords(id), suggestions).takeIf { it.isNotEmpty() }
                }
            }
            val after = devices?.let { newDevices.afterSave(it, saveStore.savedUris(id).toSet()) }
            if (after == null) next(navigator)
            else {
                leave = next
                afterImport = after
                savingBatch = null
                savingDevices = null
            }
        }
    }
    // A save that failed partway: what it saved or skipped leaves the selection, so saving again continues with the rest
    // (feed/batch-import).
    LaunchedEffect(saveFailed) {
        val id = savingBatch ?: return@LaunchedEffect
        if (saveFailed == null) return@LaunchedEffect
        selection = selection.without(saveStore.settledIndices(id), matches::getOrNull)
    }

    fun clear() {
        drafts.drop(IMPORT_DRAFT)
        file = null
        source = null
        originalTooLarge = false
        batchFiles = null
        pickedSources = emptyList()
        scanned = null
        fileZones = emptyMap()
        filter = BatchFilter.All
        pick = RangePick.None
        gridMonth = null
        opened = null
        openedActivity = null
        comparing = null
        selection = BatchSelection()
        zoneId = null
        error = null
    }

    /** Takes in a single file's activities, read whole, as the single-file form shows them. */
    fun takeSingle(name: String, read: List<ImportedActivity>, prepared: SourceFile?) {
        file = ImportFile(name, read.toImmutableList())
        source = prepared
        originalTooLarge = prepared == null
        val first = read.first()
        typeChoice.select(first.type)
        val named = first.title.takeIf { read.size == 1 }
        when {
            named != null -> title.setTextAndPlaceCursorAtEnd(named)
            fileTitle != null && title.text.toString() == fileTitle -> title.clearText()
        }
        fileTitle = named
        // The file's notes (a logbook's, GPX `desc`, TCX `Notes`) start the description, for the athlete to keep, change or clear.
        // A name in them is plain text until it's picked (feed/mentions).
        details.seed(
            description = first.description.takeIf { read.size == 1 }?.let(::FacetedText),
            diveSite = first.dive?.header?.siteName.takeIf { read.size == 1 },
        )
    }

    /** Takes in a shared activity as the single-file form shows a file's: its record, read from the attached file when it has one. */
    fun takeSingleShared(shared: SharedActivity) {
        // A summary with no file names no file: the From line names the app instead (ImportActivityTexts.fromLine).
        takeSingle(shared.read.kept?.fileName.orEmpty(), listOf(shared.read.activity), shared.read.kept)
        originalTooLarge = shared.read.originalTooLarge
    }

    // The shared record is the import's one activity, read once; Retry from its error reads it again.
    val sharedAttempt = rememberReload()
    LaunchedEffect(screen.shared, sharedAttempt.key) {
        val uri = screen.shared?.let(::AtUri) ?: return@LaunchedEffect
        if (sharedRead != null) return@LaunchedEffect
        error = null
        runSuspendCatching { activities.readShared(uri, reader, zone) }
            .onSuccess { read ->
                sharedRead = read
                takeSingleShared(read)
            }
            .onFailure { e -> error = uiErrorOf(UiError.Kind.ReadSharedActivity, e) }
        sharedName = runSuspendCatching { feed.activity(uri).sharedFrom?.name }.getOrNull()
    }

    // Bring in all: every shared workout from other apps not brought in yet, as a batch, listed once; Retry lists them again.
    @Suppress("UnnecessaryLaunchedEffect") // Once per Retry: a SideEffect would list them again on every state until the list comes back.
    LaunchedEffect(screen.bringInAll, sharedAttempt.key) {
        if (!screen.bringInAll || scanned != null) return@LaunchedEffect
        error = null
        readJob =
            flights.launchLatest(ImportActivityEvent.FilePicked::class) {
                runSuspendCatching { activities.sharedNotBroughtIn() }
                    .onSuccess { workouts ->
                        if (workouts.isEmpty()) error = UiError(UiError.Kind.NoSharedWorkouts)
                        else {
                            pickedSources = emptyList()
                            scanned = sharedBatch(workouts, zone)
                            selection = BatchSelection(batch = true)
                        }
                    }
                    .onFailure { e -> error = uiErrorOf(UiError.Kind.ListSharedWorkouts, e) }
            }
    }

    fun pick(sources: List<ImportSource>) {
        // Drop the previous files first, so a failed pick can't leave their preview (and Save) behind.
        clear()
        // A newer pick replaces one still being read.
        readJob =
            flights.launchLatest(ImportActivityEvent.FilePicked::class) {
                runSuspendCatching {
                    val one = sources.singleOrNull()
                    if (adding.requested && one != null) {
                        // A recording to add is one file, a logbook's dives all offered to pick the nearest from.
                        val whole = BatchReader(sources, reader).read(EntryRef(0))
                        val (read, prepared) = reader.readKeeping(whole.name, whole.bytes)
                        takeSingle(whole.name, read.activities, prepared)
                        return@runSuspendCatching
                    }
                    val files = BatchReader(sources, reader)
                    val found = files.collect { readProgress = it }
                    val only = found.items.singleOrNull()
                    when {
                        found.items.isEmpty() ->
                            error =
                                if (found.skipped.all { it.reason == SkipReason.Unsupported }) UiError(UiError.Kind.UnsupportedActivityFile)
                                else UiError.of(UiError.Kind.ReadActivityFile, ActivityFileException("No activity could be read"))
                        only != null -> {
                            val one = files.read(found.files[only.file].ref)
                            val (read, prepared) = reader.readKeeping(one.name, one.bytes)
                            takeSingle(one.name, read.activities, prepared)
                        }
                        else -> {
                            batchFiles = files
                            pickedSources = sources
                            scanned = found
                            selection = BatchSelection(batch = true)
                        }
                    }
                }
                    .onFailure { e ->
                        error =
                            if (e is UnsupportedActivityFileException) UiError(UiError.Kind.UnsupportedActivityFile)
                            else UiError.of(UiError.Kind.ReadActivityFile, e)
                    }
                readProgress = null
            }
    }

    /** Keeps the opened activity's title and type as the athlete left them, unless they match what it had. */
    fun closeOpened() {
        val index = opened ?: return
        val item = scanned?.items?.getOrNull(index)
        if (item != null && openedActivity != null) {
            val shown = item.title(selection.overrides[index])
            val typed = openedTitle.text.toString()
            val override =
                ItemOverride(
                    title = typed.takeIf { it != shown.orEmpty() },
                    type = openedType.selected.takeIf { it != item.type(selection.overrides[index]) },
                )
            val previous = selection.overrides[index] ?: ItemOverride()
            selection = selection.withOverride(index, ItemOverride(override.title ?: previous.title, override.type ?: previous.type))
        }
        opened = null
        openedActivity = null
        openedError = null
    }

    // Read in composition, so typing over or back under a limit publishes a new state.
    val picker = mentions.state(details.mentions, visibility.fields.activity)
    val textsFit = ActivityTextLimits.fits(title.text.toString(), details.description.text.toString())
    return ImportActivityState(
        reading = flights.isRunning(ImportActivityEvent.FilePicked::class),
        preview = preview,
        trim = TrimOffer(drafts.draft(IMPORT_DRAFT)?.suggestion, applied = trimSpan != null).takeIf { trimmable && preview != null },
        trimKept = trimKept,
        type = typeChoice.field,
        title = title,
        defaultTitle = defaultTitle,
        saving = saving,
        error = error,
        thresholdChanges = thresholdChanges,
        // Show in club feeds is a single activity's choice (clubs/club-feed): a batch keeps each activity's from the default.
        visibility =
            when {
                scanned != null -> visibility.fields.copy(clubsShown = null)
                // The shared record stays as its app wrote it, public, whatever is chosen here (feed/formy-adoption).
                screen.shared != null -> visibility.fields.copy(keptPublicBy = sharedName.orEmpty())
                else -> visibility.fields
            }.saying(details.mentions),
        batch = batch,
        readProgress = readProgress,
        duplicateCheck = own.check,
        details = placed?.let { details.fields(isDive = type.sport == Sport.DIVE, reminder, picker) },
        approvesFollowers = athlete?.followPolicy == FollowPolicy.APPROVE,
        originalTooLarge = originalTooLarge,
        page = page.takeIf { placed != null },
        addsRecording = adding.requested,
        addingTo = adding.preview(zone),
        tooFarFromTarget = tooFar,
        savedSuggestions = savedSuggestions,
        batchSaved = batchSaved,
        gear = gear.field.takeIf { picked != null || scanned != null },
        newDevices = if (picked != null || scanned != null) newDevices.fields else NewDevicesFields(),
        afterImport = afterImport,
        savingImport =
            saveCounts
                ?.takeIf { savingBatch == null && scanned == null && file == null }
                ?.firstOrNull { it.state == ImportSaveEntity.STATE_RUNNING }
                ?.let { SavingImport(SaveProgress(it.done + it.skipped, it.total)) },
        stoppedImports =
            saveCounts
                .orEmpty()
                .filter { it.state == ImportSaveEntity.STATE_STOPPED }
                .map { StoppedImport(it.batchId, it.done, it.total) }
                .toImmutableList(),
        textsFit = textsFit,
        compare = compare,
        shared =
            screen.shared?.let {
                SharedImport(
                    appName = sharedName,
                    note = sharedRead?.read?.fallback?.let(::sharedNoteOf),
                    loading = sharedRead == null && error == null,
                )
            },
    ) { event ->
        when (event) {
            is ImportActivityEvent.FilePicked -> pick(listOf(ByteArrayImportSource(event.name, event.bytes.toByteArray())))

            is ImportActivityEvent.FilesPicked -> pick(event.sources)

            ImportActivityEvent.CancelReading -> {
                readJob?.cancel()
                readProgress = null
                clear()
            }

            is ImportActivityEvent.TimeZoneChanged -> {
                zoneId = event.id
            }

            is ImportActivityEvent.FileZoneChanged -> fileZones = fileZones + (event.key to event.id)

            is ImportActivityEvent.FilterChanged -> filter = event.filter

            ImportActivityEvent.ReviewDuplicates -> filter = BatchFilter.Duplicates

            is ImportActivityEvent.DayTapped -> pick = pick.tap(event.day)

            ImportActivityEvent.RangeCleared -> pick = RangePick.None

            is ImportActivityEvent.MonthShown -> gridMonth = event.month

            is ImportActivityEvent.ItemOpened -> {
                closeOpened()
                val item = scanned?.items?.getOrNull(event.index) ?: return@ImportActivityState
                val row = rows?.getOrNull(event.index) ?: return@ImportActivityState
                opened = event.index
                openedTitle.setTextAndPlaceCursorAtEnd(row.title.orEmpty())
                openedType.select(row.type)
                if (batchFiles == null && scanned?.files?.getOrNull(item.file)?.shared == null) return@ImportActivityState
                flights.launchLatest(ImportActivityEvent.ItemOpened::class) {
                    runSuspendCatching { openedActivity = readItem(event.index) }
                        .onFailure { e -> openedError = UiError.of(UiError.Kind.ReadActivityFile, e) }
                }
            }

            ImportActivityEvent.ItemClosed -> closeOpened()

            is ImportActivityEvent.OpenCompare -> {
                closeOpened()
                comparing = event.index
            }

            ImportActivityEvent.CloseCompare -> comparing = null

            ImportActivityEvent.RetryCompare -> compareAttempt.retry()

            // Back from Compare goes back to the import.
            ImportActivityEvent.SignInAgain -> flights.launch(ImportActivityEvent.SignInAgain) { auth.signInAgain() }

            ImportActivityEvent.Back -> if (comparing != null) comparing = null else navigator.leave(event)

            is ImportActivityEvent.Saved -> navigator.leave(event)

            ImportActivityEvent.After.Done -> flights.launch(ImportActivityEvent.After.Done) { leave?.invoke(navigator) ?: navigator.pop() }

            ImportActivityEvent.After.ApplyToPast ->
                flights
                    .launch(ImportActivityEvent.After.ApplyToPast) {
                        val offer = afterImport?.pastImports ?: return@launch
                        afterImport = afterImport?.copy(pastImports = offer.copy(applying = true, done = 0, failed = false))
                        runSuspendCatching {
                            newDevices.applyToPast { done ->
                                afterImport = afterImport?.copy(pastImports = offer.copy(applying = true, done = done))
                            }
                        }
                            .onSuccess { leave?.invoke(navigator) ?: navigator.pop() }
                            .onFailure { e ->
                                afterImport = afterImport?.copy(pastImports = offer.copy(failed = true))
                                error = uiErrorOf(UiError.Kind.ApplyGearToPast, e)
                            }
                    }
                    // A screen that leaves mid-way (a rotation) cancels it: the offer, retained, comes back ready to ask again.
                    ?.invokeOnCompletion { cancelled ->
                        if (cancelled != null) {
                            afterImport = afterImport?.let { it.copy(pastImports = it.pastImports?.copy(applying = false)) }
                        }
                    }

            is ImportActivityEvent.ItemToggled -> selection = selection.toggled(event.index, matches.getOrNull(event.index))

            is ImportActivityEvent.AllShownSelected ->
                selection =
                    selection.all(
                        event.selected,
                        batch?.shown?.map { it.index }.orEmpty(),
                        matches::getOrNull,
                        duplicates = filter == BatchFilter.Duplicates,
                    )

            // Chosen on Compare, the choice closes it (feed/duplicate-compare).
            is ImportActivityEvent.DuplicateActionChanged -> {
                selection = selection.withAction(event.index, event.action)
                if (comparing == event.index) comparing = null
            }

            is ImportActivityEvent.ShownDuplicatesAction ->
                selection = selection.withShownAction(event.action, batch?.shown?.map { it.index }.orEmpty(), matches::getOrNull)

            is ImportActivityEvent.SaveBatch -> {
                // Asked of the save as it is now: the tap may come from a state shown before it started.
                if (savingBatch != null && (!stoppedShort || savingBatch in saves.running.value)) return@ImportActivityState
                // Nor once it has saved: a tap on the page as it was just before its summary would import everything twice.
                if (batchSaved != null || afterImport != null) return@ImportActivityState
                flights.launch(ImportActivityEvent.Save::class) {
                    closeOpened()
                    val scan = scanned ?: return@launch
                    val start = gearSources.minOfOrNull { it.startedAt } ?: return@launch
                    val again = savingBatch
                    val linked =
                        savingDevices.takeIf { again != null }
                            ?: runSuspendCatching { newDevices.save(start) }
                                .getOrElse { e ->
                                    error = uiErrorOf(UiError.Kind.SaveNewGear, e)
                                    return@launch
                                }
                    runSuspendCatching {
                        val choices =
                            BatchChoices(
                                training,
                                visibility.current,
                                linked.gear,
                                zoneOf,
                                visibility.clubsDefault,
                                importBatch = again ?: Tid.next(),
                            )
                        val plan = batchPlan(scan.items.size, matches, selection)
                        val first = again?.let { saveStore.nextPosition(it) } ?: 0
                        // An activity a failed run may have queued already keeps its record key, so it isn't queued twice.
                        val kept = again?.let { saveStore.pending(it) }.orEmpty()
                        val planned =
                            newBatchSave(scan, pickedSources, plan, selection, event.defaultTitles, choices, scan.uploadSource, first, kept)
                        // Workouts another app already shared keep its rkey (feed/formy-mirror), looked up once, briefly, for the batch.
                        val save = withFormyRkeys(planned, scan, activities, kept)
                        if (again == null) saveStore.start(save) else saveStore.replacePending(again, save.items)
                        // Followed only once it's written: until then, no plan would read as a save already finished.
                        savingDevices = linked
                        savingBatch = save.batchId
                        saves.launch(saveStore.account) { saveRunner.runAll() }
                    }
                        .onFailure { e -> error = uiErrorOf(UiError.Kind.SaveActivity, e) }
                }
            }

            ImportActivityEvent.RetryDuplicateCheck -> own.retry()

            ImportActivityEvent.RetryShared -> sharedAttempt.retry()

            is ImportActivityEvent.StoppedImportDismissed ->
                flights.launch(event) { runSuspendCatching { saveStore.dismiss(event.batchId) } }

            ImportActivityEvent.Trim -> if (trimmable) navigator.goTo(TrimScreen(draftId = IMPORT_DRAFT))

            is ImportActivityEvent.Save -> {
                if (!textsFit) return@ImportActivityState
                val match = matches.firstOrNull()
                val activity = adding.saved(placed?.activity, selection.isSelected(0, match)) ?: return@ImportActivityState
                flights.launch(ImportActivityEvent.Save::class) {
                    // New gear, its mounts and collections go first: a failure keeps the preview, with nothing published.
                    val linked = runSuspendCatching {
                        newDevices.save(activity.startedAt)
                    }
                        .getOrElse { e ->
                            error = uiErrorOf(UiError.Kind.SaveNewGear, e)
                            return@launch
                        }
                    runSuspendCatching {
                        val text = title.text.toString().ifBlank { event.defaultTitle?.ifBlank { null } }
                        val draft =
                            drafts
                                .trimmed(
                                    IMPORT_DRAFT,
                                    importDraft(activity, type, text, training, thresholdChanges, adding.sourceOf(source)),
                                )
                                .withDetails(details, isDive = type.sport == Sport.DIVE)
                                .copy(gear = linked.gear)
                                .let(visibility::applyTo)
                        val into = adding.into(combineTarget(match, selection.action(0, match)))
                        val bringing = sharedRead
                        val saved =
                            if (bringing == null) saveSingle(activities, manager, draft, into)
                            else bringIn(activities, manager, bringing, draft, into)
                        drafts.drop(IMPORT_DRAFT)
                        updateThresholds(profiles, activity, type.sport, previewed = thresholdChanges)
                        val after = newDevices.afterSave(linked, setOf(saved.uri))
                        if (after == null) navigator.openSaved(saved, adding)
                        else {
                            leave = { it.openSaved(saved, adding) }
                            afterImport = after
                        }
                    }
                        .onFailure { e -> error = uiErrorOf(UiError.Kind.SaveActivity, e) }
                }
            }
        }
    }
}

/** Why a shared record's preview holds only its summary, as the screen says it. */
private fun sharedNoteOf(fallback: FormyFallback): SharedImportNote =
    when (fallback) {
        FormyFallback.NO_FILE -> SharedImportNote.NoFile
        FormyFallback.TOO_LARGE -> SharedImportNote.TooLarge
        FormyFallback.UNREADABLE -> SharedImportNote.Unreadable
    }

/**
 * Saves [draft] of the shared activity [shared] at its rkey (feed/formy-adoption): brought in on its own, or, as a duplicate the athlete
 * chose to combine, published at that rkey and combined with the logged activity [into].
 */
private suspend fun bringIn(
    activities: ActivityRepository,
    manager: ActivityManager,
    shared: SharedActivity,
    draft: ActivityDraft,
    into: OwnActivity?,
): SavedSingle {
    val ready = shared.ready(draft)
    if (into == null) return SavedSingle(activities.bringIn(shared.uri, ready), combined = false)
    activities.requireFreeRkey(shared.rkey)
    return saveSingle(activities, manager, ready, into)
}

/** Saved batches this size or smaller are looked through for combine suggestions. */
private const val MAX_SUGGESTED = 50

/** The thresholds saving [activity] as [sport] would update from its device's settings; none until [training] loads. */
private fun pendingThresholds(training: TrainingDetails?, activity: ImportedActivity?, sport: String): ImmutableList<ThresholdChange> =
    ThresholdUpdates.pending(training, activity?.deviceThresholds, activity?.startedAt ?: Instant.DISTANT_PAST, sport).toImmutableList()

/**
 * The athlete's profile (their thresholds and follow policy), read once; null until it loads, and when it can't (offline, say), so the
 * import still works.
 */
@Composable
internal fun rememberOwnProfile(profiles: ProfileRepository): OwnProfile? =
    rememberRetainedExtra(Unit) { runSuspendCatching { profiles.ownProfile() }.getOrNull() }

/**
 * Updates thresholds from a saved [activity], when the athlete was shown changes ([previewed]). The activity is saved either way; a failed
 * update leaves the thresholds for the zones screen.
 */
private suspend fun updateThresholds(
    profiles: ProfileRepository,
    activity: ImportedActivity,
    sport: String,
    previewed: List<ThresholdChange>,
) {
    if (previewed.isEmpty()) return
    runSuspendCatching { profiles.applyDeviceThresholds(activity.deviceThresholds, activity.startedAt, sport, activity.device) }
}

@Suppress("MagicNumber") // Hours of the day.
internal fun partOfDay(hour: Int) =
    when (hour) {
        in 5..11 -> PartOfDay.Morning
        in 12..16 -> PartOfDay.Afternoon
        in 17..20 -> PartOfDay.Evening
        else -> PartOfDay.Night
    }

internal fun ImportedActivity.toPreview(fileName: String, zone: TimeZone, zones: ImmutableList<TimeZoneOption>?): ImportPreview {
    val line = ActivityDraft.polylineOf(samples)
    return ImportPreview(
        fileName = fileName,
        polyline = line?.polyline,
        polylineGaps = line?.gaps?.toImmutableList(),
        clock = localStart?.let { importClock(it, zone, zones) },
        device = device,
    )
}

/** Every zone, with the offset in force when the activity started: a zone with daylight saving shows the one that applied. */
internal fun zoneOptions(localStart: LocalDateTime): ImmutableList<TimeZoneOption> {
    val device = TimeZones.device().id
    // The device's zone can be one the list leaves out, like "GMT".
    val ids = if (device in TimeZones.ids) TimeZones.ids else (TimeZones.ids + device).sorted()
    return ids.map { zoneOption(TimeZone.of(it), localStart) }.toImmutableList()
}

internal fun zoneOption(zone: TimeZone, localStart: LocalDateTime): TimeZoneOption {
    val offset = zone.offsetAt(localStart.toInstant(zone))
    return TimeZoneOption(zone.id, if (offset.totalSeconds == 0) "UTC" else "UTC$offset")
}

/** The id a single file's activity is offered for trimming under (`TrimDrafts`). */
internal const val IMPORT_DRAFT = "import"

/** The part of [draft]'s route [span] keeps, encoded for the preview's map; null without GPS. */
private fun keptLine(draft: ActivityDraft, span: KeptSpan): String? =
    ActivityTrimmer.route(draft.route, draft.startedAt, span)
        .takeIf { it.size >= 2 }
        ?.let { TrackMath.encodePolyline(TrackMath.simplify(it, SegmentedPolyline.TOLERANCE_M)) }
