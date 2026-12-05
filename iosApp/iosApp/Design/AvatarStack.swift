import SwiftUI

/// Pictures overlapping in a row, each tucked `overlap` points under the one before it and ringed in `ringColor` (the background it
/// sits on) in its own `ring` shape, so each edge reads apart from the one it overlaps: a club page's first members' faces, the Clubs
/// tab's invite row's clubs. The faces are the caller's (`Avatar`, `ClubAvatar`), at the size it gives them.
struct AvatarStack<Item, ID: Hashable, Ring: Shape, Face: View>: View {
    private let items: [Item]
    private let id: KeyPath<Item, ID>
    private let overlap: CGFloat
    private let ring: Ring
    private let ringColor: Color
    private let face: (Item) -> Face

    init(
        _ items: [Item], id: KeyPath<Item, ID>, overlap: CGFloat, ring: Ring, ringColor: Color,
        @ViewBuilder face: @escaping (Item) -> Face
    ) {
        self.items = items
        self.id = id
        self.overlap = overlap
        self.ring = ring
        self.ringColor = ringColor
        self.face = face
    }

    var body: some View {
        HStack(spacing: -overlap) {
            ForEach(items, id: id) { item in
                face(item).overlay(ring.stroke(ringColor, lineWidth: 2))
            }
        }
    }
}
