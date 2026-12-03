package io.github.solcott.activitytracker.app.gear

import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.GearType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString

/** What the gear and collection forms say and offer (dev/shared-display-text). */
class EditGearTextsTest {
    /** A saved bike for no sport, with nothing mounted, retired or pictured; each test changes what it is about. */
    private val base =
        EditGearState(
            content = ContentState(Unit, Origin.Network, LoadStatus.Idle),
            isNew = false,
            name = textFieldStateOf(""),
            brand = textFieldStateOf(""),
            model = textFieldStateOf(""),
            weight = textFieldStateOf(""),
            startingDistance = textFieldStateOf(""),
            startingTime = textFieldStateOf(""),
            units = UnitSystem.Metric,
            notes = textFieldStateOf(""),
            type = GearType.BIKE,
            types = GearType.all.toImmutableList(),
            kind = null,
            kinds = GearType.kinds(GearType.BIKE).toImmutableList(),
            sports = persistentListOf(),
            visibility = Visibility.SELF,
            acquiredOn = null,
            retiredOn = null,
            photo = null,
            nameMissing = false,
            saving = false,
            confirmingDelete = false,
            approvesFollowers = false,
            error = null,
            eventSink = {},
        )

    private fun state() = base

    private fun state(sports: List<String>) = base.copy(sports = sports.toImmutableList())

    private fun state(defaultFor: List<ActivityType>, sports: List<String> = emptyList()) =
        base.copy(defaultFor = defaultFor.toImmutableList(), sports = sports.toImmutableList())

    private fun pair(a: AppText, b: AppText) = AppText.named("text_list_pair", a, b)

    @Test
    fun titlesSayWhetherItIsNew() {
        assertEquals(AppText.named("gear_new_title"), base.copy(isNew = true).title)
        assertEquals(AppText.named("gear_edit_title"), state().title)
        assertEquals(AppText.named("gear_collection_new"), EditGearTexts.collectionTitle(isNew = true))
        assertEquals(AppText.named("gear_collection_edit_title"), EditGearTexts.collectionTitle(isNew = false))
    }

    @Test
    fun sportsAreJoinedOrAnySport() {
        assertEquals(AppText.named("gear_sports_none"), state().sportsLabel)
        assertEquals(LabelText.sport(Sport.RIDE), state(sports = listOf(Sport.RIDE)).sportsLabel)
        assertEquals(
            pair(pair(LabelText.sport(Sport.RIDE), LabelText.sport(Sport.RUN)), LabelText.sport(Sport.SWIM)),
            state(sports = listOf(Sport.RIDE, Sport.RUN, Sport.SWIM)).sportsLabel,
        )
    }

    @Test
    fun defaultsAreJoinedOrNone() {
        assertEquals(AppText.named("gear_default_for_none"), state().defaultForLabel)
        val gravel = ActivityType(Sport.RIDE, "gravel")
        assertEquals(
            pair(LabelText.activityType(ActivityType(Sport.RIDE)), LabelText.activityType(gravel)),
            state(defaultFor = listOf(ActivityType(Sport.RIDE), gravel)).defaultForLabel,
        )
    }

    @Test
    fun theKindIsItsNameOrNone() {
        assertEquals(AppText.named("gear_kind_none"), state().kindLabel)
        assertEquals(GearTexts.kind(GearType.BIKE, "gravel"), base.copy(kind = "gravel").kindLabel)
        val options = state().kindOptions
        assertEquals(GearKindOption(null, AppText.named("gear_kind_none")), options.first())
        assertEquals(GearType.kinds(GearType.BIKE), options.drop(1).map { it.kind })
    }

    @Test
    fun aTypeWithoutKindsOffersNone() {
        val other = base.copy(type = GearType.OTHER, kinds = persistentListOf())
        assertFalse(other.showsKind)
        assertTrue(state().showsKind)
    }

    @Test
    fun theStartingDistanceIsInTheAthletesUnits() {
        assertEquals(AppText.named("gear_starting_distance_km"), state().startingDistanceLabel)
        assertEquals(AppText.named("gear_starting_distance_mi"), base.copy(units = UnitSystem.Imperial).startingDistanceLabel)
    }

    @Test
    fun thePhotoButtonAddsOrChanges() {
        assertEquals(AppText.named("gear_photo_add"), state().photoAction)
        assertEquals(AppText.named("gear_photo_change"), base.copy(photo = GearPhoto.Saved("https://x/a.webp")).photoAction)
        val picked = GearPhoto.Picked(PickedPhoto(ByteString(1, 2), "image/webp", 1, 1))
        assertEquals(AppText.named("gear_photo_change"), base.copy(photo = picked).photoAction)
    }

    @Test
    fun mountedAndRetiredLinesShowTheirDays() {
        val mounted = GearMountedOn("at://x", "Gravel bike", LocalDate(2026, 7, 1))
        assertEquals(
            AppText.named("gear_mounted_on_since", AppText.written("Gravel bike"), DateText.date(2026, 7, 1)),
            base.copy(mountedOn = mounted).mountedOnLabel,
        )
        assertNull(state().mountedOnLabel)
        assertEquals(
            AppText.named("gear_retired_on", DateText.date(2026, 8, 1)),
            base.copy(retiredOn = LocalDate(2026, 8, 1)).retiredOnLabel,
        )
        assertTrue(base.copy(retiredOn = LocalDate(2026, 8, 1)).isRetired)
        assertNull(state().retiredOnLabel)
        assertFalse(state().isRetired)
    }

    @Test
    fun saveShowsOnceTheFormHasLoaded() {
        assertTrue(state().showsSave)
        assertFalse(state().copy(content = ContentState(Unit, null, LoadStatus.Loading)).showsSave)
    }

    @Test
    fun savingDisablesTheForm() {
        assertTrue(state().enabled)
        assertFalse(base.copy(saving = true).enabled)
    }

    @Test
    fun managementShowsForASavedItem() {
        assertTrue(state().showsManagement)
        assertFalse(base.copy(isNew = true).showsManagement)
    }

    @Test
    fun membershipIsAskedOfTheState() {
        val s = state(defaultFor = listOf(ActivityType(Sport.RIDE, "gravel")), sports = listOf(Sport.RIDE))
        assertTrue(s.isForSport(Sport.RIDE))
        assertFalse(s.isForSport(Sport.RUN))
        assertTrue(s.isDefaultFor(ActivityType(Sport.RIDE, "gravel")))
        assertFalse(s.isDefaultFor(ActivityType(Sport.RIDE)))
    }

    @Test
    fun visibilityOffersAllFourAndTheFollowersNote() {
        assertEquals(Visibility.all, state().visibilityOptions)
        assertNull(state().followersNote)
        assertEquals(AppText.named("visibility_followers_open_note"), base.copy(visibility = Visibility.FOLLOWERS).followersNote)
        assertNull(base.copy(visibility = Visibility.FOLLOWERS, approvesFollowers = true).followersNote)
    }

    @Test
    fun theCollectionFormsConditions() {
        val collection =
            EditGearCollectionState(
                content = ContentState(Unit),
                isNew = true,
                name = textFieldStateOf(""),
                notes = textFieldStateOf(""),
                eventSink = {},
            )
        assertEquals(AppText.named("gear_collection_new"), collection.title)
        assertEquals(AppText.named("gear_collection_edit_title"), collection.copy(isNew = false).title)
        assertTrue(collection.enabled)
        assertFalse(collection.copy(saving = true).enabled)
        assertTrue(collection.canAdd)
        assertFalse(collection.copy(full = true).canAdd)
    }

    @Test
    fun limitsAreTheRecordsAndTheFormsOwn() {
        assertEquals(7, EditGearLimits.weightDigits)
        assertEquals(9, EditGearLimits.starting)
        assertTrue(EditGearLimits.name > 0 && EditGearLimits.collectionName > 0)
    }

    @Test fun aJoinedListOfNoneIsNull() = assertNull(AppText.joined(persistentListOf()))

    @Test
    fun theStripsSummariseTheirValues() {
        assertEquals(
            AppText.named("gear_total_joined", GearTexts.type(GearType.BIKE), GearTexts.kind(GearType.BIKE, "gravel")),
            EditGearTexts.typeSummary(GearType.BIKE, "gravel"),
        )
        assertEquals(GearTexts.type(GearType.HELMET), EditGearTexts.typeSummary(GearType.HELMET, null))
        assertEquals(AppText.written("Gravel bike"), EditGearTexts.nameSummary(" Gravel bike ", ""))
        assertEquals(
            AppText.named("gear_total_joined", AppText.named("gear_name_summary_none"), AppText.written("Bought used")),
            EditGearTexts.nameSummary("", "Bought used"),
        )
        assertEquals(
            AppText.named("gear_total_joined", AppText.written("Rivendell Appaloosa"), StatText.weight(11_200, UnitSystem.Metric)),
            EditGearTexts.makerSummary("Rivendell", "Appaloosa", "11200", UnitSystem.Metric),
        )
        assertEquals(
            AppText.named("unit_weight_lb", AppText.written(formatDecimal(24.7, 1))),
            EditGearTexts.makerSummary("", "", "11200", UnitSystem.Imperial),
            "a weight in pounds for imperial units",
        )
        assertEquals(AppText.named("gear_maker_summary_none"), EditGearTexts.makerSummary(" ", "", "", UnitSystem.Metric))
        assertEquals(AppText.named("gear_photo_summary_none"), EditGearTexts.photoSummary(null))
        assertEquals(AppText.named("gear_photo_summary_added"), EditGearTexts.photoSummary(GearPhoto.Saved("https://x/p.webp")))
    }

    @Test
    fun beforeTrackingSummarisesTheStartingUsageAndTheAcquiredDate() {
        val acquired = LocalDate(2024, 3, 2)
        assertEquals(
            AppText.named(
                "gear_total_joined",
                AppText.named("unit_distance_km", AppText.written(formatWhole(2_000))),
                AppText.named("gear_acquired_on", DateText.of(acquired)),
            ),
            EditGearTexts.startingSummary("2000", "", acquired, UnitSystem.Metric),
        )
        assertEquals(
            AppText.named("gear_total_hours", AppText.written(formatDecimal(12.5, 1, trimZeros = true))),
            EditGearTexts.startingSummary("", "12.5", null, UnitSystem.Imperial),
        )
        assertEquals(AppText.named("gear_starting_summary_none"), EditGearTexts.startingSummary("0", "", null, UnitSystem.Metric))
    }

    @Test
    fun theSaveBarCountsAndNamesTheChangedStrips() {
        val changes = GearChange.of(setOf(GearPart.Sports, GearPart.NameAndNotes))
        assertEquals(listOf(GearPart.NameAndNotes, GearPart.Sports), changes.map { it.part }, "in the form's order")
        assertEquals(AppText.count("edit_changes", 2), EditGearTexts.changesTitle(changes))
        assertEquals(
            AppText.joined(listOf(AppText.named("gear_change_name"), AppText.named("gear_sports"))),
            EditGearTexts.changesLine(changes),
        )
        assertEquals(AppText.named("edit_no_changes"), EditGearTexts.changesTitle(emptyList()))
        assertEquals(AppText.named("edit_nothing_to_save"), EditGearTexts.changesLine(emptyList()))
        assertEquals(AppText.named("gear_new_item"), EditGearTexts.changesTitle(emptyList(), isNew = true))
        assertEquals(AppText.named("gear_collection_new"), EditGearTexts.changesTitle(emptyList(), isNew = true, collection = true))
        assertEquals(AppText.named("gear_name_to_save"), EditGearTexts.changesLine(emptyList(), isNew = true, named = false))
    }

    @Test
    fun saveAndRetireFollowTheChanges() {
        assertFalse(base.canSave, "nothing changed")
        val changed = base.copy(changes = GearChange.of(setOf(GearPart.Sports)))
        assertTrue(changed.canSave)
        assertFalse(changed.copy(saving = true).canSave)
        assertTrue(base.copy(isNew = true).canSave, "a new item's save asks for a name when pressed")
        assertTrue(base.canRetire)
        assertNull(base.retireNote)
        assertFalse(changed.canRetire)
        assertEquals(EditGearTexts.saveFirst, changed.retireNote)
        assertTrue(base.copy(isNew = true).opensName)
        assertTrue(base.copy(nameMissing = true).opensName)
        assertFalse(base.opensName)
    }
}
