import Testing

@testable import ActivityTracker

/// What the segment page and an effort row say (segments/segment-efforts, segments/segment-elevation, dev/shared-display-text). The
/// rules are Kotlin's, with their own tests; these hold that Swift reads each on the shared samples, typed, and the catalog words each
/// as the shared page does.
@MainActor
struct SegmentTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    @Test func aSegmentWithElevationReadsItsLines() throws {
        let state = try #require(Samples.segment["elevation"])
        let segment = try #require(state.segment)
        let texts = SegmentPageTexts.shared
        let figures = state.figures(units: .Metric).map { "\(read($0.value) ?? "") \(read($0.label) ?? "")" }
        #expect(figures == ["1.60 km Distance", "84 m Gain", "4.5% Avg grade", "12% Max grade"])
        #expect(read(state.figures(units: .Metric)[1].detail) == "12 m loss")
        #expect(read(state.figures(units: .Imperial)[1].value) == "276 ft")
        let profile = try #require(state.profile)
        #expect(read(texts.extremes(profile: profile, units: .Metric)) == "1,504 m high · 1,420 m low")
        #expect(read(texts.heading(segment: segment)) == "Ride")
        #expect(state.chart(units: .Metric) != nil)
        #expect(state.routeMap != nil)
        #expect(state.offersLeaderboard)
    }

    @Test func theOsmSegmentReadsItsBoardsTrailAndGroups() throws {
        let state = try #require(Samples.segmentVariants["openStreetMap"])
        let texts = SegmentPageTexts.shared
        let board = try #require(state.leaderboard)
        #expect(read(texts.leaderboardYours(entry: try #require(board.viewer))) == "You: 5:12 · #3")
        #expect(state.showsBoards)
        #expect(state.shownTrails.map(\.name) == ["Notch Road"])
        #expect(state.trailGroups().map { read($0.title) } == ["Difficulty", "Surface & width", "Access & season"])
    }

    @Test func aRideSegmentReadsItsTrailDetails() throws {
        let state = try #require(Samples.segment["trail"])
        let rows = state.trailDetails()
        let read = rows.map { "\(AppStrings.string($0.label)): \(AppStrings.string($0.value))" }
        #expect(read.contains("Surface: 70% paved · 30% gravel · Rough"))
        #expect(read.contains("MTB: Intermediate: roots, rocks and small steps"))
        #expect(read.contains("Width: Singletrack"))
        #expect(read.contains("Dogs: Dogs on leash"))
        #expect(read.contains("Season: Open Jun 15 – Oct 15"))
        #expect(!read.contains { $0.hasPrefix("Hiking:") })
        #expect(rows.last?.link == "https://kingdomtrails.org")
        #expect(TrailLink.url("javascript:alert(1)") == nil)
        #expect(TrailLink.url("https://kingdomtrails.org") != nil)
    }

    @Test func aLoneOneWaySegmentReadsUphillOnly() throws {
        let group = try #require(Samples.segmentVariants["oneWay"]?.group)
        #expect(group.offered && group.oneWay && !group.showsSports)
        #expect(read(GroupSwitcherTexts.shared.oneWay(direction: try #require(group.directions.first))) == "Uphill only")
    }

    @Test func aClimbingGroupReadsUphillAndDownhill() throws {
        let group = try #require(Samples.segmentVariants["groupByClimb"]?.group)
        #expect(Set(group.directions.map { read(GroupSwitcherTexts.shared.direction(direction: $0)) }) == ["Uphill", "Downhill"])
    }

    @Test func aLiftHasNoBoardsAndCountsRides() throws {
        let state = try #require(Samples.segment["lift"])
        let segment = try #require(state.segment)
        #expect(state.isLift)
        #expect(!state.offersLeaderboard)
        #expect(read(SegmentPageTexts.shared.efforts(lift: true)) == "Your rides")
        #expect(SegmentTexts.shared.kindIcon(sport: segment.record.sport, kind: segment.record.kind) == "ski_lift")
    }

    @Test func aSnowmobileSegmentListsRidesThatArentRanked() throws {
        let state = try #require(Samples.segmentVariants["snowmobile"])
        #expect(!state.showsBoards && state.showsEfforts)
        #expect(read(state.effortsHeading) == "Your rides")
        #expect(read(state.unrankedNote(units: .Metric)) == "Snowmobile rides aren't ranked.")
        let none = try #require(Samples.segmentVariants["snowmobileNoRides"])
        #expect(!none.saysNoEfforts)
    }

    @Test func aSledRunHasNoBoardsOrEfforts() throws {
        let state = try #require(Samples.segmentVariants["sled"])
        #expect(!state.showsBoards && !state.showsEfforts)
        #expect(state.unrankedNote(units: .Metric) == nil)
    }

    @Test func aShortRunningTrackReadsItsSignAndSessions() throws {
        let state = try #require(Samples.segmentVariants["runningTrack"])
        let sign = try #require(state.sign(units: .Metric))
        #expect(sign.look == .Tartan && sign.showsLaneLines && !sign.showsKerb && sign.showsLap)
        #expect(read(sign.kicker) == "Running track · Run")
        let lap = try #require(sign.lap)
        #expect([read(lap.value), read(lap.unit)] == ["400", "m"])
        #expect(!state.showsBoards)
        #expect(read(state.effortsHeading) == "Your sessions")
        let effort = try #require(state.efforts.elements(as: EffortView.self).first)
        #expect(EffortTexts.shared.time(effort: effort) == "38:20")
        #expect(read(TrackTexts.shared.valueLabel(effort: effort)) == "on track")
        #expect(read(EffortTexts.shared.track(effort: effort)) == "24 laps")
    }

    @Test func aRankedCycleCircuitReadsItsBestLaps() throws {
        let state = try #require(Samples.segmentVariants["cycleCircuit"])
        #expect(read(state.leaderboardTitle) == "Best laps")
        #expect(state.showsBoards)
        #expect(state.unrankedNote(units: .Metric) == nil)
        let effort = try #require(state.efforts.elements(as: EffortView.self).first)
        #expect(EffortTexts.shared.time(effort: effort) == "5:09.9")
        #expect(read(TrackTexts.shared.valueLabel(effort: effort)) == "best lap")
        #expect(read(EffortTexts.shared.track(effort: effort)) == "10 laps · 54:00 on track")
    }

    @Test func aShortVelodromeListsSessionsThatArentRanked() throws {
        let state = try #require(Samples.segmentVariants["velodrome"])
        #expect(try #require(state.sign(units: .Metric)).look == .Kerb)
        #expect(!state.showsBoards)
        #expect(read(state.effortsHeading) == "Your sessions")
        #expect(
            read(state.unrankedNote(units: .Metric)) == "Laps on tracks under 800 m aren't ranked: GPS can't time them fairly.")
        #expect(
            read(state.unrankedNote(units: .Imperial)) == "Laps on tracks under 0.5 mi aren't ranked: GPS can't time them fairly.")
        let effort = try #require(state.efforts.elements(as: EffortView.self).first)
        #expect(EffortTexts.shared.time(effort: effort) == "51:02")
        #expect(read(TrackTexts.shared.valueLabel(effort: effort)) == "on track")
        #expect(read(EffortTexts.shared.track(effort: effort)) == "96 laps")
    }

    @Test func aKartCircuitSaysItsLapsArentRanked() throws {
        let state = try #require(Samples.segmentVariants["kartCircuit"])
        let sign = try #require(state.sign(units: .Metric))
        #expect(sign.showsKerb && read(sign.kicker) == "Circuit · Motor")
        #expect(read(state.unrankedNote(units: .Metric)) == "Circuit laps aren't ranked.")
        #expect(state.endsUnranked)
    }

    @Test func aBoardOfBestLapsReadsToTheTenth() throws {
        let state = try #require(Samples.segmentLeaderboardVariants["bestLaps"])
        let entries = state.entries.items.compactMap { $0 as? LeaderboardEntry }
        let first = try #require(entries.first)
        #expect(state.bestLaps)
        #expect(read(state.title) == "Best laps")
        #expect(read(SegmentBoardTexts.shared.time(entry: first)) == "5:01.8")
        #expect(read(state.day(entry: first))?.hasSuffix("· 12 laps") == true)
        #expect(read(state.gap) == "8.1 s behind 1st")
        #expect(LapTimeFormat.shared.format(millis: 3_723_456) == "1:02:03.4")
    }

    @Test func aTrackDayListsItsTracks() throws {
        let state = try #require(Samples.activityDetailMosaics["trackDay"])
        let page = try #require(state.content.data as? ActivityDetailPage)
        let tracks = page.tracks.elements(as: TrackSession.self)
        #expect(tracks.map(\.name) == ["Riverside Cycle Circuit", "Valley Velodrome", "Ridgeline Pump Track"])
        #expect(tracks.map(\.look) == [.Kerb, .Kerb, .Trail])
        #expect(read(tracks[0].line) == "Cycle circuit · 10 laps · 54:00 on track")
        #expect(tracks[0].value == "5:09.9" && read(tracks[0].valueLabel) == "best lap")
        #expect(tracks[0].marks.elements(as: EffortMark.self).map { read($0.text) } == ["PR", "1.4 s faster", "4th overall"])
        #expect(read(tracks[1].line) == "Velodrome · 48 laps" && read(tracks[1].valueLabel) == "on track")
        #expect(read(tracks[2].valueLabel) == "on track")
        #expect(read(ActivityPageTexts.shared.tracksHeading) == "Tracks")
    }

    @Test func aSnowshoeRoutesKickerAndRowSaySo() throws {
        let state = try #require(Samples.path["snowshoe"])
        let sign = try #require(state.sign(units: UnitSystem.Metric))
        #expect(read(sign.kicker) == "Trail · Hike · Snowshoe route")
    }

    @Test func aWinterOnlyRowEndsWithTheSnowflake() throws {
        let state = try #require(Samples.explore["winterValley"])
        let places = state.areaPlaces.map { $0.place }
        let ends = places.map { ExploreTexts.shared.lineEnd(place: $0) }
        #expect(ends.map { $0?.sfSymbol } == ["snowflake", nil, "snowflake"])
        #expect(read(ends.first??.text) == "Winter only")
    }

    @Test func anOsmSegmentCreditsItsDataAndItsMayor() throws {
        let state = try #require(Samples.segmentVariants["openStreetMap"])
        let credit = try #require(state.credit)
        let texts = SegmentPageTexts.shared
        let lines = SegmentCreditTexts.shared.lines(credit: credit)
        #expect(lines.first?.url == PlaceTexts.shared.OSM_COPYRIGHT_URL)
        #expect(lines.map { read($0.text) } == ["© OpenStreetMap contributors", "Data licence: ODbL-1.0"])
        let mayor = try #require(state.mayor)
        #expect(read(texts.mayorValue(entry: try #require(mayor.leader))) == "14 efforts")
        #expect(read(texts.mayorYours(entry: try #require(mayor.viewer))) == "You: 3 efforts")
        #expect(read(texts.star(starred: true)) == "Unstar segment")
    }

    @Test func aDuplicateFromAnAgencySaysWhatItIs() throws {
        let state = try #require(Samples.segmentVariants["duplicate"])
        let segment = try #require(state.segment)
        #expect(
            SegmentCreditTexts.shared.lines(credit: try #require(state.credit)).map { read($0.text) }.first
                == "From US Forest Service trail data")
        #expect(read(PlaceTexts.shared.status(status: segment.status)) == "Duplicate")
        #expect(SegmentPageTexts.shared.offersOriginal(segment: segment))
    }

    @Test func effortRowsReadTheirRankPrAndReasons() throws {
        let efforts = try #require(Samples.segmentVariants["openStreetMap"]).efforts.elements(as: EffortView.self)
        let texts = EffortTexts.shared
        #expect(read(texts.rank(effort: efforts[0])) == "3rd")
        let marks = efforts.map { texts.marksOnSegment(effort: $0).elements(as: EffortMark.self) }
        #expect(marks[0].map { read($0.text) } == ["Best", "3rd overall"] && marks[0].map(\.kind) == [.Solid, .Podium])
        #expect(marks[1].map { read($0.text) } == ["PR"] && marks[1].map(\.kind) == [.Quiet])
        #expect(marks[2].isEmpty)
        #expect(texts.time(effort: efforts[0]) == "5:12")
        #expect(read(texts.notRanked(effort: efforts[1])) == "Not on leaderboards: this activity is excluded")
        #expect(read(texts.eBike(effort: efforts[2])) == "E-bike")
        #expect(texts.time(effort: efforts[2]) == "1:02:05")
        #expect(read(texts.date(effort: efforts[0])) == "May 31, 2026")
    }

    @Test func anActivitysEffortsReadTheirMarks() throws {
        let state = try #require(Samples.activityDetailVariants["segments"])
        let page = try #require(state.content.data as? ActivityDetailPage)
        let groups = page.segments.elements(as: SegmentEffortGroup.self)
        let rows = groups.flatMap { $0.rows.elements(as: SegmentEffortRow.self) }
        let marks = rows.map { EffortTexts.shared.marks(effort: $0.effort).elements(as: EffortMark.self) }
        #expect(marks[0].map { read($0.text) } == ["PR", "12 s faster", "2nd overall"])
        #expect(marks[0].map { read($0.spoken) } == ["Personal record", "12 seconds faster", "2nd overall"])
        #expect(marks[1].map { read($0.text) } == ["PR", "1:05 faster", "7th overall"])
        #expect(read(ActivityPageTexts.shared.segmentsSummary(groups: groups)) == "3 PRs, 2 first times")
    }

    @Test func anOfficialClosureReadsWhoClosedItAndSince() throws {
        let state = try #require(Samples.segment["conditionsOfficialClosed"])
        let band = try #require(state.reports.card?.official)
        #expect(band.closed)
        #expect(read(band.title) == "Closed by Draper City")
        #expect(read(band.detail)?.hasPrefix("Since ") == true)
        #expect(read(band.detail)?.contains("Checked ") == true)
        let open = try #require(Samples.segment["conditionsOfficialOpen"]?.reports.card?.official)
        #expect(read(open.title) == "Open per Draper City")
        #expect(read(open.detail)?.hasPrefix("Checked ") == true)
    }

    @Test func anOfficiallyClosedTrailRowSaysWhoClosedIt() throws {
        let state = try #require(Samples.path["officialClosed"])
        let card = try #require(state.conditions)
        let row = try #require(card.shownSegments.first)
        #expect(read(row.officialClosed) == "Closed by Draper City")
        #expect(read(card.closedLine(uri: row.uri)) == "Closed by Draper City")
        #expect(read(card.official?.title) == "Closed by Draper City")
    }

    @Test func aStretchFromAnotherSourceIsCreditedAfterThePathsOwn() throws {
        let state = try #require(Samples.path["agencyStretch"])
        let lines = state.credits.map { credit in
            SegmentCreditTexts.shared.lines(credit: credit).map { AppStrings.string($0.text) }.joined(separator: " ")
        }
        #expect(lines.count == 2)
        #expect(lines.first?.contains("OpenStreetMap") == true)
        #expect(lines.last?.contains("Draper City GIS Division") == true)
    }
}
