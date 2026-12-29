package io.github.solcott.activitytracker.app.gear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriber
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.rememberApprovesFollowers
import io.github.solcott.activitytracker.app.readyFormContent
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.gear.GearCollection
import io.github.solcott.activitytracker.data.gear.GearCollections
import io.github.solcott.activitytracker.data.gear.GearDefaults
import io.github.solcott.activitytracker.data.gear.GearItem
import io.github.solcott.activitytracker.data.gear.GearMountException
import io.github.solcott.activitytracker.data.gear.GearPhotoEdit
import io.github.solcott.activitytracker.data.gear.GearRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitFactors.SECONDS_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearAutoAssignRecord
import io.github.solcott.activitytracker.lexicon.app.GearItemRecord
import io.github.solcott.activitytracker.lexicon.app.GearMounts
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.kinds
import io.github.solcott.activitytracker.lexicon.app.knownKind
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

private val TYPES: ImmutableList<String> = GearType.all.toImmutableList()

/**
 * Adds or edits a gear item. Every save, retire and delete is a direct call ([GearRepository]) that goes back to the list when it's done,
 * and keeps the form as filled in when it fails. A new item starts at Only me. The activity types it's a default for are saved after the
 * item, to the athlete's private defaults ([GearDefaults]), and then the collections it's in ([GearCollections]), each only when they
 * changed. A new item opened to mount ([EditGearScreen.mountOn]) starts as a component and, once saved, is mounted there from today, in
 * place of [EditGearScreen.replacing] when that's set (gear/gear-components). An item mounted now shows what it's on, read-only.
 */
@CircuitInject(EditGearScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // One form, and one branch per event.
fun EditGearPresenter(
    screen: EditGearScreen,
    navigator: Navigator,
    gear: GearRepository,
    gearDefaults: GearDefaults,
    collections: GearCollections,
    profiles: ProfileRepository,
    unitsRepository: UnitsRepository,
    recentTypes: RecentActivityTypes,
    clock: Clock,
    photoReminder: PhotoReminderSetting,
): EditGearState {
    val rkey = screen.rkey
    val reload = rememberReload()
    val loaded = produceRetainedContentState<GearItem?>(null, reload.key) { rkey?.let(gear::itemOutcome) ?: emptyFlow() }
    var existing by rememberRetained { mutableStateOf<GearItem?>(null) }
    val saveWaiting by remember(rkey) { rkey?.let(gear::saveWaiting) ?: flowOf(false) }.collectAsState(false)
    val name = rememberTextFieldState()
    val brand = rememberTextFieldState()
    val model = rememberTextFieldState()
    val weight = rememberTextFieldState()
    val startingDistance = rememberTextFieldState()
    val startingTime = rememberTextFieldState()
    val units by unitsRepository.units.collectAsState()
    val sportUsage by recentTypes.usage.collectAsState(SportUsage.None)
    val notes = rememberTextFieldState()
    var type by rememberRetained { mutableStateOf(if (screen.mountOn != null) GearType.COMPONENT else GearType.BIKE) }
    // As stored, so a kind this client doesn't know survives a save unless the type changes.
    var kind by rememberRetained { mutableStateOf<String?>(null) }
    var sports by rememberRetained { mutableStateOf(emptyList<String>()) }
    // As read for the item, and as the athlete has them now; null until read (a new item has none). Unread is never none: the field is
    // locked until it's read, since saving writes exactly the types shown.
    val defaultsReload = rememberReload()
    val defaultsRead =
        produceRetainedContentState<GearAutoAssignRecord?>(null, defaultsReload.key) {
            if (rkey == null) emptyFlow() else gearDefaults.recordOutcome()
        }
    var savedDefaults by rememberRetained { mutableStateOf<List<ActivityType>?>(if (rkey == null) emptyList() else null) }
    var defaultFor by rememberRetained { mutableStateOf<List<ActivityType>?>(null) }
    // The athlete's collections, the rkeys of those listing the item as read, and as the athlete has them now; null until changed.
    var allCollections by rememberRetained { mutableStateOf(emptyList<GearCollection>()) }
    var savedCollections by rememberRetained { mutableStateOf<Set<String>?>(null) }
    var inCollections by rememberRetained { mutableStateOf<Set<String>?>(null) }
    var visibility by rememberRetained { mutableStateOf(Visibility.SELF) }
    var acquiredOn by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var retiredAt by rememberRetained { mutableStateOf<Instant?>(null) }
    var photo by rememberRetained { mutableStateOf<GearPhoto?>(null) }
    var photoEdit by rememberRetained { mutableStateOf<GearPhotoEdit>(GearPhotoEdit.Keep) }
    val reminder = rememberPhotoReminder(photoReminder)
    // One photo at most: a saved one's new description keeps its blob, a picked one's goes up with it (feed/photo-descriptions).
    val describer = remember {
        PhotoDescriber({ listOfNotNull(photo).map { it.alt } }) { _, alt ->
            val now = photo?.described(alt) ?: return@PhotoDescriber
            photo = now
            photoEdit =
                when (now) {
                    is GearPhoto.Picked -> GearPhotoEdit.Replace(now.photo.toNewPhoto())
                    is GearPhoto.Saved -> GearPhotoEdit.Describe(alt)
                }
        }
    }
    var nameMissing by remember { mutableStateOf(false) }
    var confirmingDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val zone = remember { TimeZones.device() }
    val openMount = GearMounts.open(loaded.data?.record?.mounts)
    val parentName by
        produceState<String?>(null, openMount?.parent) {
            val parent = openMount?.parent?.rkey ?: return@produceState
            value = runSuspendCatching { gear.item(parent)?.record?.name }.getOrNull()
        }
    val approvesFollowers = rememberApprovesFollowers(profiles)
    SideEffect(rkey, defaultsRead.data) {
        val record = defaultsRead.data
        if (rkey != null && savedDefaults == null && record != null) {
            savedDefaults = GearDefaults.typesFor(record, AtUri.of(gear.did, Nsid.GEAR_ITEM, rkey))
        }
    }
    val shownDefaults = defaultFor ?: savedDefaults.orEmpty()
    LaunchedEffect(rkey) {
        if (savedCollections == null) {
            runSuspendCatching { collections.all() }
                .onSuccess { read ->
                    allCollections = read
                    val uri = rkey?.let { AtUri.of(gear.did, Nsid.GEAR_ITEM, it) }
                    savedCollections = read.filter { uri != null && uri in it.items }.map { it.rkey }.toSet()
                }
        }
    }
    val shownCollections = inCollections ?: savedCollections.orEmpty()

    val discard = rememberDiscardGuard(navigator)

    fun values() =
        FormValues(
            type = type,
            kind = GearType.knownKind(type, kind),
            name = name.text.trim().toString(),
            notes = notes.text.trim().toString(),
            brand = brand.text.trim().toString(),
            model = model.text.trim().toString(),
            weight = weight.text.trim().toString(),
            sports = sports.toSet(),
            startingDistance = startingDistance.text.trim().toString(),
            startingTime = startingTime.text.trim().toString(),
            acquiredOn = acquiredOn,
            visibility = visibility,
            photo = photo,
        )
    // What the changes are counted against: the item as read once seeded, or a new item's blank form as first composed.
    var seedValues by rememberRetained { mutableStateOf<FormValues?>(null) }
    val blank = rememberRetained { values() }

    val seed =
        rememberFormSeed(loaded) { item ->
            val record = item.record
            existing = item
            name.setTextAndPlaceCursorAtEnd(record.name)
            brand.setTextAndPlaceCursorAtEnd(record.brand.orEmpty())
            model.setTextAndPlaceCursorAtEnd(record.model.orEmpty())
            weight.setTextAndPlaceCursorAtEnd(record.weight?.toString().orEmpty())
            startingDistance.setTextAndPlaceCursorAtEnd(
                record.startingDistance?.let { DistanceFieldValue.format(it.toDouble(), units, decimals = 1, trimZeros = true) }.orEmpty(),
            )
            startingTime.setTextAndPlaceCursorAtEnd(record.startingTime?.let { formatStarting(it.toDouble() / SECONDS_PER_HOUR) }.orEmpty())
            notes.setTextAndPlaceCursorAtEnd(record.notes.orEmpty())
            type = record.type
            kind = record.kind
            sports = record.sports.orEmpty()
            visibility = item.visibility
            acquiredOn = record.acquiredAt?.toLocalDateTime(TimeZone.UTC)?.date
            retiredAt = record.retiredAt
            photo = item.photoUrl?.let { GearPhoto.Saved(it, item.record.photo?.alt) }
            seedValues = values()
        }
    val changes =
        GearChange.of(
            buildSet {
                (if (rkey == null) blank else seedValues)?.let { addAll(it.changedParts(values())) }
                if (defaultFor != null && defaultFor.orEmpty().toSet() != savedDefaults.orEmpty().toSet()) add(GearPart.Defaults)
                if (inCollections != null && inCollections != savedCollections.orEmpty()) add(GearPart.Collections)
            },
        )

    fun save(retired: Instant?) {
        val trimmed = name.text.trim().toString()
        if (trimmed.isEmpty()) {
            nameMissing = true
            return
        }
        nameMissing = false
        error = null
        flights.launch(SAVE) {
            val base = existing?.record ?: GearItemRecord(trimmed, type = type, createdAt = clock.now())
            val record =
                base.copy(
                    name = trimmed,
                    type = type,
                    kind = kind,
                    brand = brand.trimmedOrNull(),
                    model = model.trimmedOrNull(),
                    sports = sports.ifEmpty { null },
                    weight = weight.text.toString().toIntOrNull()?.coerceIn(0, GearItemRecord.MAX_WEIGHT),
                    startingDistance = DistanceFieldValue.parse(startingDistance.text.toString(), units)?.takeIf { it >= 0 }?.roundToLong(),
                    startingTime = startingTime.parsedOrNull { it * SECONDS_PER_HOUR },
                    notes = notes.trimmedOrNull(),
                    acquiredAt = acquiredOn?.atStartOfDayIn(TimeZone.UTC),
                    retiredAt = retired,
                )
            runSuspendCatching {
                val saved = gear.save(existing, record, visibility, photoEdit)
                existing = saved
                // Only when changed: an older session can still save the item itself.
                val types = defaultFor
                if (types != null && types.toSet() != savedDefaults.orEmpty().toSet()) {
                    gearDefaults.setTypes(saved.uri(gear.did), types)
                    savedDefaults = types
                }
                val chosen = inCollections
                if (chosen != null && chosen != savedCollections.orEmpty()) {
                    collections.setMembership(saved.uri(gear.did), chosen)
                    savedCollections = chosen
                }
                val mountOn = screen.mountOn?.let(::AtUri)
                if (rkey == null && mountOn != null) {
                    val today = clock.todayIn(zone).atStartOfDayIn(zone)
                    val replacing = screen.replacing?.let(::AtUri)?.rkey?.let { gear.item(it) }
                    if (replacing != null) gear.replace(replacing, saved, today) else gear.mount(saved, mountOn, today)
                }
            }
                .onSuccess { navigator.pop() }
                .onFailure { error = if (it is GearMountException) mountErrorOf(it) else gearErrorOf(UiError.Kind.SaveGear, it) }
        }
    }

    val content = if (rkey == null) readyFormContent() else loaded.formContent(seeded = seed != null)
    return EditGearState(
        sportUsage = sportUsage,
        content = content,
        isNew = rkey == null,
        name = name,
        brand = brand,
        model = model,
        weight = weight,
        startingDistance = startingDistance,
        startingTime = startingTime,
        units = units,
        notes = notes,
        type = type,
        types = TYPES,
        kind = GearType.knownKind(type, kind),
        kinds = GearType.kinds(type).toImmutableList(),
        sports = sports.toImmutableList(),
        defaultFor = shownDefaults.toImmutableList(),
        defaultsContent = defaultsRead.formContent(seeded = savedDefaults != null),
        collections = allCollections.map { GearCollectionChoice(it.rkey, it.record.name, it.rkey in shownCollections) }.toImmutableList(),
        visibility = visibility,
        acquiredOn = acquiredOn,
        retiredOn = retiredAt?.toLocalDateTime(zone)?.date,
        mountedOn =
            openMount?.let { mount -> parentName?.let { GearMountedOn(mount.parent.value, it, mount.from.toLocalDateTime(zone).date) } },
        photo = photo,
        descriptions = describer.state(reminder),
        nameMissing = nameMissing && name.text.isBlank(),
        saving = flights.isRunning(SAVE) || flights.isRunning(DELETE),
        saveWaiting = saveWaiting,
        confirmingDelete = confirmingDelete,
        approvesFollowers = approvesFollowers,
        error = error,
        changes = changes,
        confirmDiscard = discard.confirming,
        named = name.text.isNotBlank(),
    ) { event ->
        when (event) {
            EditGearEvent.Back -> discard.back(changes.isNotEmpty(), saving = flights.isRunning(SAVE))
            EditGearEvent.Discard -> discard.discard()
            EditGearEvent.KeepEditing -> discard.keepEditing()
            EditGearEvent.Retry -> reload.retry()
            is EditGearEvent.TypeChanged -> {
                if (event.type != type) kind = null
                type = event.type
            }
            is EditGearEvent.KindChanged -> kind = event.kind
            is EditGearEvent.ToggleSport ->
                sports = if (event.sport in sports) sports - event.sport else (sports + event.sport).take(GearItemRecord.MAX_SPORTS)
            EditGearEvent.RetryDefaults -> defaultsReload.retry()
            is EditGearEvent.ToggleDefault ->
                if (savedDefaults != null) {
                    defaultFor = if (event.type in shownDefaults) shownDefaults - event.type else shownDefaults + event.type
                }
            is EditGearEvent.ToggleCollection ->
                inCollections = if (event.rkey in shownCollections) shownCollections - event.rkey else shownCollections + event.rkey
            is EditGearEvent.VisibilityChanged -> visibility = event.visibility
            is EditGearEvent.AcquiredChanged -> acquiredOn = event.date
            is EditGearEvent.PhotoPicked -> {
                photo = GearPhoto.Picked(event.photo)
                photoEdit = GearPhotoEdit.Replace(event.photo.toNewPhoto())
            }
            EditGearEvent.RemovePhoto -> {
                photo = null
                photoEdit = GearPhotoEdit.Remove
            }
            EditGearEvent.Save -> save(retiredAt)
            // Retiring saves at once, so it waits while anything else is unsaved, which it would save too.
            EditGearEvent.Retire ->
                if (changes.isEmpty()) {
                    confirmingDelete = false
                    save(clock.now())
                }
            EditGearEvent.Unretire -> if (changes.isEmpty()) save(null)
            EditGearEvent.Delete -> confirmingDelete = true
            EditGearEvent.DismissDelete -> confirmingDelete = false
            EditGearEvent.OpenMountedOn -> openMount?.let { navigator.goTo(GearScreen(it.parent.value)) }
            EditGearEvent.ConfirmDelete -> {
                confirmingDelete = false
                val item = existing ?: return@EditGearState
                error = null
                flights.launchAction(DELETE, { gearErrorOf(UiError.Kind.DeleteGear, it) }, onError = { error = it }) {
                    gear.delete(item)
                    navigator.pop()
                }
            }
        }
    }
}

/** What the form holds, by strip, compared with the item as read to name what changed. Text is trimmed, as it's saved. */
private data class FormValues(
    val type: String,
    val kind: String?,
    val name: String,
    val notes: String,
    val brand: String,
    val model: String,
    val weight: String,
    val sports: Set<String>,
    val startingDistance: String,
    val startingTime: String,
    val acquiredOn: LocalDate?,
    val visibility: String,
    val photo: GearPhoto?,
) {
    /** The strips whose values differ in [now]. */
    fun changedParts(now: FormValues): Set<GearPart> = buildSet {
        if (type != now.type || kind != now.kind) add(GearPart.ItemType)
        if (name != now.name || notes != now.notes) add(GearPart.NameAndNotes)
        if (brand != now.brand || model != now.model || weight != now.weight) add(GearPart.Maker)
        if (photo != now.photo) add(GearPart.Photo)
        if (sports != now.sports) add(GearPart.Sports)
        if (startingDistance != now.startingDistance || startingTime != now.startingTime || acquiredOn != now.acquiredOn) {
            add(GearPart.Starting)
        }
        if (visibility != now.visibility) add(GearPart.Visibility)
    }
}

private const val SAVE = "save"
private const val DELETE = "delete"

private fun TextFieldState.trimmedOrNull(): String? = text.trim().toString().ifEmpty { null }

/** The field's number, in its unit, as stored ([toStored]: seconds), rounded; null when empty, unreadable or negative. */
private fun TextFieldState.parsedOrNull(toStored: (Double) -> Double): Long? =
    parseDecimal(text.toString())?.takeIf { it >= 0 }?.let { toStored(it).roundToLong() }

/** A starting time for its field: up to one decimal, ungrouped, so [parsedOrNull] reads it back. */
private fun formatStarting(value: Double): String = formatDecimal(value, decimals = 1, trimZeros = true, grouping = null)
