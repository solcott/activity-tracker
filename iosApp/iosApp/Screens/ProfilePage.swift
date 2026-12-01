import SwiftUI

/// An athlete's profile (graph/follow-requests, graph/blocks, graph/mutes), drawn from the states `ProfilePresenter` publishes: who they
/// are (avatar, name over handle, Follows you and Approves followers), the labels' notices, bio and sports, the counts with their figures
/// leading (followers and following open their lists), one row of actions (the athlete's own entries, Follow, Unblock or the Bluesky
/// note), the About card of the details the viewer may see (on the athlete's own profile, each non-public one marked with who may), and
/// their activities as native cards, loaded on their own below. From a regular width of 840 points the header sits in a 400-point pane
/// beside the list, as the shared page lays it out. Settings sits in the bar on the athlete's own profile, and a menu with Mute and Block
/// on anyone else's. Every word and condition is Kotlin's (`ProfileTexts`, `ProfileState`), shared with the Compose page.
///
/// The Activities and Posts choice sits under the actions, and Posts lists native post cards (`ProfilePosts`, ios-native-post-card), with
/// the quote sheet. The menu's Report opens the native report sheet (`reporting(_:)`, ios-native-report-sheet). Named `ProfilePage`
/// because `ProfileView` is the lexicon's.
struct ProfilePage: View {
    let state: ProfileState
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var confirmingBlock = false

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadProfile, retry: retry) {
            if let profile = state.profile {
                list(profile)
            }
        }
        .pageTitle(Text(ProfileTexts.shared.title(profile: state.profile))) { barActions }
        .alert(
            Text(ProfileTexts.shared.blockConfirmTitle(name: blockName)),
            isPresented: $confirmingBlock
        ) {
            Button(role: .destructive) {
                send(ProfileEvent.ToggleBlock.shared)
            } label: {
                Text(ProfileTexts.shared.block(blocking: false))
            }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(ProfileTexts.shared.blockConfirmMessage)
        }
        .quoteSheet(state.quote)
        .reporting(state.reporting)
    }

    @ViewBuilder private func list(_ profile: ProfileView) -> some View {
        GeometryReader { geometry in
            if sizeClass == .regular && geometry.size.width >= 840 {
                HStack(spacing: 0) {
                    List { header(profile) }
                        .listStyle(.insetGrouped)
                        .cardSpacing()
                        .frame(width: 400)
                    Divider()
                    List { lists }
                        .listStyle(.insetGrouped)
                        .cardSpacing()
                        .frame(maxWidth: 720)
                }
                .frame(maxWidth: .infinity)
            } else {
                List {
                    header(profile)
                    lists
                }
                .listStyle(.insetGrouped)
                .cardSpacing()
            }
        }
    }

    /// The header's sections: the refresh and an action's failure, who the athlete is, the counts, the actions and the About card.
    @ViewBuilder private func header(_ profile: ProfileView) -> some View {
        // The activities show their own refresh below; the header's progress shows here only when they don't.
        RefreshStatusView(state: state.content, errorKind: .LoadProfile, showsProgress: state.blocking, retry: retry)
            .listStatusRow()
        if let error = state.error {
            ErrorMessage(error, layout: .row).listStatusRow()
        }
        Section {
            ProfileHeader(state: state, profile: profile)
            ProfileCounts(state: state, send: send)
        }
        actions
        ProfileAbout(state: state)
    }

    /// The Activities and Posts choice and the chosen list.
    @ViewBuilder private var lists: some View {
        ProfileTabPicker(state: state, send: send)
        if state.tab == .Posts {
            ProfilePosts(state: state, send: send)
        } else {
            activities
        }
    }

    // MARK: Actions

    @ViewBuilder private var actions: some View {
        switch state.actions {
        case .Own:
            Section {
                ForEach(Array(ProfileTexts.shared.ownEntries(state: state).enumerated()), id: \.offset) { _, entry in
                    AppListRow(Text(entry.label)) { send(entry.event) }
                }
            }
        case .BlockedOnBluesky:
            Text(ProfileTexts.shared.blockedOnBluesky)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .listStatusRow()
        case .Unblock:
            // A blocked athlete's follows don't count: Unblock is the one thing to do here.
            AppSecondaryButton(ProfileTexts.shared.block(blocking: true)) { send(ProfileEvent.ToggleBlock.shared) }
                .frame(maxWidth: .infinity)
                .listStatusRow()
        case .Follow:
            followButton.frame(maxWidth: .infinity).listStatusRow()
        }
    }

    /// Follow, Following or Requested, filled only while the viewer has no follow; busy, with a spinner, while one is written.
    private var followButton: some View {
        let label = ProfileTexts.shared.follow(label: state.followLabel)
        let toggle = { send(ProfileEvent.ToggleFollow.shared) }
        return HStack(spacing: 8) {
            if state.followPending {
                AppProgress(small: true)
            }
            if state.followPrimary {
                AppButton(label, action: toggle)
            } else {
                AppSecondaryButton(label, action: toggle)
            }
        }
        .disabled(state.followPending)
    }

    @ViewBuilder private var barActions: some View {
        if state.isSelf {
            AppIconButton(.settings, label: .profileSettings) { send(ProfileEvent.OpenSettings.shared) }
        } else if state.profile != nil {
            Menu {
                Button {
                    send(ProfileEvent.ToggleMute.shared)
                } label: {
                    Text(ProfileTexts.shared.mute(muting: state.muting))
                }
                if state.offersBlock {
                    if state.blocking {
                        Button {
                            send(ProfileEvent.ToggleBlock.shared)
                        } label: {
                            Text(ProfileTexts.shared.block(blocking: true))
                        }
                    } else {
                        // Blocking asks first, saying they won't be told; unblocking doesn't.
                        Button(role: .destructive) {
                            confirmingBlock = true
                        } label: {
                            Text(ProfileTexts.shared.block(blocking: false))
                        }
                    }
                }
                // Kept on a profile the viewer blocks, which has nothing else to report from (moderation/reports).
                if let report = state.reportEvent(authorName: AppStrings.string(blockName)) {
                    Button {
                        state.reporting.eventSink(report)
                    } label: {
                        Text(ReportTexts.shared.menuEntry)
                    }
                }
            } label: {
                AppIconLabel(.more)
            }
            .accessibilityLabel(Text(ProfileTexts.shared.more))
        }
    }

    /// The athlete as the confirmation names them: their name, or their handle.
    private var blockName: any AppText {
        state.profile.map { ProfileTexts.shared.name(profile: $0) } ?? ProfileTexts.shared.title(profile: nil)
    }

    // MARK: Activities

    @ViewBuilder private var activities: some View {
        if state.activitiesHidden {
            // Reached by link only: the athlete is left out of lists, so their activities wait behind a warning.
            Section {
                HiddenNotice { state.revealed.eventSink(state.hiddenKey) }
            }
        } else if state.showsActivities {
            RefreshStatusView(state: state.activities, errorKind: .LoadActivities, retry: retry).listStatusRow()
            ForEach(state.activityList.elements(as: ActivityView.self), id: \.uri.value) { activity in
                Section { card(activity) }
            }
            if state.activitiesEmpty {
                EmptyMessage(ProfileTexts.shared.activitiesEmpty).listStatusRow()
            }
        }
    }

    private func card(_ activity: ActivityView) -> some View {
        ActivityCardView(
            activity: activity,
            viewerDid: state.viewerDid,
            revealed: state.revealed,
            authorClickable: false
        ) { send(ProfileEvent.Activity(event: $0)) }
    }

    private func retry() {
        send(ProfileEvent.Retry.shared)
    }

    private func send(_ event: any ProfileEvent) {
        state.eventSink(event)
    }
}

/// A profile's header: the avatar beside the athlete's name over their handle and the badges saying what's between you, the labels'
/// notices, the bio and the sports they list.
struct ProfileHeader: View {
    let state: ProfileState
    let profile: ProfileView

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 16) {
                avatar
                VStack(alignment: .leading, spacing: 2) {
                    Text(ProfileTexts.shared.title(profile: profile)).font(.title2.weight(.semibold))
                    // The handle repeats the name when there's no display name; it then says nothing new.
                    if profile.displayName != nil {
                        Text(LabelText.shared.handle(handle: profile.handle.value))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    badges.padding(.top, 4)
                }
            }
            notices
            if let bio = state.bio {
                Text(verbatim: bio)
            }
            sports
        }
        .padding(.vertical, 6)
    }

    /// The avatar, blurred under its label until tapped, which reveals it as the shared avatar does.
    @ViewBuilder private var avatar: some View {
        let picture = Avatar(url: profile.avatar, name: AppStrings.string(ProfileTexts.shared.title(profile: profile)), size: 80)
        if let blur = state.avatarBlur, profile.avatar != nil {
            Button {
                state.revealed.eventSink(profile.did.value)
            } label: {
                picture.blur(radius: 12).clipShape(Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(ModerationTexts.shared.blur(reason: blur)))
        } else {
            picture
        }
    }

    @ViewBuilder private var badges: some View {
        if state.followsYou || state.approvesFollowers {
            FlowRow(spacing: 6, lineSpacing: 6) {
                if state.followsYou {
                    ProfileBadge(text: ProfileTexts.shared.followsYou, icon: nil)
                }
                if state.approvesFollowers {
                    ProfileBadge(text: ProfileTexts.shared.approvesFollowers, icon: .lock)
                }
            }
        }
    }

    @ViewBuilder private var notices: some View {
        let notices = state.notices()
        if !notices.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                ForEach(Array(notices.enumerated()), id: \.offset) { _, notice in
                    NoticeChip(notice: notice)
                }
            }
        }
    }

    /// The sports the athlete lists, each its icon and name in a hairline capsule; nothing when they list none.
    @ViewBuilder private var sports: some View {
        let sports = state.sports
        if !sports.isEmpty {
            FlowRow(spacing: 8, lineSpacing: 8) {
                ForEach(Array(sports.enumerated()), id: \.offset) { _, sport in
                    HStack(spacing: 6) {
                        SportIcon(sport.type, size: 18).foregroundStyle(.secondary)
                        Text(sport.label).font(.subheadline)
                    }
                    .padding(.leading, 10)
                    .padding(.trailing, 12)
                    .padding(.vertical, 6)
                    .overlay(Capsule().strokeBorder(Color(uiColor: .separator)))
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }
}

/// A small tonal label about the athlete: "Follows you", or a lock and "Approves followers".
struct ProfileBadge: View {
    let text: any AppText
    let icon: AppIcon?

    var body: some View {
        HStack(spacing: 4) {
            if let icon {
                Image(icon).imageScale(.small)
            }
            Text(text)
        }
        .font(.caption.weight(.medium))
        .foregroundStyle(.secondary)
        .padding(.horizontal, 8)
        .padding(.vertical, 3)
        .background(Color(uiColor: .tertiarySystemFill), in: RoundedRectangle(cornerRadius: 6))
    }
}

/// The counts in three equal columns, each figure set larger and heavier than its label (numbers lead); followers and following open
/// their lists.
struct ProfileCounts: View {
    let state: ProfileState
    let send: (any ProfileEvent) -> Void

    var body: some View {
        let counts = state.counts
        HStack(spacing: 0) {
            ForEach(Array(counts.enumerated()), id: \.offset) { index, count in
                if index > 0 {
                    Divider().frame(height: 32)
                }
                cell(count)
            }
        }
        // Borderless, so each count takes only its own tap in the list row.
        .buttonStyle(.borderless)
    }

    @ViewBuilder private func cell(_ count: ProfileCount) -> some View {
        let figures = VStack(spacing: 2) {
            // The system's label colours, not the button's tint: the figures lead, and tapping a count is the row's affordance.
            Text(count.figure).font(.title3.weight(.semibold)).foregroundStyle(Color(uiColor: .label))
            Text(count.label).font(.footnote).foregroundStyle(Color(uiColor: .secondaryLabel))
        }
        .frame(maxWidth: .infinity, minHeight: 44)
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
        if let event = count.event {
            Button {
                send(event)
            } label: {
                figures
            }
        } else {
            figures
        }
    }
}

/// The About card: a row per detail the viewer may see, its label leading and value trailing, and on the athlete's own profile who may
/// see each non-public one under its value, with a note under the card.
struct ProfileAbout: View {
    let state: ProfileState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats

    var body: some View {
        let country = state.profile?.details?.location?.country.flatMap { CountryNames.name(of: $0) }
        let rows = state.aboutRows(now: clock.now, units: stats.units, countryName: country)
        if !rows.isEmpty {
            Section {
                ForEach(Array(rows.enumerated()), id: \.offset) { _, fact in
                    row(fact)
                }
            } header: {
                Text(ProfileTexts.shared.about)
            } footer: {
                if rows.contains(where: { $0.audience != nil }) {
                    Text(ProfileTexts.shared.aboutOwnNote)
                }
            }
        }
    }

    /// One row, laid out as edit profile's detail strips: the label over the value, and on the athlete's own profile who may see it.
    private func row(_ fact: ProfileFact) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(fact.label)
                Text(fact.value).font(.subheadline).foregroundStyle(.secondary)
            }
            Spacer(minLength: 8)
            if let audience = fact.audience {
                AudienceMark(audience: audience, description: fact.audienceDescription, isPublic: fact.audiencePublic)
            }
        }
        .accessibilityElement(children: .combine)
    }
}

/// Who may see a detail, as the athlete's own views mark it: a globe and "Public", or a lock and "Followers", "Mutuals" or "Only me".
/// The word sits in a stack as wide as the widest mark's, so the icons line up. The description ("Visible to: Followers") stands for the
/// visible word, so VoiceOver reads it once.
struct AudienceMark: View {
    let audience: any AppText
    let description: (any AppText)?
    let isPublic: Bool

    var body: some View {
        HStack(spacing: 3) {
            Image(isPublic ? AppIcon.public : AppIcon.lock).imageScale(.small)
            // As wide as the widest mark's word, so down a list the icons line up in one column and the words start at the same edge.
            ZStack(alignment: .leading) {
                ForEach(Array(ProfileTexts.shared.audienceMarks.enumerated()), id: \.offset) { _, mark in
                    Text(mark).hidden()
                }
                Text(audience)
            }
        }
        .font(.caption)
        .foregroundStyle(.secondary)
        .fixedSize()
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(description.map { Text($0) } ?? Text(audience))
    }
}

/// A hidden athlete's activities, collapsed behind the shared warning until the viewer chooses to see them.
struct HiddenNotice: View {
    let show: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(.labelHiddenTitle).font(.headline)
            Text(.labelHiddenMessage).font(.subheadline)
            AppSecondaryButton(.labelHiddenShow, small: true, action: show)
        }
        .padding(.vertical, 4)
    }
}

#if DEBUG
    #Preview("Profile") {
        SamplePages(Samples.profile) { state in NavigationStack { ProfilePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }

    #Preview("Follow, block, own and labels") {
        SamplePages(Samples.profileVariants) { state in NavigationStack { ProfilePage(state: state) } }
            .environment(\.clock, Samples.clock)
    }
#endif
