import SwiftUI

/// A club's page (clubs/club-page), drawn from the states `ClubPresenter` publishes: its cover and home-area mosaic, its avatar, name, sports and place, member count
/// and how to join, then About and Rules as cards, as the shared page lays them out (design D9). A club the AppView reads only in part
/// says so. What it says is Kotlin's (`ClubTexts`, `ClubState.accessNote`).
struct ClubPage: View {
    let state: ClubState

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadClub, retry: { send(ClubEvent.Retry.shared) }) {
            if let club = state.view {
                page(club)
            }
        }
        .navigationTitle(state.view?.basic.displayName ?? String(localized: .clubTitle))
        .navigationBarTitleDisplayMode(.inline)
    }

    private func page(_ club: ClubView) -> some View {
        let rules = state.rules.elements(as: ClubRuleView.self)
        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                RefreshStatusView(state: state.content, errorKind: .LoadClub) { send(ClubEvent.Retry.shared) }
                header(club.basic)
                if let note = state.accessNote {
                    Text(note).font(.footnote).foregroundStyle(.secondary).padding(.horizontal, 4)
                }
                if let about = state.about {
                    SectionHeader(.clubAbout)
                    AppCard { Text(about).frame(maxWidth: .infinity, alignment: .leading) }
                }
                if !rules.isEmpty {
                    SectionHeader(.clubRules)
                    AppCard {
                        VStack(alignment: .leading, spacing: 12) {
                            ForEach(Array(rules.enumerated()), id: \.offset) { index, rule in
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(verbatim: "\(index + 1). \(rule.title)").font(.subheadline.weight(.semibold))
                                    Text(rule.text).foregroundStyle(.secondary)
                                }
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }
            }
            .padding(16)
        }
        .background(Color(.systemGroupedBackground))
    }

    /// The cover and home-area mosaic with the avatar over its lower edge, then the name and the rest in a card; without a mosaic the
    /// avatar sits beside the name, as the shared header lays it out.
    private func header(_ club: ClubViewBasic) -> some View {
        let texts = ClubTexts.shared
        let mosaic = state.mosaic
        return VStack(alignment: .leading, spacing: 8) {
            if let mosaic {
                ClubHeaderMosaic(mosaic: mosaic)
                    .padding(.bottom, Self.avatarOverlap)
                    .overlay(alignment: .bottomLeading) {
                        Avatar(url: club.avatar, name: club.displayName, size: Self.avatarSize)
                            .overlay(Circle().stroke(Color(.systemBackground), lineWidth: 3))
                            .padding(.leading, 16)
                    }
            }
            AppCard {
                HStack(alignment: .top, spacing: 16) {
                    if mosaic == nil {
                        Avatar(url: club.avatar, name: club.displayName, size: Self.avatarSize)
                    }
                    VStack(alignment: .leading, spacing: 4) {
                        Text(club.displayName).font(.title2.weight(.semibold))
                        if let summary = texts.summary(club: club) {
                            Text(summary).foregroundStyle(.secondary)
                        }
                        Text(texts.members(club: club))
                        FlowRow(spacing: 6) {
                            if let role = texts.role(club: club) { MarkBadge(text: role) }
                            MarkBadge(text: texts.joinPolicy(club: club))
                            if let visibility = texts.visibility(club: club) { MarkBadge(text: visibility) }
                        }
                    }
                    Spacer(minLength: 0)
                }
            }
        }
    }

    private static let avatarSize: CGFloat = 64
    private static let avatarOverlap: CGFloat = 32

    private func send(_ event: any ClubEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Club") {
        SamplePages(Samples.club) { state in NavigationStack { ClubPage(state: state) } }
    }

    #Preview("Limited and private") {
        SamplePages(Samples.clubVariants) { state in NavigationStack { ClubPage(state: state) } }
    }
#endif
