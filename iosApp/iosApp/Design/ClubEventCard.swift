import SwiftUI

/// A club event's date as a 56-point tonal tile (clubs/club-events, design "Date block"), as the shared `EventDateBlock`: the weekday, the
/// day large and the month in ink on Dusk Slate Container, read as one phrase ("Tuesday, December 9"). Muted for a past or cancelled event.
struct EventDateBlock: View {
    let date: EventDateText
    var muted = false
    var size: CGFloat = 56
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        VStack(spacing: 0) {
            Text(date.weekday).font(.caption2.weight(.semibold)).textCase(.uppercase)
            Text(date.day).font(size < 56 ? .headline : .title2.weight(.semibold)).monospacedDigit()
            Text(date.month).font(.caption2).textCase(.uppercase)
        }
        .foregroundStyle(muted ? Color.secondary : Color.primary)
        // The tile grows with text too large for it.
        .padding(typeSize.isAccessibilitySize ? 8 : 0)
        .frame(minWidth: size, minHeight: size)
        .fixedSize()
        .background(RoundedRectangle(cornerRadius: 12).fill(muted ? Color(.tertiarySystemFill) : Color.secondaryContainer))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(date.phrase))
    }
}

/// An event's card (DESIGN.md "Card pages"), as the shared `ClubEventCard`: the date block, then the name, a race's Race and Live marks
/// and the Cancelled or Time changed badges, the time, the viewer's own time when their zone differs, the meeting place (or, given `club`,
/// the club with its avatar, as Coming up shows it), and a series' "Every Tuesday" with its more dates; at the trailing edge the Going
/// count and the viewer's answer. At the largest text sizes the date block stacks above the rest.
struct ClubEventCardView: View {
    let event: ClubEventView
    var past = false
    var club: ClubViewBasic?
    var moreDates: (() -> Void)?
    let open: () -> Void
    @Environment(\.clock) private var clock
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        Button(action: open) {
            Group {
                if typeSize.isAccessibilitySize {
                    VStack(alignment: .leading, spacing: 12) {
                        block
                        details
                        // The count and the answer in one row under the rest, start-aligned, as the shared card stacks them.
                        HStack(spacing: 12) { trailingItems(alignment: .leading) }
                    }
                } else {
                    HStack(alignment: .top, spacing: 12) {
                        block
                        details.frame(maxWidth: .infinity, alignment: .leading)
                        trailing.frame(minWidth: 48, alignment: .trailing)
                    }
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private var texts: ClubEventTexts { ClubEventTexts.shared }

    private var block: some View {
        EventDateBlock(date: texts.dateBlock(event: event), muted: past || texts.cancelled(event: event))
    }

    private var details: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(verbatim: event.name)
                .font(.headline)
                .foregroundStyle(texts.cancelled(event: event) ? Color.secondary : Color.primary)
                .lineLimit(2)
            EventMarks(event: event)
            Text(verbatim: clock.string(texts.timeSpan(event: event))).font(.subheadline)
            OwnTimeLine(event: event)
            if let club {
                HStack(spacing: 6) {
                    Avatar(url: club.avatar, name: club.displayName, size: 20)
                    Text(verbatim: club.displayName).font(.footnote).foregroundStyle(.secondary).lineLimit(1)
                }
            } else if let place = event.meetingPoint?.name {
                // An HStack, not a Label: a list row gives a Label's icon a column of its own, far from the place.
                HStack(spacing: 4) {
                    Image(.place).imageScale(.small).accessibilityHidden(true)
                    Text(verbatim: place).lineLimit(1)
                }
                .font(.footnote)
                .foregroundStyle(.secondary)
            }
            if let every = texts.seriesEvery(event: event) {
                let repeats = HStack(spacing: 4) {
                    Image(.series).imageScale(.small).accessibilityHidden(true)
                    Text(every)
                }
                .foregroundStyle(.secondary)
                let more = texts.moreDates(event: event).flatMap { more in
                    moreDates.map { AppTextButton(more, action: $0).font(.footnote.weight(.semibold)).fixedSize() }
                }
                // "Every Tuesday · 7 more dates" on one line when it fits, else the link under the repeat, neither cut short.
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 4) {
                        repeats.fixedSize()
                        more
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        repeats
                        more
                    }
                }
                .font(.footnote)
            }
        }
    }

    private var trailing: some View {
        VStack(alignment: .trailing, spacing: 6) { trailingItems(alignment: .trailing) }
    }

    @ViewBuilder
    private func trailingItems(alignment: HorizontalAlignment) -> some View {
        if !texts.cancelled(event: event) {
            StatBlock(value: Text(texts.goingCount(event: event)), label: Text(texts.going), alignment: alignment, font: .title3)
        }
        if let answer = texts.answerBadge(event: event, past: past) {
            MarkBadge(text: answer)
        }
    }
}

/// "Your time" with the viewer's own span of an event, when their clock differs from the event's: the span trails the label on one line, or
/// sits under it in a column too narrow for both.
struct OwnTimeLine: View {
    let event: ClubEventView
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ClubEventTexts.shared
        if let span = texts.ownTimeSpan(event: event, viewerZone: clock.kotlinZone) {
            let label = Text(verbatim: clock.string(texts.ownTimeLabel))
            let own = Text(verbatim: noBreaks(clock.string(span))).lineLimit(1).fixedSize(horizontal: true, vertical: false)
            // The span trails the label on one line where both fit; in a column too narrow for that the label sits over it, never
            // squeezed to a letter a line.
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    label.lineLimit(1).fixedSize(horizontal: true, vertical: false)
                    Spacer(minLength: 8)
                    own
                }
                VStack(alignment: .leading, spacing: 0) {
                    label
                    own
                }
            }
            .font(.footnote)
            .foregroundStyle(.secondary)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(
                Text(verbatim: clock.string(texts.ownTime(event: event, viewerZone: clock.kotlinZone) ?? texts.ownTimeLabel)))
        }
    }
}

/// An event's marks under its name on its card, as the shared card's: a race's Race mark, then its status badges (Live while a race is
/// open by the shown clock, then Cancelled, Time changed and Full), in one row that wraps (clubs/race-events); nothing without any.
private struct EventMarks: View {
    let event: ClubEventView
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ClubEventTexts.shared
        let race = texts.raceMark(event: event)
        let marks = [texts.liveMark(event: event, now: clock.now)].compactMap { $0 } + texts.badges(event: event)
        if race != nil || !marks.isEmpty {
            FlowRow(spacing: 6) {
                if let race {
                    MarkBadge(text: race)
                }
                ForEach(marks.indices, id: \.self) { StatusBadge(mark: marks[$0]) }
            }
        }
    }
}

/// A series date in its dates sheet, as the shared `ClubEventDateRow`: a small date block, the time, the viewer's own time, the badges, the
/// Going count and the viewer's answer; the row opens that date's event.
struct ClubEventDateRow: View {
    let event: ClubEventView
    let open: () -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ClubEventTexts.shared
        Button(action: open) {
            HStack(spacing: 12) {
                EventDateBlock(date: texts.dateBlock(event: event), muted: texts.cancelled(event: event), size: 44)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: clock.string(texts.timeSpan(event: event)))
                    StatusBadges(marks: texts.badges(event: event))
                    OwnTimeLine(event: event)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                if let answer = texts.answerBadge(event: event) {
                    MarkBadge(text: answer)
                }
                if !texts.cancelled(event: event) {
                    StatBlock(value: Text(texts.goingCount(event: event)), label: Text(texts.going), alignment: .trailing, font: .headline)
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// A time range kept on one line: the spaces around its dash and before AM or PM (plain, thin or narrow, as the formatter writes them)
/// made non-breaking, and a word joiner after the dash, which Unicode lets a line break after even before a no-break space; so a line
/// breaks only before the range.
func noBreaks(_ range: String) -> String {
    range.replacingOccurrences(of: "\\s*–\\s*", with: "\u{00A0}–\u{2060}\u{00A0}", options: .regularExpression)
        .replacingOccurrences(of: "\\s+(?=[AaPp]\\.?[Mm])", with: "\u{00A0}", options: .regularExpression)
}
