import SwiftUI

// A race's parts of its event page (clubs/race-events, design 1A), as the shared `RaceParts.kt` draws them: the band under the title, the
// Course and the Results. Every word and condition is Kotlin's (`RaceTexts`, `ClubEventState`'s race getters).

/// The band under a race's title: its state in the strong line ("Live · 3 h 12 min left") and what follows muted under it, on a tonal
/// strip that takes the secondary container (led by the live dot) while the race is live and stays neutral otherwise; a cancelled race's
/// words are muted. Its words change at the window's boundaries; it doesn't animate.
struct RaceBandView: View {
    let band: RaceBand
    @Environment(\.clock) private var clock

    var body: some View {
        HStack(spacing: 12) {
            if band.live {
                // "● Live": a dot of about 8 points, as the shared band's.
                Image(.live).font(.caption2).imageScale(.small).accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(verbatim: clock.string(band.title))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(band.cancelled ? Color.secondary : Color.primary)
                if let line = band.line {
                    Text(verbatim: noBreaks(clock.string(line))).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(band.live ? Color.secondaryContainer : Color(.tertiarySystemFill))
        )
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.updatesFrequently)
    }
}

/// A race's Course: each segment in race order, numbered, with its length, opening its segment.
struct RaceCourseSection: View {
    let state: ClubEventState
    @Environment(\.stats) private var stats

    var body: some View {
        let course = state.course
        if !course.isEmpty {
            OpenGroup {
                ForEach(Array(course.enumerated()), id: \.offset) { index, segment in
                    AppItemRow(
                        Text(verbatim: segment.name),
                        summary: Text(RaceTexts.shared.length(segment: segment, units: stats.units)),
                        opens: { state.eventSink(ClubEventEvent.OpenSegment(uri: segment.uri.value)) }
                    ) {
                        RacePosition(index: index)
                    }
                }
            } heading: {
                SectionHeader(RaceTexts.shared.course)
            }
        }
    }
}

/// A course row's place number, muted, in a column wide enough for "20".
struct RacePosition: View {
    let index: Int
    @ScaledMetric(relativeTo: .subheadline) private var width: CGFloat = 20

    var body: some View {
        Text(RaceTexts.shared.position(index: Int32(index)))
            .font(.subheadline.weight(.semibold).monospacedDigit())
            .foregroundStyle(.secondary)
            .frame(minWidth: width, alignment: .leading)
    }
}

/// A race's Results, for one that wasn't cancelled: while it is upcoming, that results open when it starts; then the first three as
/// the board's rows, the viewer's own place under them when it's lower, and All results opening the board.
struct RaceResultsSection: View {
    let state: ClubEventState

    var body: some View {
        if state.showsResults {
            OpenGroup {
                if let note = state.resultsNote {
                    Text(note).font(.subheadline).foregroundStyle(.secondary).openInsets(vertical: 0)
                } else {
                    if let error = state.resultsError {
                        ErrorMessage(error, layout: .row) { send(ClubEventEvent.Retry.shared) }.openQuiet()
                    }
                    if let empty = state.resultsEmpty {
                        Text(empty).font(.subheadline).foregroundStyle(.secondary).openInsets(top: 0, bottom: 11).openQuiet()
                    }
                    if let day = state.sharedResultsDay {
                        Text(day).font(.subheadline).foregroundStyle(.secondary).openInsets(top: 0, bottom: 11).openQuiet()
                    }
                    ForEach(state.topResults, id: \.athlete.did.value) { entry in
                        RankRow(
                            rank: RankBoardTexts.shared.rank(rank: entry.rank), accented: RankBoardTexts.shared.isPodium(rank: entry.rank),
                            athlete: entry.athlete, detail: state.resultDay(entry: entry),
                            value: AppStrings.string(RaceTexts.shared.time(finish: entry.finish)), own: state.isOwnResult(entry: entry),
                            opens: { send(ClubEventEvent.OpenResult(activity: entry.finish.activity.value)) })
                    }
                    if let own = state.ownResult, let finish = own.finish {
                        OwnFinishRow(rank: own.rank ?? 0, finish: finish, day: state.ownResultDay, gap: nil) {
                            send(ClubEventEvent.OpenResult(activity: finish.activity.value))
                        }
                    }
                    AppTextButton(RaceTexts.shared.allResults) { send(ClubEventEvent.OpenRaceBoard.shared) }.openQuiet()
                }
            } heading: {
                SectionHeader(RaceTexts.shared.results)
            }
        }
    }

    private func send(_ event: any ClubEventEvent) {
        state.eventSink(event)
    }
}

/// The viewer's own finish as a board row, when the rows shown don't hold it: their rank, "You", the `day` and the time, with the `gap` to
/// first under it.
struct OwnFinishRow: View {
    let rank: Int32
    let finish: RaceFinish
    /// The day line; nil while the board says the day once.
    let day: (any AppText)?
    let gap: (any AppText)?
    let opens: () -> Void

    var body: some View {
        let texts = RaceTexts.shared
        RankRow(
            rank: RankBoardTexts.shared.rank(rank: rank), accented: RankBoardTexts.shared.isPodium(rank: rank), athlete: nil,
            name: AppStrings.string(texts.you), detail: day, value: AppStrings.string(texts.time(finish: finish)),
            own: true, note: gap, opens: opens)
    }
}
