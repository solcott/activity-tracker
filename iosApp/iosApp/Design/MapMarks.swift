import SwiftUI

/// Which marks a map has room for and which one a tap is on, for every kind of mark drawn over a map (places' `PlaceMapMarks`, amenities'
/// `AmenityMarks`), each of which says its marks' order and size.
enum MapMarks {
    /// How far from a mark's centre a tap still takes it, in points: a finger's reach.
    static let tapReach: CGFloat = 22

    /// A mark a map draws and where.
    struct Placed<Mark> {
        let mark: Mark
        let at: CGPoint
    }

    /// Those of `marks`, first wanted first, that `place` puts on the map with room: each whose centre is no nearer than `spacing` to one
    /// already kept. They come last wanted first, so the first lies on top.
    static func uncrowded<Mark>(_ marks: [Mark], spacing: CGFloat, place: (Mark) -> CGPoint?) -> [Placed<Mark>] {
        var kept: [Placed<Mark>] = []
        for mark in marks {
            guard let at = place(mark), !kept.contains(where: { hypot($0.at.x - at.x, $0.at.y - at.y) < spacing }) else { continue }
            kept.append(Placed(mark: mark, at: at))
        }
        return kept.reversed()
    }

    /// The drawn mark within reach of `point`, the nearest one.
    static func hit<Mark>(_ drawn: [Placed<Mark>], at point: CGPoint) -> Mark? {
        drawn.map { ($0.mark, hypot($0.at.x - point.x, $0.at.y - point.y)) }.filter { $0.1 <= tapReach }.min { $0.1 < $1.1 }?.0
    }
}
