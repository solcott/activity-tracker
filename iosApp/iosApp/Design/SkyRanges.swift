import SwiftUI

/// The sky's colours (ui/phone-sky): the brand violet, deepened in dark mode, and the two ranges. Catalog colours, which a Swift test
/// holds to Kotlin's `SkyPalette`, the values the Android and web skies draw with too.
enum SkyColors {
    static let sky = Color(.skyGround)
    static let farRange = Color(.skyFarRange)
    static let nearRange = Color(.skyNearRange)
    /// The weekdays' initials along the near range's foot.
    static let onNearRange = Color(.skyOnNearRange)
    static let onSky = Color.white
    static let onSkyMuted = Color.white.opacity(0.8)
    static let today = Color.white
}

/// One range: straight slopes between its points, each peak and valley rounded over `SkyRanges.EASE` of the slopes either side, filled to
/// the foot, as the shared `rangePath` draws it.
nonisolated enum RangePath {
    /// How much of a slope a peak's and a valley's round takes, read once: a path is drawn every frame while the ranges move.
    static let ease = CGFloat(SkyWeekTexts.shared.ranges().EASE)

    static func path(_ points: [CGPoint], in size: CGSize) -> Path {
        guard let first = points.first, let last = points.last else { return Path() }
        return Path { path in
            path.move(to: CGPoint(x: min(0, first.x), y: size.height))
            path.addLine(to: CGPoint(x: min(0, first.x), y: first.y))
            path.addLine(to: first)
            for index in points.indices.dropFirst().dropLast() {
                let (before, point, after) = (points[index - 1], points[index], points[index + 1])
                path.addLine(to: point.toward(before, ease))
                path.addQuadCurve(to: point.toward(after, ease), control: point)
            }
            path.addLine(to: last)
            path.addLine(to: CGPoint(x: max(size.width, last.x), y: last.y))
            path.addLine(to: CGPoint(x: max(size.width, last.x), y: size.height))
            path.closeSubpath()
        }
    }
}

nonisolated extension CGPoint {
    /// The point `share` of the way to `other`.
    fileprivate func toward(_ other: CGPoint, _ share: CGFloat) -> CGPoint {
        CGPoint(x: x + (other.x - x) * share, y: y + (other.y - y) * share)
    }
}

/// The default ranges, for a tab whose sky holds no week and for sign-in: a fixed scale, centred and repeated across a window wider than
/// one run, so a narrow window shows fewer peaks, not sharper ones.
struct RidgeRanges: View {
    var body: some View {
        let ranges = SkyWeekTexts.shared.ranges()
        ZStack {
            Ridge(points: ranges.FAR.map { CGFloat($0) }, span: CGFloat(ranges.SPAN)).fill(SkyColors.farRange)
            Ridge(points: ranges.NEAR.map { CGFloat($0) }, span: CGFloat(ranges.SPAN)).fill(SkyColors.nearRange)
        }
        .background(SkyColors.sky)
        .accessibilityHidden(true)
    }
}

private nonisolated struct Ridge: Shape {
    /// Kotlin's run as `x, y` pairs: `x` in points, `y` a fraction of the height.
    let points: [CGFloat]
    /// One run's width.
    let span: CGFloat

    func path(in rect: CGRect) -> Path {
        let runs = max(1, Int((rect.width / span).rounded(.up)))
        let left = (rect.width - span * CGFloat(runs)) / 2
        let run = stride(from: 0, to: points.count - 1, by: 2).map { (points[$0], points[$0 + 1]) }
        let placed = (0..<runs).flatMap { index in
            run.dropFirst(index == 0 ? 0 : 1).map { CGPoint(x: left + CGFloat(index) * span + $0.0, y: $0.1 * rect.height) }
        }
        return RangePath.path(placed, in: rect.size)
    }
}

/// Seven days' heights, each a share of the tallest a peak can be, that SwiftUI can animate between.
nonisolated struct DayShares: VectorArithmetic {
    var days: [Double]

    static var zero: DayShares { DayShares(days: []) }

    static func + (one: DayShares, other: DayShares) -> DayShares { combine(one, other, +) }
    static func - (one: DayShares, other: DayShares) -> DayShares { combine(one, other, -) }

    mutating func scale(by factor: Double) { days = days.map { $0 * factor } }

    var magnitudeSquared: Double { days.reduce(0) { $0 + $1 * $1 } }

    private static func combine(_ one: DayShares, _ other: DayShares, _ with: (Double, Double) -> Double) -> DayShares {
        DayShares(
            days: (0..<max(one.days.count, other.days.count)).map {
                with($0 < one.days.count ? one.days[$0] : 0, $0 < other.days.count ? other.days[$0] : 0)
            })
    }
}

/// How a week lies across its ranges: a seventh of the width a day, its peak in the middle, over a foot deep enough for the initials.
nonisolated struct WeekFrame {
    let size: CGSize
    static let foot: CGFloat = 24

    var day: CGFloat { size.width / 7 }
    var ground: CGFloat { size.height - Self.foot }

    func x(_ index: Int) -> CGFloat { (CGFloat(index) + 0.5) * day }

    /// The curve's control point at a day's peak, and where the summit drawn under it is, as Kotlin places them.
    func peak(_ share: Double, top: Float) -> CGFloat {
        CGFloat(SkyWeekTexts.shared.ranges().peakY(share: Float(share), top: top, height: Float(size.height), ground: Float(ground)))
    }

    func summit(_ share: Double, top: Float) -> CGFloat {
        CGFloat(SkyWeekTexts.shared.ranges().summitY(share: Float(share), top: top, height: Float(size.height), ground: Float(ground)))
    }

    func index(at x: CGFloat) -> Int { min(6, max(0, Int(x / day))) }
}

/// A week as a range: ground at each day's edge, a peak at its middle as tall as its time.
nonisolated struct WeekRange: Shape {
    var shares: DayShares
    let top: Float

    var animatableData: DayShares {
        get { shares }
        set { shares = newValue }
    }

    func path(in rect: CGRect) -> Path {
        let frame = WeekFrame(size: rect.size)
        var points = [CGPoint(x: 0, y: frame.ground)]
        for (index, share) in shares.days.enumerated() {
            points.append(CGPoint(x: frame.x(index), y: frame.peak(share, top: top)))
            points.append(CGPoint(x: CGFloat(index + 1) * frame.day, y: frame.ground))
        }
        if shares.days.isEmpty { points.append(CGPoint(x: rect.width, y: frame.ground)) }
        return RangePath.path(points, in: rect.size)
    }
}

/// Today's own peak in white, inside the near range's slopes.
nonisolated struct TodayPeak: Shape {
    var shares: DayShares
    let day: Int
    let top: Float

    var animatableData: DayShares {
        get { shares }
        set { shares = newValue }
    }

    func path(in rect: CGRect) -> Path {
        guard day < shares.days.count, shares.days[day] > 0 else { return Path() }
        let frame = WeekFrame(size: rect.size)
        let ease = RangePath.ease
        let summit = CGPoint(x: frame.x(day), y: frame.peak(shares.days[day], top: top))
        let left = CGPoint(x: CGFloat(day) * frame.day, y: frame.ground)
        let right = CGPoint(x: CGFloat(day + 1) * frame.day, y: frame.ground)
        return Path { path in
            path.move(to: left)
            path.addLine(to: summit.toward(left, ease))
            path.addQuadCurve(to: summit.toward(right, ease), control: summit)
            path.addLine(to: right)
            path.closeSubpath()
        }
    }
}
