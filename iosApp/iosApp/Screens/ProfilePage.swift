import SwiftUI

/// An athlete's profile (graph/follow-requests, graph/blocks, graph/mutes), drawn from the states `ProfilePresenter` publishes: who they
/// are (avatar, name over handle, Follows you and Approves followers), the labels' notices, bio and sports, the counts with their figures
/// leading (followers and following open their lists), one row of actions (the athlete's own entries, Follow, Unblock or the Bluesky
/// note), the About card of the details the viewer may see (on the athlete's own profile, each non-public one marked with who may), and
/// their activities as native cards, loaded on their own below, all on the open page (`openPage`). Once a side pane fits (`SidePane`) the header sits in a 400-point pane
/// beside the list, as the shared page lays it out. Settings sits in the bar on the athlete's own profile, and a menu with Mute and Block
/// on anyone else's. Every word and condition is Kotlin's (`ProfileTexts`, `ProfileState`), shared with the Compose page.
///
/// The Activities and Posts choice sits under the actions, and Posts lists native post cards (`ProfilePosts`, ios-native-post-card), with
/// the quote sheet. The menu's Report opens the native report sheet (`reporting(_:)`, ios-native-report-sheet). Named `ProfilePage`
/// because `ProfileView` is the lexicon's.
struct ProfilePage: View {
    let state: ProfileState
    @State private var confirmingBlock = false
    /// The You tab's first page opens in the sky with the athlete's photo on its edge (ui/phone-sky).
    @Environment(\.tabRoot) private var inSky
    @State private var sky = TabSky()
    /// The name under the sky, whose place the bar's title takes once it has scrolled away.
    @State private var headline = ListHeadline()
    @State private var wide = false

    var body: some View {
        VStack(spacing: 0) {
            // The scene is there from the start, and the photo comes to stand on it.
            if inSky, state.profile == nil { plainSky }
            ContentStateView(state.content, errorKind: .LoadProfile, retry: retry) {
                if let profile = state.profile {
                    list(profile)
                }
            }
        }
        .tabSky(sky, shows: inSky, ground: Color(.systemBackground))
        // In the sky the page names itself under the photo, so the bar's title waits until that has scrolled away.
        .pageTitle(
            Text(ProfileTexts.shared.title(profile: state.profile)), titleShown: !inSky || sky.titleGone, onSky: inSky
        ) { barActions }
        .onGeometryChange(for: Bool.self) {
            SidePane.fits($0.size)
        } action: {
            wide = $0
        }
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
        SidePaneReader { wide in
            if wide {
                VStack(spacing: 0) {
                    // One sky over both columns, with the photo beside the name under it.
                    if inSky { plainSky }
                    SidePaneStack(divided: false) {
                        List { header(profile) }.openPage(edges: OpenEdges())
                    } main: {
                        List { lists(top: 12) }.openPage()
                    }
                }
            } else {
                List {
                    if inSky { skyRow(profile) }
                    header(profile)
                    lists()
                }
                .openPage()
                .listHeadlineTitle($sky.titleGone, headline)
            }
        }
    }

    private var plainSky: some View {
        TabSkyScene(sky: sky, title: nil, height: 88)
    }

    /// The default ranges with the photo standing on their foot, ringed in the page's own colour.
    private func skyRow(_ profile: ProfileView) -> some View {
        TabSkyRow { inset in
            plainSky.overlay(alignment: .bottomLeading) {
                ProfileAvatar(state: state, profile: profile)
                    // In the page's ink, not the sky's.
                    .foregroundStyle(Color.primary)
                    .padding(4)
                    .background(Color(.systemBackground), in: Circle())
                    // The photo starts where the text does, its ring outside it.
                    .padding(.leading, inset - 4)
                    .offset(y: 44)
            }
            // The photo's lower half, which stands under the sky.
            .padding(.bottom, 44)
        }
    }

    /// The header's sections: the refresh and an action's failure, who the athlete is, the counts, the actions and the About card.
    @ViewBuilder private func header(_ profile: ProfileView) -> some View {
        // The activities show their own refresh below; the header's progress shows here only when they don't.
        RefreshStatusView(state: state.content, errorKind: .LoadProfile, showsProgress: state.blocking, retry: retry)
            .listStatusRow()
        ListErrorRow(state.error)
        if let organization = state.organization {
            // An organization's page has a header of its own (clubs/organization-accounts).
            OpenGroup(top: headerTop) {
                OrganizationHeader(state: state, profile: profile, organization: organization, photoInSky: inSky && !wide)
                    .onGeometryChange(for: CGFloat.self) {
                        $0.frame(in: .global).minY + 40
                    } action: {
                        headline.placed(maxY: $0)
                    }
                    .openQuiet()
                ProfileCounts(state: state, send: send)
            }
            OrganizationSections(state: state, organization: organization)
            actions
        } else {
            athleteHeader(profile)
        }
    }

    /// An athlete's header: who they are, the counts, Follow on anyone else's, their goals and climbing, the athlete's own entries and the About card.
    @ViewBuilder private func athleteHeader(_ profile: ProfileView) -> some View {
        OpenGroup(top: headerTop) {
            ProfileHeader(state: state, profile: profile, photoInSky: inSky && !wide)
                .onGeometryChange(for: CGFloat.self) {
                    $0.frame(in: .global).minY + 40
                } action: {
                    headline.placed(maxY: $0)
                }
                .openQuiet()
            ProfileCounts(state: state, send: send)
        }
        // Follow sits by the counts it changes; the athlete's own entries come after what the page shows.
        let own = state.actions == .Own
        if !own { actions }
        if state.goals.showsAny {
            ProfileGoalsCard(
                goals: state.goals, onAll: { send(ProfileEvent.OpenGoals.shared) }, onGoal: { send(ProfileEvent.OpenGoal(uri: $0)) })
        }
        // The athlete's climbing, after the Goals card (climbing/route-ticks).
        if state.showsClimbing {
            ProfileClimbingCard(state: state) { send(ProfileEvent.OpenClimbing.shared) }
        }
        if own { actions }
        ProfileAbout(state: state)
    }

    /// The page's tabs (an athlete's Activities and Posts, an organization's Updates and Posts, a race organizer's Races) and the chosen list.
    @ViewBuilder private func lists(top: CGFloat = PageRhythm.groupGap) -> some View {
        ProfileTabPicker(state: state, top: top, send: send)
        switch state.shownTab {
        case .Posts: ProfilePosts(state: state, send: send)
        case .Updates: OrganizationUpdatesSection(state: state)
        case .Members:
            VouchedOrganizationRows(
                members: state.members, retry: { send(ProfileEvent.RetryMembers.shared) },
                loadMore: { send(ProfileEvent.LoadMoreMembers.shared) },
                open: { send(ProfileEvent.OpenOrganization(did: $0, isClub: $1)) })
        case .Races: ProfileRaces(state: state, send: send)
        default: activities
        }
    }

    /// Over who it is: next to nothing under the photo on the sky's edge.
    private var headerTop: CGFloat { inSky && !wide ? 0 : 12 }

    // MARK: Actions

    @ViewBuilder private var actions: some View {
        switch state.actions {
        case .Own:
            OpenGroup {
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

    /// Share on every profile (ui/share-link), then Find athletes and Settings on the athlete's own, the More menu on anyone else's, and nothing more
    /// on a profile shared with someone who isn't signed in (profile/signed-out-profile).
    @ViewBuilder private var barActions: some View {
        ShareLinkButton(link: state.shareLink)
        if state.isSelf {
            AppIconButton(.findPeople, label: ProfileTexts.shared.findAthletes) { send(ProfileEvent.OpenFindAthletes.shared) }
            AppIconButton(.settings, label: .profileSettings) { send(ProfileEvent.OpenSettings.shared) }
        } else if state.profile != nil && state.offersMoreMenu {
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
            HiddenNotice { state.revealed.eventSink(state.hiddenKey) }.insetTile().openRow()
        } else if state.showsActivities {
            RefreshStatusView(state: state.activities, errorKind: .LoadActivities, retry: retry).listStatusRow()
            // Workouts other apps shared lead the athlete's own list with one way to bring them all in (feed/formy-adoption).
            if state.offersBringInAll {
                HStack(spacing: 12) {
                    Text(ProfileTexts.shared.bringInAll(count: state.sharedToBringIn))
                        .frame(maxWidth: .infinity, alignment: .leading)
                    AppTextButton(ProfileTexts.shared.bringInAllAction) { send(ProfileEvent.BringInAll.shared) }
                        .fixedSize()
                }
                .insetTile()
                .openRow(bottom: 16)
            }
            let shown = state.activityList.elements(as: ActivityView.self)
            ForEach(shown, id: \.uri.value) { activity in
                OpenItem(divided: activity.uri.value != shown.first?.uri.value) { card(activity) }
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

/// The avatar beside the name over the handle, with the details under them: the identity an athlete's header and an organization's
/// (`OrganizationHeader`) share.
struct ProfileIdentity<Picture: View, Details: View>: View {
    let profile: ProfileView
    let alignment: VerticalAlignment
    let picture: Picture
    let details: Details

    init(
        profile: ProfileView,
        alignment: VerticalAlignment = .center,
        @ViewBuilder picture: () -> Picture,
        @ViewBuilder details: () -> Details
    ) {
        self.profile = profile
        self.alignment = alignment
        self.picture = picture()
        self.details = details()
    }

    var body: some View {
        HStack(alignment: alignment, spacing: 16) {
            picture
            VStack(alignment: .leading, spacing: 2) {
                Text(ProfileTexts.shared.title(profile: profile)).font(.title2.weight(.semibold)).selectable()
                // The handle repeats the name when there's no display name; it then says nothing new.
                if profile.displayName != nil, let handle = LabelText.shared.handleLine(handle: profile.handle.value) {
                    Text(handle)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .selectable()
                }
                details
            }
        }
    }
}

/// A profile page's avatar, an athlete's or an organization's, blurred under its label until tapped, which reveals it as the shared avatar
/// does.
struct ProfileAvatar: View {
    let state: ProfileState
    let profile: ProfileView

    var body: some View {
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
}

/// The badges every profile's header shows under its name, an organization's too: its verifications, and whether it follows the viewer. For
/// a `FlowRow`, between the header's own.
struct ProfileMarkBadges: View {
    let state: ProfileState

    var body: some View {
        IdentityMarkBadges(
            marks: state.identityMarks,
            name: state.identityName,
            onOpen: { did, isClub in state.eventSink(ProfileEvent.OpenOrganization(did: did, isClub: isClub)) },
            onEditProfile: { state.eventSink(ProfileEvent.EditProfile.shared) }
        )
        if state.followsYou {
            MarkBadge(text: ProfileTexts.shared.followsYou)
        }
    }
}

/// A profile's header: the avatar beside the athlete's name over their handle and the badges saying what's between you, the labels'
/// notices, the bio and the sports they list.
struct ProfileHeader: View {
    let state: ProfileState
    let profile: ProfileView
    /// Whether the photo stands on the sky's edge over this card rather than beside the name.
    var photoInSky = false

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            ProfileIdentity(profile: profile) {
                if !photoInSky { ProfileAvatar(state: state, profile: profile) }
            } details: {
                badges.padding(.top, 4)
            }
            notices
            if let bio = state.bio {
                MentionedText(text: bio, selectable: true) { state.eventSink(ProfileEvent.OpenMention(target: $0)) }
            }
            sports
        }
        .padding(.vertical, 6)
    }

    @ViewBuilder private var badges: some View {
        if state.followsYou || state.approvesFollowers || state.identityMarks.showsAny {
            FlowRow(spacing: 6, lineSpacing: 6) {
                ProfileMarkBadges(state: state)
                if state.approvesFollowers {
                    MarkBadge(text: ProfileTexts.shared.approvesFollowers, icon: .lock)
                }
            }
        }
    }

    @ViewBuilder private var notices: some View {
        let notices = state.notices()
        if !notices.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                NoticeChips(notices: notices)
            }
        }
    }

    /// The sports the athlete lists, each its icon and name in a hairline capsule. With none, the owner sees Add sports, which opens Edit
    /// profile, and anyone else nothing (DESIGN.md "Read and edit").
    @ViewBuilder private var sports: some View {
        let sports = state.sports
        if state.offersAddSports {
            AddSportCapsule(ProfileTexts.shared.addSports) { state.eventSink(ProfileEvent.EditProfile.shared) }
                .buttonStyle(.plain)
        } else if !sports.isEmpty {
            FlowRow(spacing: 8, lineSpacing: 8) {
                ForEach(Array(sports.enumerated()), id: \.offset) { _, sport in
                    SportCapsule {
                        SportIcon(sport.type, size: 18).foregroundStyle(.secondary)
                        Text(sport.label)
                    }
                }
            }
        }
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
        // The system's label colours, not the button's tint: the figures lead, and tapping a count is the row's affordance.
        let figures = StatBlock(value: Text(count.figure), label: Text(count.label))
            .frame(maxWidth: .infinity, minHeight: 44)
            .contentShape(Rectangle())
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

/// The About group: a row per detail the viewer may see, its label leading and value trailing, and on the athlete's own profile who may
/// see each non-public one under its value, with a note under them.
struct ProfileAbout: View {
    let state: ProfileState
    @Environment(\.clock) private var clock
    @Environment(\.stats) private var stats
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let country = state.profile?.details?.location?.country.flatMap { CountryNames.name(of: $0) }
        let rows = state.aboutRows(now: clock.now, units: stats.units, countryName: country)
        if !rows.isEmpty {
            PageGroup {
                ForEach(Array(rows.enumerated()), id: \.offset) { _, fact in
                    row(fact)
                }
                if state.offersAddDetails {
                    AddRow(ProfileTexts.shared.addDetails) { state.eventSink(ProfileEvent.EditProfile.shared) }
                }
            } heading: {
                SectionHeader(Text(ProfileTexts.shared.about))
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
                // Two lines at most below the accessibility sizes, as edit profile's strip summaries (DESIGN.md "Read and edit").
                Text(fact.value).font(.subheadline).foregroundStyle(.secondary)
                    .lineLimit(typeSize.isAccessibilitySize ? nil : 2)
            }
            Spacer(minLength: 8)
            if let audience = fact.audience {
                AudienceMark(audience: audience, description: fact.audienceDescription, icon: fact.audienceIcon)
            }
        }
        .accessibilityElement(children: .combine)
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
