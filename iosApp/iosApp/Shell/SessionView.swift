import SwiftUI

/// A signed-in account: the tabs, or the one screen a leave shows in place of them (auth/leaving).
struct SessionView: View {
    let session: SessionHost

    var body: some View {
        // The flows followed here carry objects (`shownMode`, `shownTab`, `shown`): a flow's elements reach Swift only as objects, so a
        // flow of a Kotlin enum or list has a twin that wraps each value.
        Following(session.shownMode) { shown in
            switch shown.mode {
            // Not yet known whether a leave is recorded on this device: nothing, for the moment the database takes to answer.
            case .Unknown: Color(.systemGroupedBackground).ignoresSafeArea()
            case .Leaving: SingleScreen(record: session.leaving)
            // In a stack of its own, so the native page's title shows; a shared UI hides the stack's bar and draws its own.
            case .LeftElsewhere: NavigationStack { SingleScreen(record: session.leftElsewhere) }
            case .Open:
                // The athlete's units, for the native views that format stats (dev/shared-display-text).
                Following(session.shownUnits) { shown in
                    TabsView(session: session).environment(\.stats, Stats(units: shown.units))
                        // Route maps draw MapKit's live map in a session; previews and snapshots draw the line preview.
                        .environment(\.liveMaps, true)
                }
            }
        }
    }
}

/// The signed-in app: a navigation stack per tab. Kotlin owns which tab is chosen and what each stack holds; this shows them and reports
/// what the athlete did (ui/ios-native-shell). Feed, Clubs and You are the system's tabs, Search its search tab, drawn apart where the
/// system places it, and You the athlete's photo. The tab bar never minimizes, and from iOS 26.1 its bottom accessory is the feed's dusk
/// pill on Feed, or the recording on every tab while one runs (`FeedAccessory`, Kotlin's `ShellAccessory`). On an iPad the tabs are
/// sidebar-adaptable: the sidebar opens with Add activity, then the destinations, then Your clubs with their unread discussion counts,
/// which Kotlin reads only while a sidebar shows (`SessionHost.wantsSidebarClubs`).
private struct TabsView: View {
    let session: SessionHost
    /// The athlete's photo for You's tab, once loaded and drawn (`YouTabImages`).
    @State private var photo: YouTabImages?
    /// Whether the page on screen leaves the keyboard shortcuts on (`ShellCommands`).
    @State private var takesShortcuts = true
    @Environment(\.displayScale) private var scale
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.scenePhase) private var scenePhase

    /// Whether the tabs adapt to a sidebar: an iPad at its regular width. An iPhone keeps the plain tab bar.
    private var sidebar: Bool { UIDevice.current.userInterfaceIdiom == .pad && sizeClass == .regular }

    var body: some View {
        Following(session.shownTab) { shown in
            Following(session.shownRecording) { recording in
                Following(session.shownWeek) { week in
                    Following(session.shownClubs) { clubs in
                        Following(session.shownInbox) { inbox in
                            tabs(
                                chosen: shown.destination, week: week.week, recording: recording.recording,
                                clubs: sidebar ? clubs.clubs : [], inbox: inbox.counts)
                        }
                    }
                }
            }
        }
        .background {
            // The athlete's avatar, from their profile at the start and after each save (`SessionHost.shownAvatar`).
            Following(session.shownAvatar) { shown in
                Color.clear.task(id: AvatarKey(url: shown.url, scale: scale)) {
                    photo = YouTabImages(await YouTabImage.load(shown.url, scale: scale), scale: scale)
                }
            }
        }
        .focusedSceneValue(\.shellShortcuts, ShellShortcuts(enabled: takesShortcuts, run: { session.run(shortcut: $0) }))
        .onChange(of: sidebar, initial: true) { session.wantsSidebarClubs(wants: sidebar) }
        .onChange(of: scenePhase, initial: true) {
            // Inactive is a moment on the way to either, as under an alert or in the app switcher.
            if scenePhase != .inactive { session.inForeground(shown: scenePhase == .active) }
            if scenePhase == .active { session.reloadSidebarClubs() }
        }
    }

    private func tabs(
        chosen: TopLevelDestination, week: WeekSummary?, recording: RecordingPill?, clubs: [SidebarClub], inbox: InboxCounts
    ) -> some View {
        ShellTabs(
            destinations: session.tabs.map(\.destination), chosen: chosen, photo: photo, sidebar: sidebar, clubs: clubs, inbox: inbox,
            accessory: FeedAccessory(
                week: week, recording: recording, add: { session.add(kind: $0) }, openRecording: { session.openRecording() },
                pause: { session.pauseRecording() }, resume: { session.resumeRecording() }),
            choose: { tab in
                // Choosing the tab already on screen reaches `select` too, which returns that tab to its first screen. A club in the
                // sidebar opens its page on Clubs, which Kotlin then chooses.
                switch tab {
                case .destination(let destination): session.select(destination: destination)
                case .club(let did): session.openClub(did: did)
                }
            },
            add: { session.add(kind: $0) }
        ) { destination in
            StackView(stack: session.stack(destination: destination), onScreen: destination == chosen) {
                takesShortcuts = session.takesShortcuts
            }
        }
    }
}

/// The tabs as the system draws them, around each destination's [content] (ui/ios-native-shell): Feed, Clubs and You as tabs, Search as
/// the search tab, You as the athlete's photo with the system's badge while their Inbox holds something, and with [sidebar] the iPad's sidebar, opening with Add activity and closing with Your
/// clubs and their unread counts (hidden with no clubs). From iOS 26.1 [accessory] is the tab bar's bottom accessory where Kotlin's
/// `ShellAccessory` shows it. `SessionView` draws it over the session; the gallery and snapshots over samples.
struct ShellTabs<Content: View>: View {
    /// The tabs, in Kotlin's order (`SessionHost.tabs`).
    let destinations: [TopLevelDestination]
    let chosen: TopLevelDestination
    /// You's photo, drawn once (`YouTabImages`).
    let photo: YouTabImages?
    let sidebar: Bool
    let clubs: [SidebarClub]
    /// What the athlete's Inbox holds, which You's badge counts (ui/app-shell).
    let inbox: InboxCounts
    let accessory: FeedAccessory
    let choose: (ShellTab) -> Void
    let add: (ShellAddKind) -> Void
    @ViewBuilder let content: (TopLevelDestination) -> Content

    var body: some View {
        let recording = accessory.recording != nil
        TabView(selection: Binding(get: { ShellTab.destination(chosen) }, set: { choose($0) })) {
            // In Kotlin's order. No section: a section without a header shows an empty row with a collapse chevron in the sidebar.
            ForEach(destinations, id: \.self) { destination in
                Tab(value: ShellTab.destination(destination)) {
                    content(destination)
                } label: {
                    label(destination)
                }
                .badge(destination == .You ? InboxCountTexts.shared.text(counts: inbox).map { Text($0) } : nil)
                .accessibilityLabel(Text(destination.spoken(inbox: inbox)))
            }
            if sidebar && !clubs.isEmpty {
                TabSection {
                    ForEach(clubs, id: \.did) { club in
                        Tab(value: ShellTab.club(club.did)) {
                            // Never shown: choosing the club opens its page on Clubs.
                            Color.clear
                        } label: {
                            SidebarClubLabel(club: club)
                        }
                        .badge(club.unread.map { Int($0) } ?? 0)
                    }
                } header: {
                    Text(.clubsYours)
                }
                // The sidebar's alone: an upright iPad shows the top tab bar, where the section would be a tab of its own.
                .defaultVisibility(.hidden, for: .tabBar)
            }
        }
        .sidebarAdaptable(sidebar)
        .neverMinimizing()
        .tabViewSidebarHeader {
            // The phone and the iPad record; Record leads Add's choices.
            ShellAddMenu(canRecord: true, choose: add) {
                Label {
                    Text(ShellAddChoices.shared.label())
                } icon: {
                    Image(AppIcon.add)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .padding(.vertical, 6)
        }
        .feedAccessory(shows: ShellAccessory.shared.shows(tab: chosen, recording: recording), accessory: accessory)
        .environment(
            \.feedPillShows, FeedAccessoryAvailability.feedPillShows(supported: FeedAccessoryAvailability.supported, recording: recording))
    }

    @ViewBuilder private func label(_ destination: TopLevelDestination) -> some View {
        if destination == .You {
            YouTabLabel(title: destination.title, images: photo, selected: chosen == .You)
        } else {
            Label {
                Text(destination.title)
            } icon: {
                Image(destination.icon)
            }
        }
    }
}

/// What the tab view chooses between: a destination's tab, or a club in the iPad sidebar's Your clubs.
enum ShellTab: Hashable {
    case destination(TopLevelDestination)
    case club(String)
}

extension View {
    /// Tabs that adapt to a sidebar, on an iPad only: an iPhone keeps the plain tab bar.
    @ViewBuilder fileprivate func sidebarAdaptable(_ on: Bool) -> some View {
        if on { tabViewStyle(.sidebarAdaptable) } else { self }
    }

    /// The tab bar keeps its full size on scroll (iOS 26), so the accessory is never folded inline.
    @ViewBuilder fileprivate func neverMinimizing() -> some View {
        if #available(iOS 26.0, *) { tabBarMinimizeBehavior(.never) } else { self }
    }

    /// The feed's accessory (`FeedAccessory`) as the tab bar's bottom accessory, from iOS 26.1, whose `isEnabled` overload draws no empty
    /// capsule while it's off. Before it, nothing: the feed's bar keeps Add.
    @ViewBuilder fileprivate func feedAccessory(shows: Bool, accessory: FeedAccessory) -> some View {
        if #available(iOS 26.1, *) {
            tabViewBottomAccessory(isEnabled: shows) { accessory }
        } else {
            self
        }
    }
}

/// What You's tab photo is drawn from: loaded and drawn again only when one of these changes.
private struct AvatarKey: Hashable {
    let url: String?
    let scale: CGFloat
}

/// One tab's screens, in a navigation stack whose path follows the Kotlin stack (see `StackPath`). The stack tells Kotlin how wide it is,
/// and Kotlin says when Settings shows beside its page (`shown.split`): the path then ends at Settings, whose destination draws the page
/// in a second column (ui/settings-layout). A page left while it had a sheet up takes the sheet with it (`closingSheets`).
private struct StackView: View {
    let stack: TabStack
    /// Whether this is the tab on screen.
    let onScreen: Bool
    /// Called when the page on screen changes.
    let pageChanged: () -> Void

    var body: some View {
        Following(stack.shown) { shown in
            let pushed = shown.pushed
            let top = onScreen ? pushed.last?.key : nil
            PagesStack(stack: stack, pushed: pushed) {
                // The first record is the stack's root. It changes only when the stack is replaced, and then the view is new too.
                ScreenView(record: pushed[0])
                    .environment(\.tabRoot, true)
                    .id(pushed[0].key)
                    .navigationDestination(for: StackEntry.self) { entry in
                        // Each record is a view of its own. A hidden tab whose stack changes under it (a link that goes back and opens
                        // another page there, ui/deep-links) gets one replace from SwiftUI, which would otherwise reuse the old page's
                        // view, still following the record that left.
                        StackDestination(record: entry.record, stack: stack).id(entry.record.key)
                    }
            }
            .onGeometryChange(for: CGSize.self) {
                $0.size
            } action: {
                stack.setSize(width: Double($0.width), height: Double($0.height))
            }
            .environment(\.topPageKey, top ?? "")
            .closingSheets(whenLeaving: top)
            .onChange(of: top, initial: true) { _, top in
                if top != nil { pageChanged() }
            }
        }
    }
}

/// The navigation stack of [pushed]'s records over [root]. It follows them through a path of its own, so a page a link replaces is closed
/// before the next one opens (`StackPath.stop`).
private struct PagesStack<Root: View>: View {
    let stack: TabStack
    let pushed: [HostRecord]
    @ViewBuilder let root: () -> Root

    @State private var path: [StackEntry] = []
    /// The page waiting for the one it replaces to close.
    @State private var opening: Task<Void, Never>?

    var body: some View {
        let next = pushed.dropFirst().map(StackEntry.init)
        NavigationStack(path: Binding(get: { path }, set: { goBack(to: $0) })) { root() }
            .onChange(of: next, initial: true) { follow() }
    }

    /// Goes to the pages Kotlin holds now, not the ones just drawn: it closes a page and opens the next in one go (a link, a saved form
    /// opening what it saved), each a change of its own here, and a page opened while the one before is still closing is lost.
    private func follow() {
        // The page that waits opens on its own, with whatever Kotlin holds by then.
        guard opening == nil else { return }
        let next = stack.shown.value.pushed.dropFirst().map(StackEntry.init)
        guard let stop = StackPath.stop(from: path.map(\.record.key), to: next.map(\.record.key)) else {
            if path != next { path = next }
            return
        }
        var still = Transaction()
        still.disablesAnimations = true
        withTransaction(still) { path = Array(next.prefix(stop)) }
        opening = Task {
            // The bar settles on the page left before the next one opens.
            try? await Task.sleep(for: .milliseconds(100))
            opening = nil
            follow()
        }
    }

    /// What SwiftUI writes when the athlete goes back. Shortening to a record also closes the pages drawn beside it, which Kotlin holds
    /// above it.
    private func goBack(to newPath: [StackEntry]) {
        guard newPath != path, let size = StackPath.size(afterWriting: newPath.map(\.record.key), over: pushed.map(\.key)) else { return }
        path = newPath
        stack.popTo(size: Int32(size))
    }
}

/// A pushed record's screen. A record that can show a page beside it (Settings, which Kotlin marks with a `paneDefault`) is laid out
/// in columns, and follows the stack itself to know which page: a destination already pushed isn't rebuilt when the stack changes.
private struct StackDestination: View {
    let record: HostRecord
    let stack: TabStack

    var body: some View {
        if record.paneDefault == nil {
            ScreenView(record: record)
        } else {
            Following(stack.shown) { shown in
                // Only the Settings on top of the stack is beside a page; one further down is covered and draws as a list.
                let split = shown.split.flatMap { $0.settings.key == record.key ? $0 : nil }
                SettingsColumns(
                    list: {
                        ScreenView(record: record)
                            .environment(\.settingsLayout, split.map { SettingsLayout(pane: $0.pane) } ?? .single)
                    },
                    // A page replaces the one before it: each record's screen is its own view.
                    page: split.map { ScreenView(record: $0.page, inPane: true).id($0.page.key) })
            }
        }
    }
}

/// A record as an element of a navigation path. It carries the record, so a screen sliding away after Kotlin removed it from the stack
/// still has what it draws.
private struct StackEntry: Hashable {
    let record: HostRecord

    static func == (lhs: StackEntry, rhs: StackEntry) -> Bool {
        lhs.record.key == rhs.record.key
    }

    func hash(into hasher: inout Hasher) {
        hasher.combine(record.key)
    }
}

/// A club's row in the iPad sidebar's Your clubs: its logo, or its initial on its colour until the logo loads or with none, and its name.
/// A tab's label takes only an image, so the logo is drawn into a `UIImage` first (`YouTabImage`'s way), once per logo, look and scale
/// rather than on every pass of the body (a badge's count changing redraws it).
private struct SidebarClubLabel: View {
    let club: SidebarClub
    @State private var logo: UIImage?
    @State private var drawn: UIImage?
    @Environment(\.displayScale) private var scale
    @Environment(\.colorScheme) private var scheme

    var body: some View {
        Label {
            Text(verbatim: club.name)
        } icon: {
            if let drawn {
                Image(uiImage: drawn).id(scheme)
            } else {
                Image(AppIcon.clubs)
            }
        }
        .task(id: club.avatar) { logo = await YouTabImage.load(club.avatar, scale: scale) }
        .onChange(of: DrawKey(logo: logo, scheme: scheme, scale: scale, name: club.name), initial: true) { drawn = render() }
    }

    /// What the drawn image depends on.
    private struct DrawKey: Equatable {
        let logo: UIImage?
        let scheme: ColorScheme
        let scale: CGFloat
        let name: String
    }

    private func render() -> UIImage? {
        let size = YouTabImage.size
        let content = Group {
            if let logo {
                Image(uiImage: logo).resizable().scaledToFill().frame(width: size, height: size).clipShape(ClubAvatar.shape(size))
            } else {
                ClubAvatar(did: club.did, name: club.name, avatar: nil, size: size)
            }
        }
        .environment(\.colorScheme, scheme)
        return YouTabImage.render(content, scale: scale)
    }
}

extension TopLevelDestination {
    /// The tab's icon, as the shared design system names it; the tab bar fills the chosen one itself.
    var icon: AppIcon {
        switch self {
        case .Feed: .feed
        case .Explore: .explore
        case .Clubs: .clubs
        case .You: .you
        }
    }
}
