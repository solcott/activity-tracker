import Testing

@testable import ActivityTracker

/// What a whitewater section's page, a river segment's page and browse say (segments/whitewater-sections, dev/shared-display-text). The
/// rules are Kotlin's (`RiverTexts`), with their own tests; these hold that Swift reads each on the shared samples, typed, and that the
/// catalog words each as the shared page does.
@MainActor
struct WhitewaterTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    @Test func aSectionsSignSaysItsClassAndFigures() throws {
        let state = try #require(Samples.path["section"])
        let sign = try #require(state.sign(units: UnitSystem.Imperial))
        #expect(sign.look == .River && sign.showsRiverTile && sign.showsCurrentLines)
        #expect(read(sign.kicker) == "Whitewater · Paddle")
        let tile = try #require(sign.riverClass)
        #expect(tile.value == "III" && tile.hardest == "(IV)")
        #expect(read(tile.spoken) == "Class III, hardest rapid IV")
        let figures = sign.shownFigures.map { "\(read($0.value) ?? "") \(read($0.label) ?? "")" }
        #expect(figures == ["17.1 mi Length", "9 ft/mi Gradient", "11 Rapids"])
    }

    @Test func aRunnableSectionsFlowReadsItsWordFigureAndGauge() throws {
        let state = try #require(Samples.path["section"])
        let flow = try #require(state.flow(now: Samples.clock.now, units: .Imperial))
        #expect(read(flow.word) == "Runnable" && read(flow.figure) == "4,860 cfs" && read(flow.trend) == "Rising")
        let bar = try #require(flow.bar)
        #expect(read(bar.low) == "Low" && read(bar.range) == "1,500 – 12,000 cfs" && read(bar.high) == "High")
        #expect(read(flow.line) == "USGS gauge · Colorado River near CO-UT state line\u{00A0}·\u{00A0}25\u{00A0}min\u{00A0}ago")
        #expect(flow.gaugeUrl == "https://waterdata.usgs.gov/monitoring-location/USGS-09163500/")
        #expect(state.showsConditions)
    }

    @Test func aStaleOrGaugelessSectionSaysSo() throws {
        let stale = try #require(Samples.path["sectionStale"]?.flow(now: Samples.clock.now, units: .Imperial))
        #expect(stale.stale && stale.word == nil && stale.bar == nil)
        #expect(read(stale.line)?.hasPrefix("Last reading\u{00A0}7\u{00A0}hours\u{00A0}ago") == true)
        let none = try #require(Samples.path["sectionNoGauge"]?.flow(now: Samples.clock.now, units: .Imperial))
        #expect(none.figure == nil && none.gaugeUrl == nil && read(none.line) == "No flow gauge for this section.")
    }

    @Test func theRapidsCardLeadsWithNumeralsAndOffersNoDirections() throws {
        let state = try #require(Samples.path["sectionRapidSelected"])
        let rapids = try #require(state.rapids)
        #expect(read(rapids.heading) == "Rapids · 11")
        let skull = try #require(rapids.selectedRow)
        #expect(skull.numeral == "IV" && !skull.offersDirections && skull.about != nil)
        #expect(read(skull.spoken)?.hasPrefix("Class IV rapid, Skull") == true)
        #expect(state.amenityMarks.elements(as: AmenityMark.self).contains { $0.numeral == "IV" && $0.selected })
    }

    @Test func browsesSectionRowAndRapidCardReadAsKotlinWordsThem() throws {
        let state = try #require(Samples.segmentBrowse["sections"])
        let run = try #require(state.areaRows.first)
        #expect(
            read(SegmentBrowseTexts.shared.line(run: run, units: .Imperial))?.hasPrefix(
                "Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments") == true)
        #expect(SegmentBrowseTexts.shared.mark(row: run.row) is BrowseMark.Water)
        let pinned = try #require(Samples.segmentBrowse["canyonRapidPinned"]?.selection(units: .Imperial))
        #expect(pinned.rapidNumeral == "IV" && !pinned.offersDirections && !pinned.offersOpen)
        #expect(read(pinned.line) == "Class IV rapid")
    }
}
