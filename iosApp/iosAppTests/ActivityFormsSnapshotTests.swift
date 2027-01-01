import SwiftUI
import Testing

@testable import ActivityTracker

/// The activity forms and the dive site form in each of their sample states, and the gear and type sheets, against their references
/// (feed/activity-visibility, sites/site-creation, dev/ios-snapshot-tests). Each form is recorded tall enough for all of it. The
/// samples hold no reachable picture URL, so a saved photo is its placeholder, and outside a session the dive site's map is its sketch.
/// The alerts and sheets present over the form, so the forms' samples show the form under them; the alerts' words are
/// `ActivityFormsTextTests`', and the sheets are recorded on their own.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ActivityFormsSnapshotTests {
    nonisolated private static let editSamples = ["loading", "failed", "loaded"]
    nonisolated private static let editVariants = [
        "full", "twoChanges", "dive", "noRecording", "pastLimit", "saving", "saveFailed", "permissionsSignInAgain", "confirmDiscard",
        "confirmNarrowing",
        "confirmCoreCharts", "visibilityWaiting", "keptPublic", "cragPicker", "ticked",
        "venuePicker", "venuePickerNearby", "venuePickerDenied", "mentionList", "mentionUnseen",
        "strength", "strengthSheet", "strengthUnreadable", "swim", "swimCorrected", "swimUnreadable",
        "recordedDive", "recordedDiveCorrected",
        "figuresChanged", "figuresWrong", "figuresUnreadable", "corrected", "correctedUnreadable", "typedDive", "typedDiveTank",
    ]
    nonisolated private static let manualSamples = ["loaded", "invalid", "spacesUnsupported"]
    nonisolated private static let manualVariants = [
        "full", "imperial", "saving", "noSubSports", "tooLong", "permissionsSignInAgain", "strength",
        "mustChoose", "moreFigures", "figuresWrong", "everyFigureWrong", "climb", "poolSwim", "dive", "longPlaces",
    ]
    nonisolated private static let siteSamples = ["loading", "failed", "loaded", "invalid", "insideZone", "duplicate"]
    nonisolated private static let siteVariants = [
        "namesDive", "publishing", "limitReached", "checkFailed", "noPosition", "nameOpen", "visibilityOpen", "createSpot",
    ]

    private static let editSize = CGSize(width: 393, height: 1_900)
    /// An 11-inch iPad on its side: wide enough for the save bar and preview in a pane beside the form.
    private static let iPad = CGSize(width: 1_180, height: 1_200)
    private static let manualSize = CGSize(width: 393, height: 1_500)
    private static let siteSize = CGSize(width: 393, height: 1_000)

    @Test(arguments: editSamples + editVariants)
    func editActivity(sample: String) throws {
        let state = try #require(Samples.editActivity[sample] ?? Samples.editActivityVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state) }, size: Self.editSize, named: sample)
    }

    /// The two changes at an accessibility text size: the strips' lines and the save bar wrap.
    @Test func editActivityLargeText() throws {
        let state = try #require(Samples.editActivityVariants["twoChanges"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 2_600), named: "twoChanges-largeText")
    }

    /// At an iPad's width: the save bar tops a pane beside the form, over the activity as its audience will see it.
    @Test func editActivityIPad() throws {
        let state = try #require(Samples.editActivityVariants["twoChanges"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state) }.environment(\.horizontalSizeClass, .regular)
                .environment(\.clock, Samples.clock),
            size: Self.iPad, named: "twoChanges-iPad")
    }

    /// The list an @ in the description opens (feed/mentions, "The list in a form"): over the save bar on a phone, a few whole rows of it
    /// in the room a small one leaves above its keyboard, and over the form alone where Save has a pane of its own.
    @Test(arguments: [("phone", 393, 852), ("large", 430, 932), ("short", 375, 330), ("iPad", 1_180, 820)])
    func mentionList(name: String, width: Int, height: Int) throws {
        let state = try #require(Samples.editActivityVariants["mentionList"])
        let page = NavigationStack { EditActivityView(state: state) }.environment(\.clock, Samples.clock)
            .environment(\.horizontalSizeClass, width > 1_000 ? .regular : .compact)
        assertAppSnapshot(of: page, size: CGSize(width: width, height: height), named: name)
    }

    /// The list at an accessibility text size.
    @Test func mentionListLargeText() throws {
        let state = try #require(Samples.editActivityVariants["mentionList"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state) }.environment(\.clock, Samples.clock)
                .environment(\.dynamicTypeSize, .accessibility2), named: "mentionList")
    }

    /// Who mentioned can't see it: under the description, then under the choices of who sees it (feed/activity-visibility).
    @Test(arguments: ["title", "activity"])
    func mentionUnseen(strip: String) throws {
        let state = try #require(Samples.editActivityVariants["mentionUnseen"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state, openStrip: strip) }.environment(\.clock, Samples.clock),
            size: CGSize(width: 393, height: 1_400), named: strip)
    }

    @Test(arguments: manualSamples + manualVariants)
    func manualActivity(sample: String) throws {
        let state = try #require(Samples.manualActivity[sample] ?? Samples.manualActivityVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ManualActivityView(state: state) }, size: Self.manualSize, named: sample)
    }

    /// A climb's strips at an accessibility text size: each line wraps, and nothing overlaps.
    @Test(arguments: ["climb", "longPlaces"])
    func manualActivityLargeText(sample: String) throws {
        let state = try #require(Samples.manualActivityVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ManualActivityView(state: state) }.environment(\.dynamicTypeSize, .accessibility2),
            size: CGSize(width: 393, height: 2_600), named: "\(sample)-largeText")
    }

    /// The Crag and Venue strips opened with no track (sites/crags, sites/venues): the athlete's own places, and for one with none the
    /// search alone.
    @Test func placeStripsWithNoTrack() throws {
        let samples = Samples.manualPlaces
        for (name, field) in [("yours", samples.yourCrags), ("none", samples.noCrags)] {
            assertAppSnapshot(
                of: Form { ActivityFormCragStrip(field: field, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 600),
                named: "crag-\(name)")
        }
        assertAppSnapshot(
            of: Form { ActivityFormVenueStrip(field: samples.poolVenue, isOpen: .constant(true)) }, size: CGSize(width: 393, height: 800),
            named: "venue-yours")
    }

    /// Add's figures card and Edit's strips opened (record/manual-entry), at the usual and an accessibility text size.
    @Test(arguments: ["empty", "more", "wrong", "long"])
    func entryCard(sample: String) throws {
        let fields = try #require(Samples.entries[sample])
        let form = Form { EntryFormSection(fields: fields) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: form, size: CGSize(width: 393, height: 900), named: sample)
        assertAppSnapshot(
            of: form.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 2_000), named: "\(sample)-largeText")
    }

    @Test(arguments: ["when", "figures"])
    func entryStripOpen(strip: String) throws {
        let state = try #require(Samples.editActivityVariants["figuresChanged"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state, openStrip: strip) }.environment(\.clock, Samples.clock),
            size: Self.editSize, named: strip)
    }

    /// A recording's Figures strip opened (feed/figure-corrections): a corrected distance, gaps alone and a wrong distance.
    @Test(arguments: ["corrected", "gaps", "correctedWrong"])
    func recordingFigures(sample: String) throws {
        let fields = try #require(Samples.entries[sample])
        let form = Form { EntryFiguresStrip(fields: fields, isOpen: .constant(true)) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: form, size: CGSize(width: 393, height: 800), named: sample)
        assertAppSnapshot(
            of: form.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_800), named: "\(sample)-largeText")
    }

    /// A recording's When strip opened (feed/time-correction): as recorded, moved, by an amount, wrong, and a zone's question.
    @Test(arguments: [
        "recording", "moved", "movedByAmount", "wrongAmount", "movedFromReset", "zoneQuestion", "movedTooLate", "movableUnreadable",
    ])
    func recordingWhen(sample: String) throws {
        let fields = try #require(Samples.entries[sample])
        let form = Form { EntryWhenStrip(fields: fields, isOpen: .constant(true)) }.environment(\.clock, Samples.clock)
        assertAppSnapshot(of: form, size: CGSize(width: 393, height: 800), named: sample)
        assertAppSnapshot(
            of: form.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_800), named: "\(sample)-largeText")
    }

    @Test(arguments: siteSamples + siteVariants)
    func createDiveSite(sample: String) throws {
        let state = try #require(Samples.createDiveSite[sample] ?? Samples.createDiveSiteVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { CreateSiteView(state: state) }, size: Self.siteSize, named: sample)
    }

    /// At an iPad's width: the publish bar tops a pane beside the form.
    @Test func createDiveSiteIPad() throws {
        let state = try #require(Samples.createDiveSite["loaded"])
        assertAppSnapshot(
            of: NavigationStack { CreateSiteView(state: state) }.environment(\.horizontalSizeClass, .regular), size: Self.iPad,
            named: "site-iPad")
    }

    @Test func gearSheet() throws {
        let state = try #require(Samples.manualActivityVariants["full"])
        assertAppSnapshot(
            of: GearFieldSheet(field: state.gear), size: CGSize(width: 393, height: 500), named: "full")
    }

    /// Who sees it opened, with Show in club feeds under the categories (clubs/club-feed), which a closed strip hides.
    @Test func visibilityStripOpen() throws {
        let state = try #require(Samples.manualActivityVariants["full"])
        assertAppSnapshot(
            of: Form { ActivityFormVisibilityStrip(fields: state.visibility, isOpen: .constant(true)) },
            size: CGSize(width: 393, height: 700), named: "full")
    }

    /// The Crag strip opened in the About card (sites/crags): the crags near the track, nearest first, then None, the athlete's pick
    /// checked, and the search under them.
    @Test func cragStripOpen() throws {
        let state = try #require(Samples.editActivityVariants["cragPicker"])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state, openStrip: "crag") }.environment(\.clock, Samples.clock),
            size: Self.editSize, named: "cragPicker")
    }

    /// The Venue strip opened in the About card (sites/venues): at rest (where the track starts and the athlete's pools, Find pools near
    /// you with Use my location, None and the search), with the pools near the fix, and after a refusal.
    @Test(arguments: ["venuePicker", "venuePickerNearby", "venuePickerDenied"])
    func venueStripOpen(sample: String) throws {
        let state = try #require(Samples.editActivityVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { EditActivityView(state: state, openStrip: "venue") }.environment(\.clock, Samples.clock),
            size: Self.editSize, named: "\(sample)Open")
    }

    @Test(arguments: ["", "gravel", "zzz"])
    func typeSheet(query: String) throws {
        let state = try #require(Samples.manualActivityVariants["full"])
        assertAppSnapshot(
            of: ActivityTypeSheet(field: state.type, query: query), named: query.isEmpty ? "all" : query)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.editActivity.keys) == Set(Self.editSamples))
        // A sheet isn't drawn over its page here: `ActivityFormLengthsSnapshotTests` has the lengths'.
        #expect(Set(Samples.editActivityVariants.keys).subtracting(["swimSheet"]) == Set(Self.editVariants))
        #expect(Set(Samples.manualActivity.keys) == Set(Self.manualSamples))
        #expect(Set(Samples.manualActivityVariants.keys) == Set(Self.manualVariants))
        #expect(Set(Samples.createDiveSite.keys) == Set(Self.siteSamples))
        #expect(Set(Samples.createDiveSiteVariants.keys) == Set(Self.siteVariants))
    }
}
