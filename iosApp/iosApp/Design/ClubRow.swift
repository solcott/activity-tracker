import SwiftUI

/// A club in a list (Your clubs, Discover, the Inbox's invites; DESIGN.md "Club row"), as the shared `ClubRow` draws it, like a person row:
/// a 40-point avatar with 12-point corners (`ClubAvatar`), so a club never reads as a person's round avatar; the name in semibold, which
/// wraps; one muted line Kotlin chooses for its `kind` (`ClubRowTexts.rowLine`, ranked by distance when `ranked`); and a neutral `MarkBadge`
/// with the role, or a `StatusBadge` with Pending. The whole row opens the club and reads as one element: name, badge, line.
///
/// `trailing` takes the badge's place where the list has its own control (a declined invite's Accept), which stays reachable on its own.
struct ClubRow<Trailing: View>: View {
    let club: ClubViewBasic
    let kind: ClubRowKind
    let ranked: Bool
    let open: () -> Void
    /// Whether `trailing` takes the badge's place, with its own control.
    private let hasControl: Bool
    private let trailing: () -> Trailing

    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    init(
        club: ClubViewBasic, kind: ClubRowKind, ranked: Bool = false, open: @escaping () -> Void,
        @ViewBuilder trailing: @escaping () -> Trailing
    ) {
        self.club = club
        self.kind = kind
        self.ranked = ranked
        self.open = open
        hasControl = true
        self.trailing = trailing
    }

    fileprivate init(club: ClubViewBasic, kind: ClubRowKind, ranked: Bool, open: @escaping () -> Void, badge: Void)
    where Trailing == EmptyView {
        self.club = club
        self.kind = kind
        self.ranked = ranked
        self.open = open
        hasControl = false
        trailing = { EmptyView() }
    }

    var body: some View {
        if hasControl {
            layout
        } else {
            // One element (design D9): what the row says, and opening it.
            layout
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(ClubRowTexts.shared.rowLabel(club: club, kind: kind, units: stats.units, ranked: ranked)))
                .accessibilityAddTraits(.isButton)
                .accessibilityAction(.default, open)
        }
    }

    /// The badge or control beside the text, which wraps before it; at accessibility sizes it goes under the club, as a person row's
    /// action does, so neither squeezes the other.
    @ViewBuilder private var layout: some View {
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 8) {
                row { EmptyView() }
                end
            }
        } else {
            row { end.fixedSize() }
        }
    }

    private func row<End: View>(@ViewBuilder end: () -> End) -> some View {
        AppItemRow(
            Text(club.displayName).font(.body.weight(.semibold)),
            lines: [Text(ClubRowTexts.shared.rowLine(club: club, kind: kind, units: stats.units, ranked: ranked)).font(.subheadline)],
            opens: open
        ) {
            ClubAvatar(club: club)
        } trailing: {
            end()
        }
    }

    /// The trailing control, or the role or Pending.
    @ViewBuilder private var end: some View {
        if hasControl {
            trailing()
        } else if let status = ClubRowTexts.shared.rowStatus(club: club, kind: kind) {
            StatusBadge(mark: status)
        } else if let badge = ClubRowTexts.shared.rowBadge(club: club, kind: kind) {
            MarkBadge(text: badge)
        }
    }
}

extension ClubRow where Trailing == EmptyView {
    init(club: ClubViewBasic, kind: ClubRowKind, ranked: Bool = false, open: @escaping () -> Void) {
        self.init(club: club, kind: kind, ranked: ranked, open: open, badge: ())
    }
}

/// A club's avatar in a rounded square (12-point corners at 40 points), loaded over the club's initial, which sits on a quiet tone picked
/// from its DID in Kotlin (`ClubRowTexts.avatarRgb`), as the shared `ClubAvatar` draws it. Decorative: the name is always beside it.
struct ClubAvatar: View {
    let did: String
    let name: String
    let avatar: String?
    var size: CGFloat = 40

    init(club: ClubViewBasic, size: CGFloat = 40) {
        self.init(did: club.did.value, name: club.displayName, avatar: club.avatar, size: size)
    }

    /// For a club where only its DID, name and picture are at hand (a trail's steward line).
    init(did: String, name: String, avatar: String?, size: CGFloat = 40) {
        self.did = did
        self.name = name
        self.avatar = avatar
        self.size = size
    }

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let shape = Self.shape(size)
        let rgb = Int64(ClubRowTexts.shared.avatarRgbOf(did: did, dark: colorScheme == .dark))
        ZStack {
            shape.fill(Color(rgb: rgb))
            Text(AppPackage.avatarInitial(name: name))
                .font(.system(size: size * 0.42, weight: .semibold))
                .foregroundStyle(.primary)
            RemoteImage(avatar, maxSize: CGSize(width: size, height: size)) { Color.clear }
        }
        .frame(width: size, height: size)
        .clipShape(shape)
        .accessibilityHidden(true)
    }

    /// A club avatar's rounded square at `size`: its corners 0.3 of its side, as the shared `clubAvatarShape`.
    static func shape(_ size: CGFloat) -> RoundedRectangle {
        RoundedRectangle(cornerRadius: size * 0.3, style: .continuous)
    }
}

/// An organization in a list (clubs/delegated-verification: those it verifies, a search for one to verify): its club avatar, its name and
/// its lines. A row that opens the organization's page carries the disclosure mark; one that `picks` it into a sheet over this page (a
/// search's match) doesn't. With no `opens` it only shows.
struct OrganizationRow: View {
    let did: String
    let name: String
    let avatar: String?
    let lines: [Text]
    var picks = false
    let opens: (() -> Void)?

    var body: some View {
        if picks {
            AppItemRow(Text(verbatim: name), lines: lines, opens: opens) {
                ClubAvatar(did: did, name: name, avatar: avatar)
            } trailing: {
                EmptyView()
            }
        } else {
            AppItemRow(Text(verbatim: name), lines: lines, opens: opens) {
                ClubAvatar(did: did, name: name, avatar: avatar)
            }
        }
    }
}

/// A member's club folded into one row at the top of its page (clubs/club-page, design D2), as the shared `ClubIdentityRow`: the 40-point
/// club avatar, the name in semibold over one muted line (Kotlin's `ClubPageTexts.compactLine`), and `trailing` (the Member menu) at the
/// end, kept on one line, or under them at accessibility text sizes. The avatar, name and line read as one element, `spoken`; the trailing control stays reachable on its own.
struct ClubIdentityRow<Trailing: View>: View {
    let club: ClubViewBasic
    let line: (any AppText)?
    let spoken: (any AppText)?
    /// An approved steward's verified domain and "Steward of 14 trails" (clubs/trail-stewards), as badges under the line.
    var domain: String?
    var steward: (any AppText)?
    @ViewBuilder let trailing: () -> Trailing
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        // Under the club at accessibility sizes, as a club row's badge is.
        let large = typeSize.isAccessibilitySize
        let layout = large ? AnyLayout(VStackLayout(alignment: .leading, spacing: 8)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            HStack(spacing: 12) {
                ClubAvatar(club: club)
                VStack(alignment: .leading, spacing: 2) {
                    Text(verbatim: club.displayName).font(.body.weight(.semibold)).lineLimit(large ? nil : 2)
                    if let line {
                        Text(line).font(.footnote).foregroundStyle(.secondary)
                    }
                    ClubBadges(visibility: nil, steward: steward, domain: domain).padding(.top, 2)
                }
            }
            // The name and its line take the room first; the control stays one line at the trailing edge.
            .frame(maxWidth: .infinity, alignment: .leading)
            .layoutPriority(1)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(spoken.map { Text($0) } ?? Text(verbatim: club.displayName))
            trailing().fixedSize()
        }
    }
}

/// A club's badges, in the one order every club header shows them: its `visibility`, an approved steward's "Steward of 14 trails", its
/// verified `domain` and the identity `marks`. Wrapping, so a badge moves under the others rather than being squeezed beside them; nothing when there are none.
struct ClubBadges: View {
    let visibility: (any AppText)?
    let steward: (any AppText)?
    let domain: String?
    var organizationClass: String?
    /// The club page's verified, paused and Name reserved chips (identity/outside-verifications, identity/reserved-names), whose
    /// verified sheet names `name`.
    var marks: IdentityMarks?
    var name = ""
    /// Opens whoever wrote a vouch, from the verified sheet (clubs/delegated-verification).
    var onOpen: ((String, Bool) -> Void)?

    var body: some View {
        if visibility != nil || steward != nil || domain != nil || marks?.showsAny == true {
            FlowRow(spacing: 6, lineSpacing: 4) {
                if let visibility { MarkBadge(text: visibility) }
                if let steward { MarkBadge(text: steward) }
                if let domain { DomainBadge(domain: domain, organizationClass: organizationClass) }
                if let marks { IdentityMarkBadges(marks: marks, name: name, club: true, onOpen: onOpen) }
            }
        }
    }
}
