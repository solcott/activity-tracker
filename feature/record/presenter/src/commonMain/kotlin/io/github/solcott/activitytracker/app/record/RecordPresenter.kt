package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.toActivityDevice
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.edit.ActivityTextLimits
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.EditMedia
import io.github.solcott.activitytracker.app.edit.PhotoDescriber
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.rememberDetailsForm
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.mentions.saying
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.rememberTickingNow
import io.github.solcott.activitytracker.app.sensors.SensorsSheet
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.trim.TrimScreen
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.app.visibility.rememberNewActivityVisibility
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.trim.TrimDrafts
import io.github.solcott.activitytracker.data.activity.trim.TrimSuggestion
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.recording.RecordFigureTiles
import io.github.solcott.activitytracker.data.segments.LiveSegmentSource
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.GpsSignal
import io.github.solcott.activitytracker.location.LocationTracker
import io.github.solcott.activitytracker.location.RecordingPhoto
import io.github.solcott.activitytracker.location.RecordingState
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.sensors.SensorSession
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.io.bytestring.ByteString

/** A photo taken while recording, removed on the Save step: keyed by photo, so removing two in a row removes both. */
private data class RecordedPhotoKey(val id: Long)

@CircuitInject(RecordScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod", "LongParameterList") // One branch per control of the recording.
fun RecordPresenter(
    navigator: Navigator,
    recorder: ActivityRecorder,
    tracker: LocationTracker,
    activities: ActivityRepository,
    typeChoices: ActivityTypeChoices,
    gearChoices: GearChoices,
    defaults: ActivityDefaults,
    clock: Clock,
    profiles: ProfileRepository,
    drafts: TrimDrafts,
    figureTiles: RecordFigureTiles,
    recentTypes: RecentActivityTypes,
    liveSegments: LiveSegmentSource,
    sensors: SensorSession,
    newDeviceChoices: NewDeviceChoices,
    auth: AuthRepository,
    photoReminder: PhotoReminderSetting,
    mentions: OwnTextMentions,
): RecordState {
    val did = profiles.did
    val recording by recorder.state.collectAsState()
    val track by recorder.track.collectAsState()
    val lastFix by recorder.lastFix.collectAsState()
    val photos by recorder.photos.collectAsState()
    val usedSensors by recorder.sensors.collectAsState()
    val title = rememberTextFieldState()
    val form = rememberDetailsForm(mentions)
    // The descriptions of photos taken on the way, by photo (feed/photo-descriptions); the form keeps those of photos added on Save.
    var takenAlts by remember { mutableStateOf(emptyMap<Long, String?>()) }
    val describer = remember {
        PhotoDescriber(
            alts = { photos.map { takenAlts[it.id] } + form.media.map(EditMedia::alt) },
            describe = { index, alt ->
                val taken = photos.getOrNull(index)
                if (taken != null) takenAlts = takenAlts + (taken.id to alt) else form.describe(index - photos.size, alt)
            },
        )
    }
    val reminder = rememberPhotoReminder(photoReminder)
    var hasPermission by remember { mutableStateOf(tracker.hasPermission()) }
    // Refused as the system says (iOS), or as the prompt's last answer showed (Android, which says only then that it won't ask again).
    var systemRefuses by remember { mutableStateOf(tracker.isPermissionRefused()) }
    var promptSpent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<UiError?>(null) }
    // The clock ticks for the time and for the signal, whose fix ages between positions.
    val now = rememberTickingNow(clock)
    var finishing by rememberRetained { mutableStateOf(false) }
    var saveStep by rememberRetained { mutableStateOf(false) }
    var photoJustTaken by rememberRetained { mutableStateOf<Long?>(null) }
    var startOnFix by rememberRetained { mutableStateOf(false) }
    var sensorsOpen by rememberRetained { mutableStateOf(false) }
    val flights = rememberSingleFlight()
    val saving = flights.isRunning(RecordEvent.Save)
    // GPS recording: indoor types are for manual entry and import.
    val type = typeChoices.produce(ActivityType(Sport.RUN), outdoorOnly = true)
    KeepRecordingSport(recorder, recording, type)
    // The sensors the recording used choose their linked gear, as an import's devices do (gear/gear-sensors).
    val gearSources =
        remember(usedSensors, recording.startedAt) {
            val devices = ActivityDraft.recordedDevices(usedSensors)?.devices.orEmpty().map { it.toActivityDevice() }
            recording.startedAt?.takeIf { devices.isNotEmpty() }?.let { persistentListOf(GearSource(devices, it)) } ?: persistentListOf()
        }
    val gear = gearChoices.produce(type.selected, gearSources)
    val newDevices = newDeviceChoices.produce(gear, gearSources)
    // Offered before there's any data: what a GPS recording holds, Heart rate once there's any (record/sensors), and Gear once there's
    // some.
    val recorded =
        if (recording.heart.count > 0) ActivityDraft.RECORDED_CATEGORIES + DetailCategory.HEART_RATE else ActivityDraft.RECORDED_CATEGORIES
    val visibility = rememberNewActivityVisibility(defaults, gear.offering(recorded))
    val athlete = rememberOwnProfile(profiles)
    var athleteRead by rememberRetained { mutableStateOf(false) }

    // The sport the athlete recorded last leads and is chosen (record/record-screen-layout, Recent sport first), once.
    val recent by recentTypes.types.collectAsState(null)
    var recentChosen by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(recent) {
        recent
            ?.firstOrNull { !SportCatalog.isIndoor(it) }
            ?.let { last ->
                if (!recentChosen && recording.status == RecordingState.Status.Idle) type.select(last)
                recentChosen = true
            }
        onDispose {}
    }

    // The figure tiles chosen for this sport on this device, else its defaults.
    val sport = type.selected.sport
    val storedTiles by remember(sport) { figureTiles.tiles(sport) }.collectAsState(null)
    val chosenTiles = storedTiles?.mapNotNull { token -> FigureKind.entries.firstOrNull { it.name == token } }?.takeIf { it.isNotEmpty() }

    // A paused recording is offered for trimming (feed/activity-trim) with what it suggests; recording again drops any trim, which
    // was chosen over a shorter recording.
    var trimOffered by rememberRetained { mutableStateOf<TrimSuggestion?>(null) }
    var trimmable by rememberRetained { mutableStateOf(false) }
    val trimSpan by remember { drafts.span(RECORDING_DRAFT) }.collectAsState(null)
    LaunchedEffect(recording.status, recording.recovered, type.selected) {
        if (recording.status == RecordingState.Status.Paused) {
            val draft = recorder.snapshot()?.let { ActivityDraft.fromRecording(it, type.selected, title = null) }
            trimmable = draft != null && drafts.offer(RECORDING_DRAFT, draft)
            trimOffered = drafts.draft(RECORDING_DRAFT)?.suggestion
        } else {
            trimmable = false
            drafts.drop(RECORDING_DRAFT)
        }
    }

    // Before Start, the signal comes from watching positions without recording them; Start waits for a fix.
    LaunchedEffect(recording.status == RecordingState.Status.Idle && hasPermission) {
        if (recording.status == RecordingState.Status.Idle && hasPermission) recorder.watch()
    }

    val signal = GpsSignal.of(lastFix, now)

    // A Start that asked for access starts once the first fix comes in (after the composition that sees it, and only once: it clears
    // startOnFix first).
    SideEffect {
        if (!startOnFix) return@SideEffect
        if (recording.status != RecordingState.Status.Idle) {
            startOnFix = false
        } else if (!signal.searching) {
            startOnFix = false
            recorder.start(did.value, type.selected.recorded)
        }
    }

    // The route so far, keyed by the recording so a new point doesn't frame the map again.
    val routeKey = recording.startedAt?.let { "recording:${it.toEpochMilliseconds()}" }
    val position = lastFix?.let { GeoPoint(it.latitude, it.longitude) }
    // Segments matched on the phone, only for the athlete (record/live-segments): the one they're on is the route's highlight.
    val segments = rememberLiveSegments(liveSegments, type.selected, position, { track }, now, clock)
    val highlight = segments.highlight
    val route =
        remember(track, routeKey, highlight) {
            if (track.size < 2) null else RouteMap.of(TrackMath.encodePolyline(track), key = routeKey, highlight = highlight)
        }
    val laps = recording.lapTotals(now)
    // The profile's training details as last read: an athlete who can't be read (offline) records without zones.
    SideEffect { if (athlete != null) athleteRead = true }
    val heart = rememberRecordHeart(sensors, recording, sport, athlete?.details?.training, athleteRead, now)
    // A sport still on its default tiles shows the heart rate in place of Max speed while a strap is connected.
    val tiles =
        chosenTiles?.let(::figureTiles)
            ?: if (heart.field.status == HeartSensorStatus.Connected) RecordTexts.defaultTilesWithHeart else RecordTexts.defaultTiles
    val current = laps.lastOrNull()

    // The Save step's photos: those taken on the way first, then those added there.
    val taken =
        remember(photos, takenAlts) {
            photos.map { EditMedia.Picked(PickedPhoto(ByteString(it.bytes), it.mimeType, it.width, it.height, takenAlts[it.id])) }
        }
    val details =
        ActivityDetailsFields(
            description = form.description,
            diveSite = null,
            media = (taken + form.media).toImmutableList(),
            maxMedia = ActivityRecord.MAX_MEDIA,
            eventSink = { event ->
                when (event) {
                    is DetailsEvent.RemoveMedia ->
                        if (event.index < photos.size) {
                            val id = photos[event.index].id
                            flights.launch(RecordedPhotoKey(id)) { recorder.removePhoto(id) }
                        } else {
                            form.onEvent(DetailsEvent.RemoveMedia(event.index - photos.size))
                        }
                    is DetailsEvent.PhotosPicked -> {
                        val room = ActivityRecord.MAX_MEDIA - photos.size - form.media.size
                        if (room > 0) form.onEvent(DetailsEvent.PhotosPicked(event.photos.take(room).toImmutableList()))
                    }
                    else -> form.onEvent(event)
                }
            },
            descriptions = describer.state(reminder),
            mentions = mentions.state(form.mentions, visibility.fields.activity),
        )

    // Read in composition, so typing over or back under a limit publishes a new state.
    val textsFit = ActivityTextLimits.fits(title.text.toString(), form.description.text.toString())
    return RecordState(
        status = recording.status,
        elapsed = recording.elapsed(now),
        distanceMeters = recording.distanceMeters,
        movingSeconds = recording.movingSeconds,
        elevationGainMeters = recording.elevationGainMeters,
        recovered = recording.recovered,
        saveFailed = recording.saveFailed,
        type = type.field,
        title = title,
        hasPermission = hasPermission,
        locationRefused = !hasPermission && (systemRefuses || promptSpent),
        saving = saving,
        error = error,
        visibility = visibility.fields.saying(form.mentions),
        gear = gear.field,
        textsFit = textsFit,
        trim = TrimOffer(trimOffered, applied = trimSpan != null).takeIf { trimmable },
        finishing = finishing && recording.status != RecordingState.Status.Idle,
        saveStep = saveStep && recording.status != RecordingState.Status.Idle,
        signal = signal,
        route = route,
        position = position,
        segments = segments.field,
        maxSpeedMps = recording.maxSpeedMps,
        laps =
            if (recording.laps.isEmpty()) {
                persistentListOf()
            } else {
                laps
                    .map { LapRow(it.number, it.active.inWholeSeconds, it.distanceMeters, current = it === current) }
                    .asReversed()
                    .toImmutableList()
            },
        lapSeconds = current?.active?.inWholeSeconds ?: 0,
        lapDistanceMeters = current?.distanceMeters ?: 0.0,
        tiles = tiles,
        photoMarks =
            photos
                .mapNotNull { photo -> photo.latitude?.let { lat -> photo.longitude?.let { PhotoMark(photo.id, GeoPoint(lat, it)) } } }
                .toImmutableList(),
        photoCount = photos.size,
        maxPhotos = ActivityRecord.MAX_MEDIA,
        photoJustTaken = photoJustTaken?.takeIf { id -> photos.any { it.id == id } },
        details = details,
        heart = heart.field,
        sensorsSheet = SensorsSheet.takeIf { sensorsOpen },
        newDevices = if (saveStep) newDevices.fields else NewDevicesFields(),
    ) { event ->
        when (event) {
            is RecordEvent.PermissionResult -> {
                hasPermission = event.granted
                systemRefuses = tracker.isPermissionRefused()
                promptSpent = !event.granted && !event.canAskAgain
                // The Start that asked goes ahead once there's a fix.
                if (event.granted) startOnFix = true
            }

            RecordEvent.CheckAccess -> {
                hasPermission = tracker.hasPermission()
                systemRefuses = tracker.isPermissionRefused()
            }

            RecordEvent.SettingsOpened -> {
                // Settings can set it back to asking every time, so Start asks on return; refused still, its answer says so again.
                promptSpent = false
            }

            RecordEvent.Start -> {
                // Held while searching: Start without GPS is the way past it.
                if (!signal.searching) recorder.start(did.value, type.selected.recorded)
            }

            RecordEvent.StartWithoutGps -> {
                recorder.start(did.value, type.selected.recorded)
            }

            RecordEvent.Pause -> {
                recorder.pause()
            }

            RecordEvent.Resume -> {
                recorder.resume()
            }

            RecordEvent.Finish -> {
                finishing = true
            }

            RecordEvent.KeepGoing -> {
                finishing = false
            }

            RecordEvent.SaveRide -> {
                // The Save step stands over the recording paused, so nothing more is counted while the athlete writes.
                if (recording.status == RecordingState.Status.Recording) recorder.pause()
                saveStep = true
            }

            RecordEvent.Lap -> {
                recorder.lap()
            }

            is RecordEvent.PhotoTaken -> {
                flights.launch(RecordEvent.PhotoTaken::class) {
                    val photo = event.photo
                    val kept =
                        recorder.addPhoto(
                            RecordingPhoto(clock.now(), photo.bytes.toByteArray(), photo.mimeType, photo.width, photo.height),
                            maxPhotos = ActivityRecord.MAX_MEDIA,
                        )
                    if (kept) photoJustTaken = recorder.photos.value.lastOrNull()?.id
                }
            }

            RecordEvent.UndoPhoto -> {
                val id = photoJustTaken ?: return@RecordState
                photoJustTaken = null
                flights.launch(RecordEvent.UndoPhoto) { recorder.removePhoto(id) }
            }

            RecordEvent.PhotoNoticeShown -> {
                photoJustTaken = null
            }

            is RecordEvent.ChooseTile -> {
                val chosen = tiles.map { it.kind }.toMutableList()
                if (event.index in chosen.indices) {
                    chosen[event.index] = event.kind
                    flights.launch(RecordEvent.ChooseTile::class) { figureTiles.save(sport, chosen.map { it.name }) }
                }
            }

            RecordEvent.Discard -> {
                flights.launch(RecordEvent.Discard) {
                    drafts.drop(RECORDING_DRAFT)
                    recorder.discard()
                    finishing = false
                    saveStep = false
                    navigator.pop()
                }
            }

            RecordEvent.Save -> {
                if (!textsFit) return@RecordState
                error = null
                flights.launch(RecordEvent.Save) {
                    // Paused and still saved: a refused publish leaves it here to try again or discard.
                    val result = recorder.finish() ?: return@launch
                    // New gear for the sensors goes first: a failure keeps the Save step, with nothing published.
                    val linked = runSuspendCatching {
                        newDevices.save(result.state.startedAt ?: clock.now())
                    }
                        .getOrElse { e ->
                            error = uiErrorOf(UiError.Kind.SaveNewGear, e)
                            return@launch
                        }
                    val taken = recorder.photos.value.map { NewPhoto(it.bytes, it.mimeType, it.width, it.height, takenAlts[it.id]) }
                    runSuspendCatching {
                        val saved =
                            activities.publish(
                                drafts
                                    .trimmed(
                                        RECORDING_DRAFT,
                                        ActivityDraft.fromRecording(
                                            result,
                                            type.selected,
                                            title.text.toString().ifBlank { null },
                                        ),
                                    )
                                    .copy(gear = linked.gear, heartRateZones = heart.zones)
                                    .withDetails(form.writtenDescription(), diveSite = null, photos = taken + form.newPhotos())
                                    .let(visibility::applyTo),
                            )
                        drafts.drop(RECORDING_DRAFT)
                        recorder.finished()
                        finishing = false
                        saveStep = false
                        // The saved activity opens, asking whether to combine it with another of the athlete's.
                        navigator.pop()
                        navigator.goTo(ActivityDetailScreen(saved.value, suggestOnOpen = true))
                    }
                        .onFailure { e -> error = uiErrorOf(UiError.Kind.SaveActivity, e) }
                }
            }

            RecordEvent.SignInAgain -> flights.launch(RecordEvent.SignInAgain) { auth.signInAgain() }

            RecordEvent.Back -> {
                // Back from the Save step returns to the Finish question with the recording kept.
                if (saveStep) saveStep = false else navigator.pop()
            }

            RecordEvent.OpenSensors -> sensorsOpen = true

            RecordEvent.CloseSensors -> sensorsOpen = false

            RecordEvent.OpenTrainingZones -> navigator.goTo(TrainingZonesScreen)

            RecordEvent.Trim -> {
                if (trimmable) navigator.goTo(TrimScreen(draftId = RECORDING_DRAFT))
            }
        }
    }
}

/** The id the paused recording is offered for trimming under (`TrimDrafts`). */
internal const val RECORDING_DRAFT = "recording"
