import SwiftUI

/// The tab bar's bottom accessory (ui/app-shell, DESIGN.md "App shells"), from iOS 26.1: on Feed the dusk pill with this week's time, its
/// seven mini bars and a white Add, and on every tab while a recording runs, the recording in its place (`RecordingPillView`). Which one
/// shows is Kotlin's rule (`ShellAccessory`); the pill is drawn on dusk, never on glass, and lays out the same full pill whatever the
/// accessory's placement, since the tab bar never minimizes.
struct FeedAccessory: View {
    let week: WeekSummary?
    let recording: RecordingPill?
    let add: (ShellAddKind) -> Void
    let openRecording: () -> Void
    let pause: () -> Void
    let resume: () -> Void

    var body: some View {
        if let recording {
            RecordingPillView(pill: recording, open: openRecording, pause: pause, resume: resume)
        } else {
            WeekPillView(week: week, add: add)
        }
    }
}

/// Whether the accessory can show on this system: only iOS 26.1's `tabViewBottomAccessory(isEnabled:)` leaves no empty capsule where
/// it is off, so before it there is no pill and the feed's bar keeps Add (ui/app-shell).
enum FeedAccessoryAvailability {
    static var supported: Bool {
        if #available(iOS 26.1, *) { true } else { false }
    }

    /// Whether the feed's pill shows (and so the feed's bar leaves Add out): on a system that has the accessory, where Kotlin's rule
    /// shows it on Feed (`ShellAccessory.showsFeedPill`).
    static func feedPillShows(supported: Bool, recording: Bool) -> Bool {
        supported && ShellAccessory.shared.showsFeedPill(tab: .Feed, recording: recording)
    }
}

extension EnvironmentValues {
    /// Whether the tab bar's accessory shows the feed's pill, whose Add the feed's bar then leaves out. Set by `ShellTabs` from
    /// `FeedAccessoryAvailability.feedPillShows`.
    @Entry var feedPillShows = false
}

/// The dusk pill: "Your week" over this week's time, the mini bars (today white), and Add as a white disc opening Add's choices as the
/// system menu (`ShellAddMenu`). VoiceOver reads the week as the Your week card's sentence, then Add.
struct WeekPillView: View {
    let week: WeekSummary?
    let add: (ShellAddKind) -> Void
    @Environment(\.stats) private var stats
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        HStack(spacing: 12) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 0) {
                    Text(YourWeekTexts.shared.kicker())
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(ShellColors.onDuskMuted(scheme))
                    if let week {
                        Text(YourWeekTexts.shared.time(week: week))
                            .font(.subheadline.weight(.semibold))
                            .monospacedDigit()
                            .foregroundStyle(ShellColors.onDusk)
                    }
                }
                .lineLimit(1)
                .fixedSize()
                if let week {
                    MiniBars(bars: YourWeekTexts.shared.bars(week: week))
                }
                Spacer(minLength: 0)
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(
                week.map { Text(YourWeekTexts.shared.spoken(week: $0, units: stats.units)) } ?? Text(YourWeekTexts.shared.kicker()))
            // The phone records; Record leads Add's choices.
            ShellAddMenu(canRecord: true, choose: add) {
                Image(AppIcon.add)
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(ShellColors.dusk)
                    .frame(width: 32, height: 32)
                    .background(ShellColors.onDusk, in: Circle())
                    .frame(minWidth: 44, minHeight: 44)
                    .contentShape(Rectangle())
            }
        }
        .padding(.leading, 18)
        .padding(.trailing, 4)
        .duskPill()
    }
}

/// The week's seven bars at the pill's size, Monday first: past days violet, today white, later days faint, a day with nothing a low bar.
private struct MiniBars: View {
    let bars: [WeekBar]
    private let full: CGFloat = 18
    private let empty: CGFloat = 3

    var body: some View {
        HStack(alignment: .bottom, spacing: 3) {
            ForEach(Array(bars.enumerated()), id: \.offset) { _, bar in
                Capsule()
                    .fill(colour(bar))
                    .frame(width: 5, height: bar.active ? max(full * CGFloat(bar.fraction), empty) : empty)
            }
        }
        .frame(height: full, alignment: .bottom)
    }

    private func colour(_ bar: WeekBar) -> Color {
        switch bar.day {
        case .Today: ShellColors.barToday
        case .Future: ShellColors.barFuture
        default: bar.active ? ShellColors.barPast : ShellColors.barEmpty
        }
    }
}

/// The recording as the accessory, Music's mini player's pattern: a red dot, the time, the distance and the sport, and Pause (Resume while
/// paused). A tap anywhere but the button opens Record. VoiceOver reads "Recording Run, 24 minutes 31 seconds, 3.2 miles", then the
/// button. Every word and figure is Kotlin's (`RecordingPillTexts`).
struct RecordingPillView: View {
    let pill: RecordingPill
    let open: () -> Void
    let pause: () -> Void
    let resume: () -> Void
    @Environment(\.stats) private var stats
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        HStack(spacing: 12) {
            Button(action: open) {
                HStack(spacing: 10) {
                    Circle()
                        .fill(pill.paused ? ShellColors.onDuskMuted(scheme) : Color.red)
                        .frame(width: 10, height: 10)
                    Text(RecordingPillTexts.shared.time(pill: pill))
                        .font(.subheadline.weight(.semibold))
                        .monospacedDigit()
                        .foregroundStyle(ShellColors.onDusk)
                    Text(details)
                        .font(.footnote)
                        .foregroundStyle(ShellColors.onDuskMuted(scheme))
                        .lineLimit(1)
                    Spacer(minLength: 0)
                }
                .frame(maxHeight: .infinity)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(RecordingPillTexts.shared.spoken(pill: pill, units: stats.units)))
            .accessibilityHint(Text(RecordingPillTexts.shared.opensRecord))
            .accessibilityAddTraits(.isButton)
            Button(action: pill.paused ? resume : pause) {
                Image(systemName: pill.paused ? "play.fill" : "pause.fill")
                    .font(.system(size: 15, weight: .bold))
                    .foregroundStyle(ShellColors.dusk)
                    .frame(width: 32, height: 32)
                    .background(ShellColors.onDusk, in: Circle())
                    .frame(minWidth: 44, minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(RecordingPillTexts.shared.action(pill: pill)))
        }
        .padding(.leading, 18)
        .padding(.trailing, 4)
        .duskPill()
    }

    /// "3.20 mi · Run", or the distance alone with no sport.
    private var details: any AppText {
        let distance = RecordingPillTexts.shared.distance(pill: pill, units: stats.units)
        let parts: [any AppText] = [distance] + [RecordingPillTexts.shared.sport(pill: pill)].compactMap { $0 }
        return AppText.Companion.shared.dotted(texts: parts) ?? distance
    }
}

extension View {
    /// The pill's dusk ground: a capsule filling the accessory, with the dark appearance's hairline.
    fileprivate func duskPill() -> some View {
        frame(maxWidth: .infinity, minHeight: 48)
            .background(ShellColors.dusk, in: Capsule())
            .overlay { Capsule().strokeBorder(ShellColors.hairline, lineWidth: 1) }
    }
}
