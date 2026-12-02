import SwiftUI

/// A club in a list (Your clubs, search, invites; clubs/club-page), as the shared `ClubRow` draws it: its avatar, name, sports and place
/// and member count in muted ink, and the viewer's role as a small badge, or `trailing` in its place (a search row's distance, an
/// invite's actions). It opens the club when tapped. What it says is Kotlin's (`ClubTexts`).
struct ClubRow<Trailing: View>: View {
    let club: ClubViewBasic
    let open: () -> Void
    /// Whether `trailing` takes the role badge's place.
    private let replacesRole: Bool
    private let trailing: () -> Trailing

    init(club: ClubViewBasic, open: @escaping () -> Void, @ViewBuilder trailing: @escaping () -> Trailing) {
        self.club = club
        self.open = open
        self.replacesRole = true
        self.trailing = trailing
    }

    fileprivate init(club: ClubViewBasic, open: @escaping () -> Void, role: Void) where Trailing == EmptyView {
        self.club = club
        self.open = open
        self.replacesRole = false
        self.trailing = { EmptyView() }
    }

    var body: some View {
        let texts = ClubTexts.shared
        AppItemRow(
            Text(club.displayName),
            lines: [texts.summary(club: club).map { Text($0) }, Text(texts.members(club: club))].compactMap { $0 },
            opens: open
        ) {
            Avatar(url: club.avatar, name: club.displayName, size: 44)
        }
        .overlay(alignment: .trailing) {
            Group {
                if replacesRole {
                    trailing()
                } else if let role = texts.role(club: club) {
                    MarkBadge(text: role)
                }
            }
            .padding(.trailing, 20)
        }
    }
}

extension ClubRow where Trailing == EmptyView {
    init(club: ClubViewBasic, open: @escaping () -> Void) {
        self.init(club: club, open: open, role: ())
    }
}
