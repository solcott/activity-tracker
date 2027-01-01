import SwiftUI
import UIKit

/// The athlete's week over the ranges in the feed's sky (ui/phone-sky), in place of the Your week card: its dates, then its time, distance
/// and activities, large in white, or one line while nothing is recorded. It keeps one height while the week loads and when it is empty, so
/// the feed under it doesn't move. VoiceOver reads one sentence. Every word and number is Kotlin's (`YourWeekTexts`), as Android's
/// `SkyWeekHead` draws it.
struct WeekSkyHead: View {
    let week: WeekSummary?
    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let folded = week.map { YourWeekTexts.shared.folded(week: $0) } ?? false
        VStack(alignment: .leading, spacing: 10) {
            line(week.map { Text(YourWeekTexts.shared.heading(week: $0)) })
                .font(.subheadline)
                .foregroundStyle(SkyColors.onSkyMuted)
            ZStack(alignment: .leading) {
                figures.opacity(week == nil || folded ? 0 : 1)
                if folded {
                    Text(YourWeekTexts.shared.nothingYet()).font(.headline)
                }
            }
        }
        .frame(maxWidth: CGFloat(LayoutSizes.shared.SKY_WEEK_MAX_WIDTH), alignment: .leading)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(week.map { Text(YourWeekTexts.shared.spoken(week: $0, units: stats.units)) } ?? Text(verbatim: ""))
        .accessibilityHidden(week == nil)
    }

    private var figures: some View {
        // At the accessibility sizes three columns can't hold the figures, so they stack.
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8)) : AnyLayout(HStackLayout(alignment: .top, spacing: 16))
        let texts = week.map { YourWeekTexts.shared.figures(week: $0, units: stats.units) }
        return layout {
            ForEach(0..<3, id: \.self) { index in
                VStack(alignment: .leading, spacing: 0) {
                    line(texts.map { Text($0[index].value) }).font(.title.weight(.semibold)).monospacedDigit()
                    line(texts.map { Text($0[index].label) }).font(.caption.weight(.medium)).foregroundStyle(SkyColors.onSkyMuted)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
    }

    /// The text, or a blank line of the same height until there is one.
    private func line(_ text: Text?) -> Text { text ?? Text(verbatim: " ") }
}

/// The athlete's weeks as the sky's ranges (ui/phone-sky): this week's peaks in front, today's white, last week's behind, the days' initials
/// along the foot. They rise when the feed first shows the week. A tap or a sideways slide shows a day's time over its peak, with the
/// selection haptic as the day changes; VoiceOver reads both weeks as one sentence and steps through the days.
struct WeekSkyRanges: View {
    let week: WeekSummary?
    let sky: TabSky
    /// Off in snapshots, which draw the risen week at once.
    @Environment(\.liveGlass) private var live

    var body: some View {
        let ranges = SkyWeekTexts.shared.ranges()
        let days = week.map { SkyWeekTexts.shared.thisWeek(week: $0) } ?? []
        GeometryReader { geometry in
            let frame = WeekFrame(size: geometry.size)
            ZStack(alignment: .topLeading) {
                SkyColors.sky
                WeekRange(shares: sky.lastWeek, top: ranges.FAR_TOP).fill(SkyColors.farRange)
                WeekRange(shares: sky.thisWeek, top: ranges.NEAR_TOP).fill(SkyColors.nearRange)
                if let today = days.firstIndex(where: { $0.today }) {
                    TodayPeak(shares: sky.thisWeek, day: today, top: ranges.NEAR_TOP).fill(SkyColors.today)
                }
                initials(days, frame: frame)
                if let week, sky.day == nil { lastWeekLabel(week, frame: frame) }
                if let day = sky.day, day < days.count, !days[day].toCome, day < sky.thisWeek.days.count {
                    DayPill(
                        text: Text(days[day].text), x: frame.x(day),
                        summit: frame.summit(sky.thisWeek.days[day], top: ranges.NEAR_TOP), width: geometry.size.width)
                }
            }
            .contentShape(Rectangle())
            .gesture(
                SidewaysSlide(
                    moved: { choose(frame.index(at: $0), of: days) },
                    ended: { sky.clearDay() })
            )
            .onTapGesture { location in
                choose(frame.index(at: location.x), of: days)
                sky.clearDay()
            }
        }
        .sensoryFeedback(.selection, trigger: sky.day) { _, now in now != nil }
        .sensoryFeedback(.success, trigger: sky.landings)
        .onAppear { show(week) }
        .onChange(of: week.map { ObjectIdentifier($0) }) { show(week) }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(week.map { Text(SkyWeekTexts.shared.description(week: $0)) } ?? Text(verbatim: ""))
        .accessibilityValue(sky.day.flatMap { $0 < days.count ? Text(days[$0].text) : nil } ?? Text(verbatim: ""))
        .accessibilityAdjustableAction { direction in
            let today = days.firstIndex { $0.today } ?? 0
            let from = sky.day ?? (direction == .increment ? -1 : today + 1)
            choose(min(today, max(0, from + (direction == .increment ? 1 : -1))), of: days)
        }
        .accessibilityHidden(week == nil)
    }

    /// "Last week" over the far range's tallest peak in sight, so the faded peaks say whose they are; a day's own label takes its place.
    @ViewBuilder private func lastWeekLabel(_ week: WeekSummary, frame: WeekFrame) -> some View {
        if let day = SkyWeekTexts.shared.lastWeekDay(week: week).map({ Int($0) }), day < sky.lastWeek.days.count {
            let summit = frame.summit(sky.lastWeek.days[day], top: SkyWeekTexts.shared.ranges().FAR_TOP)
            Text(SkyWeekTexts.shared.lastWeekLabel)
                .font(.caption2)
                .foregroundStyle(SkyColors.onSkyMuted)
                .lineLimit(1)
                .fixedSize()
                .dynamicTypeSize(...DynamicTypeSize.xxLarge)
                .alignmentGuide(.leading) { label in
                    -min(max(16, frame.x(day) - label.width / 2), frame.size.width - 16 - label.width)
                }
                .alignmentGuide(.top) { label in -max(0, summit - 4 - label.height) }
                .allowsHitTesting(false)
        }
    }

    private func initials(_ days: [SkyDayText], frame: WeekFrame) -> some View {
        HStack(spacing: 0) {
            ForEach(Array(days.enumerated()), id: \.offset) { _, day in
                Text(day.initial)
                    .font(.caption2.weight(day.today ? .bold : .medium))
                    .foregroundStyle(SkyColors.onNearRange)
                    .frame(maxWidth: .infinity)
            }
        }
        // The foot is as deep as it is, so the initials stop growing where they would leave it.
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .frame(height: WeekFrame.foot)
        .offset(y: frame.ground)
    }

    private func show(_ week: WeekSummary?) {
        if let week { sky.show(week, animated: live) }
    }

    private func choose(_ day: Int, of days: [SkyDayText]) {
        guard day < days.count, !days[day].toCome else { return }
        sky.keepDay()
        if sky.day != day { sky.day = day }
    }
}

/// A day's time in a white pill over a dot on its summit, kept inside the screen's margins; beside a summit too near the top for it.
private struct DayPill: View {
    let text: Text
    let x: CGFloat
    let summit: CGFloat
    let width: CGFloat
    @State private var size: CGSize = .zero

    var body: some View {
        let above = summit - 10 - size.height
        let right = x + 10
        let beside = right + size.width <= width - 16 ? right : x - 10 - size.width
        let left = above >= 0 ? x - size.width / 2 : beside
        ZStack(alignment: .topLeading) {
            Circle().fill(.white).frame(width: 4, height: 4).offset(x: x - 2, y: summit - 2)
            text.font(.footnote.weight(.medium))
                .foregroundStyle(ShellColors.selected)
                .padding(.horizontal, 10)
                .padding(.vertical, 4)
                .background(.white, in: Capsule())
                .fixedSize()
                .onGeometryChange(for: CGSize.self) {
                    $0.size
                } action: {
                    size = $0
                }
                .offset(x: min(max(16, left), max(16, width - 16 - size.width)), y: above >= 0 ? above : max(0, summit - size.height / 2))
        }
        .allowsHitTesting(false)
        .transition(.opacity)
    }
}

/// A one-finger slide that starts sideways, so one that starts up or down stays the list's scroll (a `DragGesture` in a list's row takes
/// both).
private struct SidewaysSlide: UIGestureRecognizerRepresentable {
    let moved: (CGFloat) -> Void
    let ended: () -> Void

    func makeCoordinator(converter: CoordinateSpaceConverter) -> Coordinator { Coordinator() }

    func makeUIGestureRecognizer(context: Context) -> UIPanGestureRecognizer {
        let pan = UIPanGestureRecognizer()
        pan.maximumNumberOfTouches = 1
        pan.delegate = context.coordinator
        return pan
    }

    func handleUIGestureRecognizerAction(_ recognizer: UIPanGestureRecognizer, context: Context) {
        switch recognizer.state {
        case .began, .changed: moved(context.converter.localLocation.x)
        case .ended, .cancelled, .failed: ended()
        default: break
        }
    }

    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
            guard let pan = recognizer as? UIPanGestureRecognizer else { return true }
            let velocity = pan.velocity(in: pan.view)
            return abs(velocity.x) > abs(velocity.y)
        }
    }
}
