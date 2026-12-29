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
        #expect(read(texts.keptLine(fields: corrected)) == "Your device recorded the time and heart rate, so those stay as they are.")
        let manual = try #require(Samples.entries["run"])
        #expect(manual.offersTimes && texts.keptLine(fields: manual) == nil && texts.recordedDistance(fields: manual) == nil)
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
