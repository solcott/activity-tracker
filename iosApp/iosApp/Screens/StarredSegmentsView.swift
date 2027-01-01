import SwiftUI

/// The athlete's starred segments, newest star first (segments/segment-favorites), drawn from the states `StarredSegmentsPresenter`
/// publishes, a page at a time: each segment as a row led by its line (`StarredRow`), opening it, and a filled star that unstars it; a star whose segment is gone, which opens nothing and can still be unstarred. What a row says, when a star opens or unstars, and the
/// notice that the session must sign in again are Kotlin's (`StarredSegmentsTexts`, `StarredSegmentsState`), shared with the Compose
/// page. It is pushed over the athlete's own profile.
struct StarredSegmentsView: View {
    let state: StarredSegmentsState
    @Environment(\.stats) private var stats

    var body: some View {
        content.pageTitle(Text(.starredSegmentsTitle))
    }

    @ViewBuilder private var content: some View {
        if let signIn = state.signInError {
            // Nothing loads for a session that must sign in again: the notice is the page, as on the shared one.
            List {
                ListErrorRow(signIn)
            }
            .openPage()
        } else {
            PagedList(
                state.segments, of: StarredSegment.self, errorKind: .LoadStarredSegments, id: { $0.uri.value }, open: true,
                retry: { send(StarredSegmentsEvent.Retry.shared) }, loadMore: { send(StarredSegmentsEvent.LoadMore.shared) }
            ) {
                // Why the last unstar failed, over the stars, which stay.
                ListErrorRow(state.actionError)
            } row: { starred in
                row(starred)
            } empty: {
                if state.showsEmpty {
                    EmptyMessage(.starredSegmentsEmpty)
                }
            }
        }
    }

    @ViewBuilder private func row(_ starred: StarredSegment) -> some View {
        let unstar = AppIconButton(.star, label: StarredSegmentsTexts.shared.unstar(segment: starred.segment), filled: true) {
            send(StarredSegmentsEvent.Unstar(uri: starred.uri))
        }
        .disabled(state.isRemoving(starred: starred))
        if let segment = starred.segment, state.canOpen(starred: starred) {
            StarredRow(segment: segment, units: stats.units, opens: { send(StarredSegmentsEvent.Open(uri: starred.uri)) }) {
                unstar
            }
        } else {
            // A segment that's gone opens nothing, has no mark or length, and its star still unstars it.
            PlaceRow(mark: .none, name: Text(.starredSegmentUnavailable).foregroundStyle(.secondary), line: nil, value: nil, opens: nil) {
                unstar
            }
        }
    }

    private func send(_ event: any StarredSegmentsEvent) {
        state.eventSink(event)
    }
}

/// A starred segment (DESIGN.md "Place row", the starred row): its line on a tile, its name over what it is and its length, the athlete's
/// own best at the end, then the star. Where the name would be left too little room beside the time, as at large text, the time goes
/// under the length and the star stays at the trailing edge; at accessibility sizes the words go under the tile too.
private struct StarredRow<Star: View>: View {
    let segment: SegmentView
    let units: UnitSystem
    let opens: () -> Void
    @ViewBuilder let star: Star
    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .title2) private var timeSize = 24.0

    /// The least width the name keeps beside the time.
    private static var leastName: CGFloat { 100 }

    /// The width the words need beside the time: `leastName`, or more where the name's longest word is wider, so none breaks apart, or
    /// its two lines are.
    private var leastWords: CGFloat {
        let font = UIFont.preferredFont(
            forTextStyle: .headline, compatibleWith: UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(typeSize)))
        let words = name.split(whereSeparator: \.isWhitespace).map {
            NSString(string: String($0)).size(withAttributes: [.font: font]).width.rounded(.up)
        }
        return max(Self.leastName, words.max() ?? 0, twoLines(font))
    }

    /// The least width that holds the name on two lines: a longer one has the time under it rather than wrapping to three or four.
    private func twoLines(_ font: UIFont) -> CGFloat {
        let words = name.split(whereSeparator: \.isWhitespace).map(String.init)
        func width(_ part: ArraySlice<String>) -> CGFloat {
            NSString(string: part.joined(separator: " ")).size(withAttributes: [.font: font]).width.rounded(.up)
        }
        return (1...max(1, words.count)).map { max(width(words.prefix($0)), width(words.dropFirst($0))) }.min() ?? 0
    }

    private var name: String { PlaceNameTexts.shared.currentName(segment: segment) }

    var body: some View {
        if typeSize.isAccessibilitySize {
            // The words take the row's whole width, so a long word in a name never breaks apart.
            ZStack(alignment: .topTrailing) {
                button {
                    VStack(alignment: .leading, spacing: 10) {
                        tile
                        stacked
                    }
                }
                star
            }
        } else {
            HStack(spacing: 10) {
                button {
                    HStack(spacing: 12) {
                        tile
                        ViewThatFits(in: .horizontal) {
                            HStack(spacing: 10) {
                                texts.frame(minWidth: leastWords, idealWidth: leastWords, maxWidth: .infinity, alignment: .leading)
                                best(.trailing).fixedSize()
                            }
                            stacked
                        }
                    }
                }
                star
            }
        }
    }

    /// The row's tap, plain so the star takes its own.
    private func button(@ViewBuilder _ content: () -> some View) -> some View {
        Button(action: opens) {
            content().contentShape(Rectangle()).accessibilityElement(children: .combine)
        }
        .buttonStyle(.plain)
    }

    private var tile: some View {
        SegmentTile(line: segment.record.line, rating: StarredSegmentsTexts.shared.rating(segment: segment))
    }

    /// The time under the length.
    private var stacked: some View {
        VStack(alignment: .leading, spacing: 6) {
            texts
            best(.leading)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var texts: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: name).font(.headline)
            Group {
                Text(StarredSegmentsTexts.shared.line(segment: segment))
                Text(StarredSegmentsTexts.shared.length(segment: segment, units: units)).monospacedDigit()
            }
            .font(.subheadline)
            .foregroundStyle(.secondary)
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    @ViewBuilder private func best(_ alignment: HorizontalAlignment) -> some View {
        if let label = StarredSegmentsTexts.shared.bestLabel(segment: segment) {
            VStack(alignment: alignment, spacing: 0) {
                if let time = StarredSegmentsTexts.shared.best(segment: segment) {
                    Text(time).font(.system(size: timeSize, weight: .bold)).monospacedDigit()
                }
                Text(label).font(.footnote).foregroundStyle(.secondary)
            }
        }
    }
}

/// A segment's whole line on a tile, north up, in its rating's colour on that colour's casing; an empty tile when the line can't be read.
/// Only the rating is read out: the drawing says nothing in words.
private struct SegmentTile: View {
    let line: String
    let rating: TrailRating?
    @State private var drawn = DrawnLine()

    private static var side: CGFloat { 88 }
    private static var pad: CGFloat { 8 }

    var body: some View {
        let path = drawn.path(of: line, side: Self.side, pad: Self.pad)
        Canvas { context, _ in
            TrailRatingStyle.strokeTile(path, in: context, rating: rating)
        }
        .frame(width: Self.side, height: Self.side)
        .background(Color(.quaternarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
        .accessibilityHidden(rating == nil)
        .accessibilityLabel(rating.map { Text($0.label) } ?? Text(verbatim: ""))
    }

    /// The line's path, worked out once for as long as the row lives: a line can hold thousands of points.
    private final class DrawnLine {
        private var line: String?
        private var path = Path()

        func path(of line: String, side: CGFloat, pad: CGFloat) -> Path {
            if self.line != line {
                self.line = line
                let shape = RouteShape.Companion.shared.ofSegment(line: line, width: side, height: side, pad: pad)
                path = Path(pieces: shape?.pieces.elements(as: RoutePiece.self) ?? [])
            }
            return path
        }
    }
}

#if DEBUG
    #Preview("Starred segments") {
        SamplePages(Samples.starredSegments) { state in NavigationStack { StarredSegmentsView(state: state) } }
    }

    #Preview("Gone, unstarring and signing in again") {
        SamplePages(Samples.starredSegmentsVariants) { state in NavigationStack { StarredSegmentsView(state: state) } }
    }
#endif
