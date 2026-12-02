import Testing

@testable import ActivityTracker

/// What the Search tab and the choice after leaving on another device say, read from Swift over every sample (segments/segment-browse,
/// auth/leaving, dev/shared-display-text, dev/ios-swift-interop).
@MainActor
struct SearchTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    @Test func everySearchSampleReads() {
        for state in Samples.athleteSearch.values.map({ $0 }) + Samples.athleteSearchVariants.values.map({ $0 }) {
            _ = read(AthleteSearchTexts.shared.title(mode: state.mode))
            _ = read(AthleteSearchTexts.shared.prompt(state: state))
            _ = read(AthleteSearchTexts.shared.empty(state: state))
            _ = state.results.items.compactMap { $0 as? ProfileViewBasic }.map { AppPackage.getShownName($0) }
        }
    }

    @Test func theModesAndTheirTitles() throws {
        #expect(SearchMode.allCases.map { read(AthleteSearchTexts.shared.mode(mode: $0)) } == ["Athletes", "Trails & roads", "Dive sites"])
        #expect(read(AthleteSearchTexts.shared.title(mode: .Athletes)) == "Find athletes")
        #expect(read(AthleteSearchTexts.shared.title(mode: .Segments)) == "Search")
        #expect(read(AthleteSearchTexts.shared.title(mode: .DiveSites)) == "Search")
        #expect(try #require(Samples.athleteSearchVariants["segments"]).mode == .Segments)
    }

    @Test func aBlankQueryPromptsAndNoMatchSaysSo() throws {
        let blank = try #require(Samples.athleteSearchVariants["blank"])
        #expect(read(AthleteSearchTexts.shared.prompt(state: blank)) == "Find athletes who use this app by name, @handle or DID.")
        #expect(read(AthleteSearchTexts.shared.empty(state: blank)) == nil)
        let none = try #require(Samples.athleteSearchVariants["noMatch"])
        #expect(read(AthleteSearchTexts.shared.prompt(state: none)) == nil)
        #expect(read(AthleteSearchTexts.shared.empty(state: none)) == "No athletes match “zzz”.")
    }

    @Test func recentSearchesReplaceThePromptBeforeTyping() throws {
        let recent = try #require(Samples.athleteSearchVariants["recent"])
        #expect(recent.showsRecent)
        #expect(read(AthleteSearchTexts.shared.prompt(state: recent)) == nil)
        let accounts = recent.recent.elements(as: ProfileViewBasic.self)
        #expect(accounts.map { AppPackage.getShownName($0) } == ["Bob", "Fay"])
        #expect(accounts.allSatisfy { $0.latestActivity == nil })
        #expect(read(AthleteSearchTexts.shared.recent) == "Recent")
        #expect(read(AthleteSearchTexts.shared.clearRecent) == "Clear")
        #expect(read(AthleteSearchTexts.shared.removeRecent(account: accounts[0])) == "Remove Bob from recent searches")
    }

    @Test func resultsAreSectionedWithCountsAndRowsFollow() throws {
        let state = try #require(Samples.athleteSearch["end"])
        let groups = state.sections.elements(as: PeopleGroup.self)
        #expect(groups.map { read($0.title) } == ["You follow (2)", "Others (3)"])
        let followed = groups[0].accounts.elements(as: ProfileViewBasic.self)
        #expect(followed.map { AppPackage.getShownName($0) } == ["Bob", "Dave"])
        #expect(followed.map { state.follows.follow(account: $0) } == [.Following, .Following])
        let others = groups[1].accounts.elements(as: ProfileViewBasic.self)
        #expect(others.map { state.follows.follow(account: $0) } == [.Follow, .Follow, .Requested])
        let labels = others.compactMap { state.follows.follow(account: $0) }.map { read(PeopleTexts.shared.follow(follow: $0)) }
        #expect(labels == ["Follow", "Follow", "Requested"])
        let clock = Samples.clock
        let bobLine = read(PeopleTexts.shared.latestActivity(account: followed[0], now: clock.now, units: .Metric))
        #expect(bobLine == "Ride\u{00A0}· 2 days ago\u{00A0}· 42\u{00A0}km")
        // Carol's start isn't served: her line has no "ago".
        #expect(read(PeopleTexts.shared.latestActivity(account: others[1], now: clock.now, units: .Metric)) == "Run\u{00A0}· 10\u{00A0}km")
        #expect(read(PeopleTexts.shared.badge(account: followed[0], viewer: state.follows.viewer)) == "Mutual")
    }

    @Test func everyLeftElsewhereSampleReads() throws {
        for state in Samples.leftElsewhere.values {
            #expect(read(LeftElsewhereTexts.shared.intro(state: state))?.contains("bob.test") == true)
        }
        let everything = try #require(Samples.leftElsewhere["everything"])
        #expect(
            LeftElsewhereTexts.shared.lines(state: everything).map { read($0) } == [
                "12 changes are pending.", "An import is still saving.", "A data export hasn't been saved.",
                "A recording is in progress.",
            ])
        #expect(
            LeftElsewhereTexts.shared.lines(state: try #require(Samples.leftElsewhere["loaded"])).map { read($0) } == [
                "1 change is pending."
            ])
    }
}
