import Foundation
import Testing

@testable import ActivityTracker

/// What the activity forms and the dive site form say and offer (dev/shared-display-text). The rules are Kotlin's, with their own tests;
/// these hold that Swift reads each on the shared samples, and the catalog words each as the shared forms do.
@MainActor
struct ActivityFormsTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    @Test func theGearFieldNamesTheChosenItemsAndEachItemsLine() throws {
        let field = try #require(Samples.manualActivityVariants["full"]).gear
        #expect(read(GearFieldTexts.shared.summary(field: field)) == "Tarmac")
        let options = field.options.elements(as: GearOption.self)
        #expect(options.map { field.isSelected(option: $0) } == [true, false, false])
        #expect(
            options.map { read(GearFieldTexts.shared.line(option: $0)) } == [
                "Road · Public", "Shoes · Followers", "Road · Only me · Retired",
            ])
        let collection = try #require(field.collections.elements(as: GearCollectionOption.self).first)
        #expect(read(GearFieldTexts.shared.collection(collection: collection)) == "Race day · 3 items")
        #expect(GearFieldTexts.shared.notAdded(field: field) == nil)
        #expect(field.offersClear)
        let empty = try #require(Samples.manualActivity["loaded"]).gear
        #expect(read(GearFieldTexts.shared.summary(field: empty)) == "No gear")
    }

    @Test func aSetsFieldsSayTheirSetAndWhatTheyHold() throws {
        let sheet = try #require(Samples.setSheets["recorded"])
        let set = try #require(sheet.sets.elements(as: SetEntry.self).dropFirst().first)
        #expect(read(set.repsLabel) == "Set 2, reps")
        #expect(read(set.weightLabel(units: .Metric)) == "Set 2, weight in kilograms")
        #expect(read(set.recordedLabel) == "Set 2, recorded time 0:44")
        #expect(read(SetsTexts.shared.summary(field: Samples.sets)) == "8 sets · 3,950 kg")
        let wrong = try #require(Samples.setSheets["wrong"])
        #expect(!wrong.canConfirm)
        #expect(read(wrong.problem) == "Set 2: a weight goes up to 2,000 kg.")
    }

    /// feed/dive-editor: a dive's figures are read with their units in full, and each tank and choice says what it is.
    @Test func aDivesFiguresAndTanksSayWhatTheyHold() throws {
        let texts = DiveTexts.shared
        let field = try #require(Samples.diveStrips["more"])
        #expect(read(texts.summary(field: field)) == "30.2 m · 26° · 2 tanks")
        #expect(read(texts.spokenLabel(figure: .MaxDepth, units: .Imperial)) == "Max depth in feet")
        #expect(field.offers(figure: .BottomTime) && field.waters.elements(as: WaterChoice.self).count == 3)
        let tank = try #require(field.tanks.elements(as: TankRow.self).last)
        #expect(read(tank.title) == "AL40 · EAN50")
        #expect(read(tank.summary(units: .Metric)) == "190 → 120 bar")
        #expect(read(tank.removeLabel) == "Remove tank 2")
        let freediving = try #require(Samples.diveStrips["freediving"])
        #expect(!freediving.offersTanks && !freediving.offers(figure: .BottomTime))
        #expect(freediving.tanks.elements(as: TankRow.self).isEmpty)
        let sheet = try #require(Samples.tankSheets["storedSize"])
        let sizes = sheet.sizes.elements(as: TankSizeChoice.self)
        let size = try #require(sizes.first { $0.selected })
        #expect(read(size.name) == "11.6 L")
        #expect(!(try #require(Samples.tankSheets["wrong"])).canConfirm)
        let card = try #require(try #require(Samples.manualActivityVariants["dive"]).entry)
        #expect(!card.offers(figure: .Temperature) && !card.offers(figure: .Distance) && card.offers(figure: .Calories))
    }

    /// feed/dive-editor: a recorded dive says what its computer said, what stays, and offers only what can change.
    @Test func aRecordedDiveSaysWhatItsComputerSaid() throws {
        let texts = DiveTexts.shared
        let field = try #require(Samples.diveStrips["recordedCorrected"])
        #expect(!field.groupsMore && !field.offers(figure: .MaxDepth) && !field.offers(figure: .WaterTemp) && !field.offersWater)
        #expect(read(texts.recorded(field: field, figure: .DiveNumber)) == "Dive computer said 14")
        #expect(read(texts.restoreSpoken(figure: .DiveNumber)) == "Restore the recorded dive number")
        #expect(
            read(texts.kept(field: field))
                == "Your dive computer recorded the depth, time, water temperature and water type, so those stay as they are.")
        let tanks = field.tanks.elements(as: TankRow.self)
        #expect(tanks.map(\.canRemove) == [false, true])
        #expect(read(tanks[0].summary(units: .Metric)) == "200 → 60 bar, recorded")
        let sheet = try #require(Samples.tankSheets["recorded"])
        #expect(!sheet.typesStart && !sheet.typesEnd && !sheet.offersRemove)
        #expect(read(texts.recordedGas(sheet: sheet)) == "Dive computer was set to Air")
        #expect(read(texts.recordedPressures(sheet: sheet)) == "200 → 60 bar, recorded by your transmitter")
    }

    /// record/manual-entry: a swim's pools are read with their units in full, and its lengths give a distance that can't be typed.
    @Test func aSwimsPoolAndLengthsSayWhatTheyComeTo() throws {
        let texts = PoolTexts.shared
        let field = try #require(Samples.poolStrips["yards"])
        #expect(read(texts.summary(field: field)) == "64 × 25 yd")
        #expect(read(texts.sum(field: field)) == "64 × 25 yd = 1,600 yd (1.46 km)")
        let pools = field.pools.elements(as: PoolChoice.self)
        #expect(pools.map { read($0.name) } == ["25 m", "50 m", "25 yd", "Other"])
        #expect(pools.map { read($0.spokenName) } == ["25 meters", "50 meters", "25 yards", "Other"])
        #expect(pools.map(\.selected) == [false, false, true, false])
        let suggested = try #require(Samples.poolStrips["suggested"])
        #expect(read(texts.summary(field: suggested)) == "None")
        #expect(read(texts.source(field: suggested)) == "From your last swim at Kearns Aquatic Center")
        let swim = try #require(Samples.entries["swim"])
        #expect(swim.locksDistance)
        #expect(read(EntryTexts.shared.distanceValue(fields: swim)) == "1.46")
        #expect(read(EntryTexts.shared.spokenLabel(figure: .Distance, fields: swim)) == "Distance in kilometers, from your lengths")
    }

    @Test func manualEntryLabelsItsUnitsAndSavesOnceADurationIsEntered() throws {
        let texts = EntryTexts.shared
        #expect(read(texts.label(figure: .Distance, units: .Metric)) == "Distance (km)")
        #expect(read(texts.label(figure: .Temperature, units: .Imperial)) == "Temperature (°F)")
        #expect(read(texts.spokenLabel(figure: .Distance, units: .Imperial)) == "Distance in miles")
        let loaded = try #require(Samples.manualActivity["loaded"])
        let invalid = try #require(Samples.manualActivity["invalid"])
        #expect(loaded.valid)
        #expect(!invalid.valid)
        #expect(read(invalid.publishLine) == "Enter a duration to save")
    }

    /// record/manual-entry: what the strips, the duration's wheels and the save bar read from the entry.
    @Test func aManualEntrySaysWhenItWasAndWhatIsWrong() throws {
        let run = try #require(Samples.entries["run"])
        #expect((run.wholeHours, run.minutesLeft, run.secondsLeft) == (0, 52, 30))
        #expect(CalendarDay(run.date) == CalendarDay(year: 2026, month: 5, day: 31))
        #expect(read(EntryTexts.shared.figuresSummary(fields: run)) == "10.20 km · 52:30 · 5:09 /km")
        #expect(read(EntryTexts.shared.whenSummary(fields: run))?.hasPrefix("Yesterday · ") == true)
        let wrong = try #require(Samples.editActivityVariants["figuresWrong"])
        #expect(!wrong.canSave)
        #expect(read(wrong.changesTitle) == "Can’t save yet")
        let unreadable = try #require(Samples.editActivityVariants["figuresUnreadable"]?.entry)
        #expect(read(EntryTexts.shared.whenSummary(fields: unreadable)) == read(EntryTexts.shared.figuresSummary(fields: unreadable)))
        let recording = try #require(Samples.editActivityVariants["full"])
        #expect(recording.entry == nil)
    }

    /// feed/figure-corrections: a recording offers only some figures, and says what was recorded.
    @Test func aRecordingSaysWhatWasRecordedAndWhatStays() throws {
        let texts = EntryTexts.shared
        let corrected = try #require(Samples.entries["corrected"])
        #expect(!corrected.offersTimes)
        #expect(corrected.offers(figure: .Distance) && !corrected.offers(figure: .AvgHeartRate))
        #expect(read(texts.recordedDistance(fields: corrected)) == "Recorded 8.20 km")
        #expect(read(texts.spokenLabel(figure: .Distance, fields: corrected)) == "Distance in kilometers, recorded as 8.20 km")
        #expect(read(texts.restoreSpoken) == "Restore the recorded distance")
        #expect(read(texts.keptLine(fields: corrected)) == "Your device recorded the duration and heart rate, so those stay as they are.")
        let manual = try #require(Samples.entries["run"])
        #expect(manual.offersTimes && texts.keptLine(fields: manual) == nil && texts.recordedDistance(fields: manual) == nil)
    }

    /// feed/time-correction: what the When strip says of a moved recording, and which strips a recording has.
    @Test func aMovedRecordingSaysWhatWasRecordedAndWhatMoves() throws {
        let texts = StartMoveTexts.shared
        let moved = try #require(Samples.entries["moved"])
        #expect(moved.offersWhen && !moved.offersFigures)
        #expect(read(texts.recorded(fields: moved))?.hasPrefix("Recorded Sun, May 31 · ") == true)
        #expect(read(texts.line(fields: moved))?.hasPrefix("Moves the whole ride 7 hours later.") == true)
        let recording = try #require(Samples.entries["recording"])
        #expect(texts.recorded(fields: recording) == nil && texts.line(fields: recording) == nil)
        let question = try #require(Samples.entries["zoneQuestion"]?.move)
        #expect(texts.zones(move: question, query: "tokyo").map(\.id) == ["Asia/Tokyo"])
        #expect(read(texts.zone(move: question)) == "Asia/Tokyo (UTC+09:00)")
        let unreadable = try #require(Samples.entries["movableUnreadable"])
        #expect(unreadable.unreadable && !unreadable.whenUnreadable)
    }

    @Test func theTypePickerOffersTheRidesSubSportsAndMatchesASearch() throws {
        let field = try #require(Samples.manualActivityVariants["full"]).type
        let choices = SportTypeGroups.shared.subSportChoices(selected: field.selected, outdoorOnly: false)
            .elements(as: KotlinActivityType.self)
        let first = try #require(choices.first)
        #expect(read(LabelText.shared.activityType(type: first)) == "Ride")
        #expect(choices.contains { $0.key == field.selected.key })
        let gravel = field.groups(query: "gravel", source: CatalogText.shared, outdoorOnly: false).elements(as: SportTypeGroup.self)
        #expect(gravel.flatMap { $0.types.elements(as: KotlinActivityType.self) }.map(\.key) == ["ride/gravel"])
        let yoga = try #require(Samples.manualActivityVariants["noSubSports"]).type.selected
        #expect(SportTypeGroups.shared.subSportChoices(selected: yoga, outdoorOnly: false).size == 0)
    }

    @Test func theEditFormCountsItsPhotosAndNamesTheWidenedCharts() throws {
        let state = try #require(Samples.editActivityVariants["full"])
        let details = try #require(state.details)
        let dive = try #require(Samples.editActivityVariants["dive"])
        #expect(read(DetailsFormTexts.shared.photosCount(fields: details)) == "2 of 4 photos")
        #expect(details.canAddMedia)
        #expect(dive.details?.canAddMedia == false)
        let body = try #require(read(EditActivityTexts.shared.coreChartsBody(visibility: "followers")))
        #expect(body.hasSuffix("Followers."))
    }

    @Test func theDiveSiteFormSaysItsRadiusAndWhyNoSiteCanBeMade() throws {
        #expect(read(CreateSiteTexts.shared.radius(meters: 100, units: .Metric)) == "Radius: 100 m")
        #expect(read(CreateSiteTexts.shared.radius(meters: 100, units: .Imperial)) == "Radius: 328 ft")
        let inside = try #require(Samples.createDiveSite["insideZone"])
        let reason = try #require(inside.unavailable)
        #expect(read(CreateSiteTexts.shared.unavailable(reason: reason, kind: "dive"))?.contains("privacy zones") == true)
        let alone = try #require(read(CreateSiteTexts.shared.publicNote(namesDive: false, kind: "dive")))
        #expect(read(CreateSiteTexts.shared.publicNote(namesDive: true, kind: "dive"))?.hasPrefix(alone + " ") == true)
        let site = try #require(Samples.createDiveSite["loaded"])
        let unnamed = try #require(Samples.createDiveSite["invalid"])
        #expect(site.canPublish)
        #expect(!unnamed.canPublish)
        #expect(site.routeMap != nil)
    }
}
