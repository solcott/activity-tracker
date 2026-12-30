import SwiftUI

/// The club page's header (clubs/club-page, DESIGN.md "Club header"), the same on every view and for every viewer: on the club's own
/// colour, its avatar and name, its sports, place and members on one muted line, its badges, then a member's figures for this week or
/// anyone else's `action`. The club's ridge closes it, or its cover photo stands alone: over the words on a phone, where the page draws it
/// behind this row (`ClubCoverBehind`), and beside them from 600 points. One list row, as wide as the list.
struct ClubHeaderView<Action: View>: View {
    let state: ClubState
    let club: ClubViewBasic
    let colors: ClubColors
    /// Where the words start and end, and whether a cover stands beside them.
    let edges: OpenEdges
    let beside: Bool
    /// Whether the page has a trailing column under it, which the cover then stands over.
    let paned: Bool
    /// How much of a phone's cover shows under the page's bar.
    let coverRoom: CGFloat
    let ridgeHeight: CGFloat
    @Binding var sunRisen: Bool
    var titlePlaced: (CGFloat) -> Void = { _ in }
    var placed: (CGFloat) -> Void = { _ in }
    @ViewBuilder let action: () -> Action

    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize
    @State private var coverFailed: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if let cover = state.cover {
                if beside {
                    BesidePicture(leading: edges.leading, trailing: edges.trailing, paned: paned, framed: true) {
                        words.padding(.vertical, BesidePicture.edge)
                        ClubCover(url: cover, colors: colors, maxSize: CGSize(width: 500, height: 360), failed: $coverFailed)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .modifier(CoverRead(name: club.displayName))
                    }
                    .background(colors.ground)
                } else {
                    Color.clear.frame(height: coverRoom).modifier(CoverRead(name: club.displayName))
                    inset.padding(.top, 18).padding(.bottom, 20).background(colors.ground)
                }
            } else {
                inset.padding(.top, beside ? BesidePicture.edge : 8).padding(.bottom, 4)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(colors.ground)
                ClubRidgeView(did: club.did.value, colors: colors, sunUp: state.eventToday, risen: $sunRisen)
                    .frame(height: ridgeHeight)
                    .background(colors.ground)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .onHeader(ground: colors.ground)
        .onGeometryChange(for: CGFloat.self) {
            $0.frame(in: .global).maxY
        } action: {
            placed($0)
        }
    }

    private var inset: some View {
        words.padding(.leading, edges.leading).padding(.trailing, edges.trailing)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var words: some View {
        VStack(alignment: .leading, spacing: 0) {
            identity
            badges
            figures
            // A member's is the bar's menu.
            if state.action != .Member { action().padding(.top, 16) }
        }
        .frame(maxWidth: CGFloat(LayoutSizes.shared.HEADER_WORDS_MAX_WIDTH), alignment: .leading)
    }

    /// The avatar beside the name and its line, or over them at accessibility text sizes.
    private var identity: some View {
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 10)) : AnyLayout(HStackLayout(alignment: .center, spacing: 14))
        return layout {
            // Its light tone in both appearances: the dark one is lost on the ground.
            ClubAvatar(club: club, size: 64).offHeader(.light)
            VStack(alignment: .leading, spacing: 3) {
                Text(verbatim: club.displayName).font(.title.bold()).accessibilityAddTraits(.isHeader).selectable()
                    .onGeometryChange(for: CGFloat.self) {
                        $0.frame(in: .global).maxY
                    } action: {
                        titlePlaced($0)
                    }
                if let line = ClubPageTexts.shared.headerLine(state: state) {
                    Text(line).font(.subheadline).foregroundStyle(.muted)
                }
            }
        }
    }

    /// The visibility badge, an approved steward's "Steward of 14 trails", its verified domain and its identity's chips (clubs/trail-stewards),
    /// then "Staff of Salt Lake County ✓ slco.gov" for a club linked to an organization account (clubs/organization-accounts).
    @ViewBuilder private var badges: some View {
        ClubBadges(
            visibility: ClubTexts.shared.visibility(club: club),
            steward: state.stewardBadge,
            domain: state.domain,
            organizationClass: state.organizationClass,
            marks: state.identityMarks,
            name: club.displayName,
            onOpen: { did, isClub in state.eventSink(ClubEvent.OpenOrganization(did: did, isClub: isClub)) }
        )
        .padding(.top, 10)
        if let staff = state.staffOf {
            Button {
                if let open = state.openStaffOf { state.eventSink(open) }
            } label: {
                FlowRow(spacing: 6, lineSpacing: 4) {
                    Text(staff).font(.subheadline).foregroundStyle(HeaderColors.ink).underline(state.openStaffOf != nil)
                    if let domain = state.staffOfDomain {
                        DomainBadge(domain: domain, organizationClass: state.staffOfClass)
                    }
                }
            }
            .buttonStyle(.plain)
            .disabled(state.openStaffOf == nil)
            .padding(.top, 10)
        }
    }

    /// This week's members, activities and distance, a step under the name; nothing for a visitor or when nothing counted.
    @ViewBuilder private var figures: some View {
        let shown =
            state.isMember
            ? ClubPageTexts.shared.weekFigures(total: state.week?.total, sport: state.week?.sport, units: stats.units)
                .elements(as: LabeledText.self) : []
        if !shown.isEmpty {
            VStack(alignment: .leading, spacing: 6) {
                Text(ClubPageTexts.shared.weekHeading).font(.footnote.weight(.semibold)).foregroundStyle(.muted)
                FigureRow(
                    figures: shown.map { FigureRow.Figure(value: Text($0.value), label: Text($0.label)) }, font: .title2,
                    ink: HeaderColors.ink, muted: HeaderColors.muted)
            }
            .padding(.top, 16)
        }
    }
}

/// The cover's place read as "Cover photo of Lone Peak Riders".
private struct CoverRead: ViewModifier {
    let name: String

    func body(content: Content) -> some View {
        content
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(ClubPageTexts.shared.coverDescription(name: name)))
            .accessibilityAddTraits(.isImage)
    }
}
