import Testing

@testable import ActivityTracker

/// What Starred segments and the three boards say and offer natively, as Kotlin chooses it for both UIs (segments/segment-favorites,
/// segments/segment-leaderboards, segments/segment-mayors, sites/site-regulars, dev/shared-display-text), on the shared samples.
@MainActor
struct SegmentListsTextTests {
    private func read(_ text: any AppText) -> String { AppStrings.string(text) }

    private func labels(_ choice: BoardChoice) -> [String] { choice.options.elements(as: BoardOption.self).map { read($0.label) } }

    @Test func aStarReadsItsLengthAndTypeAndOpensWhileItsSegmentIsThere() throws {
        let state = try #require(Samples.starredSegmentsVariants["unavailable"])
        let stars = state.segments.items.compactMap { $0 as? StarredSegment }
        #expect(stars.count == 3)
        let ridge = try #require(stars[0].segment)
        #expect(read(StarredSegmentsTexts.shared.unstar(segment: ridge)) == "Unstar Ridge Trail")
        #expect(read(StarredSegmentsTexts.shared.unstar(segment: stars[1].segment)) == "Unstar segment")
        #expect(PlaceNameTexts.shared.currentName(segment: ridge) == "Ridge Trail")
        #expect(read(StarredSegmentsTexts.shared.summary(segment: ridge, units: .Metric)) == "1.00 km · Ride")
        let lift = try #require(stars[2].segment)
        #expect(read(StarredSegmentsTexts.shared.summary(segment: lift, units: .Metric)).hasSuffix(" · Ski lift"))
        #expect(state.canOpen(starred: stars[0]))
        #expect(!state.canOpen(starred: stars[1]))
        #expect(state.isRemoving(starred: stars[1]))
        #expect(!state.isRemoving(starred: stars[0]))
        #expect(state.showsEmpty)
        #expect(state.signInError == nil)
    }

    @Test func aStarReadsTheAthletesOwnBestWhereEffortsAreRanked() throws {
        func bests(_ sample: String) throws -> [String] {
            let state = try #require(Samples.starredSegmentsVariants[sample])
            return state.segments.items.compactMap { ($0 as? StarredSegment)?.segment }.map { segment in
                [StarredSegmentsTexts.shared.best(segment: segment), StarredSegmentsTexts.shared.bestLabel(segment: segment)]
                    .compactMap { $0.map(read) }.joined(separator: " ")
            }
        }
        #expect(try bests("bests") == ["No time yet", "56.2 Your best lap", "", "19:47 Your best", "3:21 Your best"])
        #expect(try bests("unavailable").last?.isEmpty == true, "a ski lift")
    }

    @Test func aSessionThatMustSignInAgainSaysSo() throws {
        let state = try #require(Samples.starredSegmentsVariants["needsSignIn"])
        let error = try #require(state.signInError)
        #expect(read(ErrorTexts.shared.of(error: error)).contains("Sign in again"))
        #expect(!state.showsEmpty)
        let failed = try #require(Samples.starredSegmentsVariants["unstarFailed"]?.actionError)
        #expect(!read(ErrorTexts.shared.of(error: failed)).isEmpty)
    }

    @Test func aPinnedViewerReadsTheirGapToFirstAndTheirOwnRowIsMarked() throws {
        let board = try #require(Samples.segmentLeaderboardVariants["filtered"])
        #expect(read(try #require(board.gap)) == "2:52 behind 1st")
        let mayors = try #require(Samples.segmentMayorsVariants["filtered"])
        #expect(read(try #require(mayors.gap)) == "1,204 more efforts to be Mayor")
        let own = try #require(Samples.segmentLeaderboardVariants["ownRow"])
        let entries = own.entries.items.compactMap { $0 as? LeaderboardEntry }
        #expect(own.isOwn(entry: entries[1]))
        #expect(!own.isOwn(entry: entries[0]))
        #expect(own.gap == nil)
    }

    @Test func theLeaderboardOffersItsChoices() throws {
        let state = try #require(Samples.segmentLeaderboard["loaded"])
        #expect(
            labels(state.filters.periodChoice) == [
                "Today", "This week", "Last week", "This month", "Last month", "Last 90 days", "This year", "Last year", "All time",
            ])
        #expect(!state.filters.periodChoice.narrows)
        #expect(labels(state.filters.scopeChoice) == ["Everyone", "Following"])
        #expect(state.filters.typeChoice == nil)
        #expect(read(state.filters.ageGroupChoice.label) == "All ages")
        #expect(!state.filters.ageGroupChoice.narrows)
        #expect(read(state.filters.genderChoice.label) == "All genders")
    }

    @Test func aFilteredLeaderboardMarksItsBracketsInTheViewersUnits() throws {
        let state = try #require(Samples.segmentLeaderboardVariants["filtered"])
        let type = try #require(state.filters.typeChoice)
        #expect(type.offersMenu)
        #expect(labels(type) == ["Ride", "E-bike"])
        #expect(read(type.label) == "Ride")
        #expect(read(state.filters.ageGroupChoice.label) == "45–54")
        #expect(state.filters.ageGroupChoice.narrows)
        #expect(read(state.filters.weightClassChoice(units: .Metric).label) == "55–64 kg")
        let pounds = state.filters.weightClassChoice(units: .Imperial)
        #expect(read(pounds.label) == "121–142 lb")
        #expect(labels(pounds)[1] == "Under 121 lb")
        #expect(state.viewerEntry?.rank == 140)
    }

    @Test func leaderboardEntriesReadTheirRankDayAndTime() throws {
        let state = try #require(Samples.segmentLeaderboardVariants["filtered"])
        let entries = state.entries.items.compactMap { $0 as? LeaderboardEntry }
        #expect(entries.map { read(RankBoardTexts.shared.rank(rank: $0.rank)) } == ["1", "2", "3", "4"])
        #expect(entries.map { state.accents(entry: $0) } == [true, true, true, false])
        #expect(entries.map { StatText.shared.duration(seconds: $0.effort.elapsed) } == ["3:50", "4:22", "4:31", "1:02:05"])
        #expect(read(SegmentBoardTexts.shared.effortDay(entry: entries[0])) == "May 31, 2026")
    }

    @Test func aMayorsBoardReadsItsWindowTypeAndCounts() throws {
        let state = try #require(Samples.segmentMayorsVariants["filtered"])
        #expect(read(state.filters.periodChoice.label) == "This week")
        #expect(labels(state.filters.periodChoice).count == 9)
        #expect(labels(try #require(state.filters.typeChoice)) == ["Hike", "Walk"])
        let entries = state.entries.items.compactMap { $0 as? MayorEntry }
        #expect(entries.map { state.accents(entry: $0) } == [true, false])
        #expect(read(SegmentBoardTexts.shared.efforts(entry: entries[0])) == "1,204 efforts")
        #expect(read(SegmentBoardTexts.shared.efforts(entry: entries[1])) == "9 efforts")
        #expect(entries.map { state.crowned(entry: $0) } == [true, false])
        #expect(read(SegmentBoardTexts.shared.reached(entry: entries[0])) == "Mayor · Reached May 20, 2026")
        #expect(read(SegmentBoardTexts.shared.reached(entry: entries[1])).hasPrefix("Reached "))
        let own = try #require(state.viewerEntry)
        #expect(read(SegmentBoardTexts.shared.efforts(entry: own)) == "1 effort")
    }

    @Test func aRegularsBoardReadsItsWindowAndDives() throws {
        let state = try #require(Samples.diveSiteRegularsVariants["lastYear"])
        #expect(labels(state.periodChoice) == ["All time", "This year", "Last year"])
        #expect(read(state.periodChoice.label) == "Last year")
        let entries = state.entries.items.compactMap { $0 as? SiteRegularEntry }
        #expect(entries.map { read(SiteRegularsTexts.shared.visits(entry: $0)) } == ["31 dives", "17 dives"])
        #expect(entries.map { state.accents(entry: $0) } == [true, false])
        #expect(read(SiteRegularsTexts.shared.reached(entry: entries[0])) == "Reached May 20, 2026")
        #expect(state.viewerEntry?.rank == 12)
    }
}
