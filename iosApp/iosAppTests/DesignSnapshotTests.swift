import SwiftUI
import Testing

@testable import ActivityTracker

/// Each piece of the design system against its references (ui/ios-design-system, dev/ios-snapshot-tests).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct DesignSnapshotTests {
    private let panel = CGSize(width: 393, height: 420)

    @Test func buttons() { assertAppSnapshot(of: DesignGallery.buttons, size: panel, named: "buttons") }

    @Test func notices() { assertAppSnapshot(of: DesignGallery.notices, size: CGSize(width: 393, height: 560), named: "notices") }

    @Test func noticesAtAccessibilitySize() {
        assertAppSnapshot(
            of: DesignGallery.notices.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_200),
            named: "noticesAccessibility")
    }

    @Test func openPage() { assertAppSnapshot(of: DesignGallery.openPage, size: CGSize(width: 393, height: 480), named: "openPage") }

    @Test func openPageAtAccessibilitySize() {
        assertAppSnapshot(
            of: DesignGallery.openPage.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 760),
            named: "openPageAccessibility")
    }

    @Test func segmentedChoices() {
        assertAppSnapshot(of: DesignGallery.segmentedChoices, size: CGSize(width: 393, height: 300), named: "segmentedChoices")
    }

    @Test func segmentedChoicesOnAnIPad() {
        assertAppSnapshot(of: DesignGallery.segmentedChoices, size: CGSize(width: 834, height: 300), named: "segmentedChoicesIPad")
    }

    @Test func segmentedChoicesAtAccessibilitySize() {
        assertAppSnapshot(
            of: DesignGallery.segmentedChoices.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 480),
            named: "segmentedChoicesAccessibility")
    }

    @Test func photoDescriptions() {
        assertAppSnapshot(of: DesignGallery.photoDescriptions, size: CGSize(width: 393, height: 300), named: "photoDescriptions")
    }

    @Test func photoDescriptionSheet() {
        assertAppSnapshot(
            of: DesignGallery.photoDescriptionSheet(Samples.photoDescribing), size: CGSize(width: 393, height: 560),
            named: "photoDescriptionSheet")
    }

    @Test func photoDescriptionTooLong() {
        assertAppSnapshot(
            of: DesignGallery.photoDescriptionSheet(Samples.photoDescriptionTooLong), size: CGSize(width: 393, height: 1000),
            named: "photoDescriptionTooLong")
    }

    @Test func saveBars() { assertAppSnapshot(of: DesignGallery.saveBars, size: CGSize(width: 393, height: 340), named: "saveBars") }
    @Test func publishBars() {
        assertAppSnapshot(of: DesignGallery.publishBars, size: CGSize(width: 393, height: 300), named: "publishBars")
    }

    @Test func choiceButtons() { assertAppSnapshot(of: DesignGallery.choiceButtons, size: panel, named: "choiceButtons") }

    @Test func fields() { assertAppSnapshot(of: DesignGallery.fields, size: panel, named: "fields") }

    @Test func rows() { assertAppSnapshot(of: DesignGallery.rows, size: panel, named: "rows") }

    @Test func checkRows() { assertAppSnapshot(of: DesignGallery.checkRows, size: panel, named: "checkRows") }

    @Test func formRows() { assertAppSnapshot(of: DesignGallery.formRows, size: CGSize(width: 393, height: 650), named: "formRows") }

    @Test func pageBar() { assertAppSnapshot(of: DesignGallery.pageBar, size: panel, named: "pageBar") }

    @Test func pageBarActions() { assertAppSnapshot(of: DesignGallery.pageBarActions, size: panel, named: "pageBarActions") }

    @Test func pageBarSave() { assertAppSnapshot(of: DesignGallery.pageBarSave, size: panel, named: "pageBarSave") }

    @Test func pageBarBack() { assertAppSnapshot(of: DesignGallery.pageBarBack, size: panel, named: "pageBarBack") }

    @Test func pageBarSubtitle() { assertAppSnapshot(of: DesignGallery.pageBarSubtitle, size: panel, named: "pageBarSubtitle") }

    @Test func pageBarNoBack() { assertAppSnapshot(of: DesignGallery.pageBarNoBack, size: panel, named: "pageBarNoBack") }

    @Test func images() { assertAppSnapshot(of: DesignGallery.images, size: CGSize(width: 393, height: 120), named: "images") }

    @Test func itemRows() { assertAppSnapshot(of: DesignGallery.itemRows, size: panel, named: "itemRows") }

    @Test func gearItemRows() { assertAppSnapshot(of: DesignGallery.gearItemRows, size: panel, named: "gearItemRows") }
    @Test func placeRows() { assertAppSnapshot(of: DesignGallery.placeRows, size: panel, named: "placeRows") }
    @Test func cragRows() {
        assertAppSnapshot(of: DesignGallery.cragRows, size: CGSize(width: 393, height: 260), named: "cragRows")
    }
    @Test func venueRows() {
        assertAppSnapshot(of: DesignGallery.venueRows, size: CGSize(width: 393, height: 380), named: "venueRows")
    }
    @Test func routeChips() {
        assertAppSnapshot(of: DesignGallery.routeChips, size: CGSize(width: 393, height: 300), named: "routeChips")
    }
    @Test func pyramids() { assertAppSnapshot(of: DesignGallery.pyramids, size: CGSize(width: 393, height: 560), named: "pyramids") }
    @Test func selectionCards() { assertAppSnapshot(of: DesignGallery.selectionCards, size: panel, named: "selectionCards") }
    @Test func personRows() {
        assertAppSnapshot(of: DesignGallery.personRows, size: CGSize(width: 393, height: 560), named: "personRows")
    }

    @Test func personRowsAtAccessibilitySize() {
        assertAppSnapshot(
            of: DesignGallery.personRows.environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_100),
            named: "personRowsAccessibility")
    }

    @Test func menuChips() {
        assertAppSnapshot(of: DesignGallery.menuChips, size: CGSize(width: 393, height: 160), named: "menuChips")
    }

    @Test func chipPieces() {
        assertAppSnapshot(of: DesignGallery.chipPieces, size: CGSize(width: 393, height: 160), named: "chipPieces")
    }

    @Test func rowPieces() {
        assertAppSnapshot(of: DesignGallery.rowPieces, size: CGSize(width: 393, height: 420), named: "rowPieces")
    }

    @Test func insetTiles() { assertAppSnapshot(of: DesignGallery.insetTiles, size: CGSize(width: 393, height: 300), named: "insetTiles") }

    @Test func selectionMarks() {
        assertAppSnapshot(of: DesignGallery.selectionMarks, size: CGSize(width: 393, height: 200), named: "selectionMarks")
    }

    @Test func gpsStatus() { assertAppSnapshot(of: DesignGallery.gpsStatus, size: CGSize(width: 393, height: 360), named: "gpsStatus") }
    @Test func heartStatus() {
        assertAppSnapshot(of: DesignGallery.heartStatus, size: CGSize(width: 393, height: 360), named: "heartStatus")
    }

    @Test func activityForm() {
        assertAppSnapshot(of: DesignGallery.activityForm, size: CGSize(width: 393, height: 720), named: "activityForm")
    }

    @Test func choices() { assertAppSnapshot(of: DesignGallery.choices, size: CGSize(width: 393, height: 560), named: "choices") }

    @Test func choicesAtAccessibilitySize() {
        assertAppSnapshot(
            of: DesignGallery.choices.dynamicTypeSize(.accessibility2), size: CGSize(width: 393, height: 1100), named: "choicesLarge")
    }

    @Test func formSections() { assertAppSnapshot(of: DesignGallery.formSections, size: panel, named: "formSections") }

    @Test(arguments: DesignGallery.pagedNames)
    func pagedList(state: String) {
        assertAppSnapshot(of: DesignGallery.paged(state), size: panel, named: state)
    }

    @Test(arguments: DesignGallery.pagedWithRowsNames)
    func pagedListWithRows(state: String) {
        assertAppSnapshot(of: DesignGallery.pagedWithRows(state), size: panel, named: state)
    }

    @Test func progress() {
        assertAppSnapshot(of: DesignGallery.progress, size: CGSize(width: 393, height: 120), named: "progress")
    }

    @Test func placeSigns() {
        assertAppSnapshot(of: DesignGallery.placeSigns, size: CGSize(width: 393, height: 620), named: "placeSigns")
    }

    @Test func trackSigns() {
        assertAppSnapshot(of: DesignGallery.trackSigns, size: CGSize(width: 393, height: 620), named: "trackSigns")
    }

    /// A page's name in its bar only once its headline has scrolled away (ui/card-pages).
    @Test(arguments: [false, true]) func headlinePage(scrolled: Bool) {
        assertAppSnapshot(
            of: DesignGallery.headlinePage(scrolled: scrolled), size: CGSize(width: 393, height: 600),
            named: scrolled ? "headlinePageScrolled" : "headlinePage")
    }

    @Test func ratings() { assertAppSnapshot(of: DesignGallery.ratings, size: CGSize(width: 393, height: 220), named: "ratings") }
    @Test func charts() { assertAppSnapshot(of: DesignGallery.charts, size: CGSize(width: 393, height: 860), named: "charts") }
    @Test func goalCharts() {
        assertAppSnapshot(of: DesignGallery.goalCharts, size: CGSize(width: 393, height: 520), named: "goalCharts")
    }
    @Test func breakCharts() {
        assertAppSnapshot(of: DesignGallery.breakCharts, size: CGSize(width: 393, height: 680), named: "breakCharts")
    }
    @Test func stepCharts() {
        assertAppSnapshot(of: DesignGallery.stepCharts, size: CGSize(width: 393, height: 520), named: "stepCharts")
    }

    @Test func strips() { assertAppSnapshot(of: DesignGallery.strips, size: CGSize(width: 393, height: 520), named: "strips") }

    /// At a large size a mark that no longer fits beside its title goes under it, so no word breaks.
    @Test func stripsLarge() {
        assertAppSnapshot(
            of: DesignGallery.strips.dynamicTypeSize(.accessibility5), size: CGSize(width: 393, height: 1_700), named: "stripsLarge")
    }

    @Test func stats() { assertAppSnapshot(of: DesignGallery.stats, size: CGSize(width: 393, height: 220), named: "stats") }

    @Test func marks() { assertAppSnapshot(of: DesignGallery.marks, size: panel, named: "marks") }

    @Test func zoneBar() { assertAppSnapshot(of: DesignGallery.zoneBar, size: CGSize(width: 393, height: 60), named: "zoneBar") }

    @Test func icons() { assertAppSnapshot(of: DesignGallery.icons, size: panel, named: "icons") }

    @Test func clubRows() { assertAppSnapshot(of: DesignGallery.clubRows, size: panel, named: "clubRows") }

    @Test func clubMosaics() { assertAppSnapshot(of: DesignGallery.clubMosaics, size: panel, named: "clubMosaics") }

    @Test func photos() { assertAppSnapshot(of: DesignGallery.photos, size: panel, named: "photos") }

    @Test func likes() { assertAppSnapshot(of: DesignGallery.likes, size: CGSize(width: 393, height: 120), named: "likes") }

    @Test func messages() { assertAppSnapshot(of: DesignGallery.messages, size: panel, named: "messages") }

    @Test func emptyMessages() { assertAppSnapshot(of: DesignGallery.emptyMessages, size: panel, named: "emptyMessages") }

    @Test func shellAdd() { assertAppSnapshot(of: DesignGallery.shellAdd, size: CGSize(width: 393, height: 220), named: "shellAdd") }

    @Test(arguments: ["full", "folded", "oneRun", "bestDay"])
    func yourWeek(sample: String) {
        assertAppSnapshot(of: DesignGallery.yourWeek(sample), size: CGSize(width: 393, height: 260), named: "yourWeek-\(sample)")
    }

    @Test(arguments: [(true, true), (true, false), (false, true)])
    func youTab(photo: Bool, selected: Bool) {
        assertAppSnapshot(
            of: DesignGallery.youTab(photo: photo, selected: selected), size: CGSize(width: 393, height: 200),
            named: "youTab-\(photo ? "photo" : "icon")-\(selected ? "selected" : "unselected")")
    }

    /// From 560 points the figures sit beside the bars, as on an iPad.
    @Test func yourWeekWide() {
        assertAppSnapshot(of: DesignGallery.yourWeek("full"), size: CGSize(width: 744, height: 200), named: "yourWeek-wide")
    }

    @Test(arguments: DesignGallery.contentNames)
    func loadedContent(state: String) {
        assertAppSnapshot(of: DesignGallery.content(state), size: panel, named: state)
    }
}
