#if DEBUG
    import SwiftUI

    /// The design system's pieces, each in the states it has: what their previews show and their snapshot tests compare
    /// (ui/ios-design-system, dev/ios-snapshot-tests).
    enum DesignGallery {
        static var buttons: some View {
            VStack(spacing: 16) {
                AppButton(.loginSignIn) {}
                AppButton(.loginSignIn) {}.disabled(true)
                AppSecondaryButton(.actionCancel) {}
                AppTextButton(.actionRetry) {}
                AppIconButton(.settings, label: .actionEdit) {}
                // A row's pair at the small size: a secondary action beside the main one.
                HStack(spacing: 8) {
                    AppSecondaryButton(.followRequestsDecline, small: true) {}
                    AppButton(.followRequestsApprove, small: true) {}
                }
            }
            .padding(24)
        }

        /// Buttons at the size of the controls around them: a choice's answers, the chosen one filled, a form's inline actions, and a
        /// destructive main action, filled red.
        static var choiceButtons: some View {
            VStack(spacing: 16) {
                HStack(spacing: 8) {
                    AppButton(.trailStillRight, filled: true, wide: true) {}
                    AppButton(.trailChanged, filled: false, wide: true) {}
                }
                HStack {
                    AppSecondaryButton(inline: .trimExactEarlier) {}
                    Spacer()
                    AppSecondaryButton(inline: .trimExactLater) {}
                }
                AppDestructiveButton(.leaveConfirm, wide: true) {}
            }
            .padding(24)
        }

        static var fields: some View {
            VStack(spacing: 16) {
                GalleryField(text: "alice.test")
                GalleryField(text: "", supportingText: "Your handle, without the @.")
                GalleryField(text: "twelve", supportingText: "Enter a number", isError: true)
            }
            .padding(24)
        }

        /// Form rows: text fields as rows (one marked wrong, one blank with a hint) and as several lines, and menu choices, one
        /// beside a label too long for its line.
        static var formRows: some View {
            Form {
                Section {
                    GalleryField(text: "Gravel bike", layout: .row)
                    GalleryField(text: "", layout: .row, supportingText: "Give your gear a name", isError: true)
                    GalleryField(text: "", layout: .row, hint: Text(.sportZonesDefault("190")))
                    AppPickerRow(
                        "Type", selection: .constant("bike"), options: ["bike", "shoes"],
                        optionLabel: { $0 == "bike" ? "Bike" : "Shoes" })
                    AppPickerRow(
                        name: "Gear", selection: .constant("self"), options: ["public", "self"],
                        optionLabel: { $0 == "public" ? "Public" : "Only me" }
                    ) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(verbatim: "Gear")
                            Text(verbatim: "The gear you used, with its name, kind and photo").font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                }
                Section {
                    GalleryField(text: "Bought used from a friend.\nNew chain in March.", layout: .multiline)
                }
            }
        }

        static var rows: some View {
            List {
                Section {
                    AppListRow(Text(verbatim: "Units"), summary: Text(verbatim: "Imperial"), icon: .settings, opens: {})
                    AppListRow(Text(verbatim: "Hide from leaderboards")) { Toggle(isOn: .constant(true)) { EmptyView() }.labelsHidden() }
                    AppListRow(Text(verbatim: "Version"), summary: Text(verbatim: "1.0"))
                    AppListRow(Text(verbatim: "Privacy zones"), summary: Text(verbatim: "2 zones"), selected: true, opens: {})
                    AddRow(.gearCollectionNew) {}
                    AddRowLabel(title: Text(.zonesAddSport), help: Text(.zonesSportsHelp))
                } header: {
                    Text(verbatim: "Settings")
                }
            }
        }

        /// Club rows (clubs/club-page): an owner's with its badge, a member's with none, a request marked Pending, and a ranked result.
        static var clubRows: some View {
            let clubs = ClubPackage.ClubPieceSamples.shared.rows.elements(as: ClubViewBasic.self)
            return List {
                ClubRow(club: clubs[0], kind: .Member) {}
                ClubRow(club: clubs[1], kind: .Member) {}
                ClubRow(club: clubs[2], kind: .Requested) {}
                ClubRow(club: clubs[0], kind: .Result, ranked: true) {}
            }
            .listStyle(.insetGrouped)
        }

        /// A club header's mosaic with its cover and home-area map, the cover alone, and the map alone.
        static var clubMosaics: some View {
            VStack(spacing: 16) {
                ForEach(Array(ClubPackage.ClubPieceSamples.shared.mosaics.elements(as: ClubMosaic.self).enumerated()), id: \.offset) {
                    ClubHeaderMosaic(mosaic: $0.element, height: 100)
                }
            }
            .padding(24)
        }

        /// Section headings: a group's title alone, with a line of help under it, and help alone over a section with no title.
        static var sectionHeaders: some View {
            List {
                Section {
                    AppListRow(Text(verbatim: "Heart rate"), summary: Text(verbatim: "Followers"))
                } header: {
                    SectionHeader(Text(verbatim: "Details"))
                }
                Section {
                    AppListRow(Text(verbatim: "Birthday"), summary: Text(verbatim: "Only me"))
                } header: {
                    SectionHeader(Text(verbatim: "About you"), help: Text(verbatim: "Who sees each detail, and what it holds"))
                }
                Section {
                    AppListRow(Text(verbatim: "Home"), summary: Text(verbatim: "200 m"))
                } header: {
                    SectionHeader(help: Text(verbatim: "Hides your route near places you choose"))
                }
            }
        }

        /// Choices ticked while chosen: one chosen, one not, and one with an icon and a second line at the row's wider spacing.
        static var checkRows: some View {
            List {
                Section {
                    AppCheckRow(checked: true) {
                    } label: {
                        Text(verbatim: "Commute bikes").foregroundStyle(.primary)
                    }
                    AppCheckRow(checked: false) {
                    } label: {
                        Text(verbatim: "Race day").foregroundStyle(.primary)
                    }
                    AppCheckRow(checked: true, spacing: 12) {
                    } label: {
                        SportIcon(KotlinActivityType(sport: "ride", subSport: nil)).foregroundStyle(.tint)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(verbatim: "Ride").foregroundStyle(.primary)
                            Text(verbatim: "Gravel ride").font(.footnote).foregroundStyle(.tint)
                        }
                    }
                } header: {
                    Text(verbatim: "Collections")
                }
            }
        }

        /// A page's header in a column beside another screen (`pageTitle` in a pane), with the rows that scroll under it.
        static var pageBar: some View {
            List {
                Section {
                    ForEach(1..<16) { AppListRow(Text(verbatim: "Row \($0)"), summary: Text(verbatim: "Followers")) }
                } header: {
                    Text(verbatim: "Who can see each detail")
                }
            }
            .pageTitle(Text(verbatim: "Segments & groups"))
            .environment(\.inPane, true)
        }

        /// The same page's header with actions at its trailing end.
        static var pageBarActions: some View {
            List {
                ForEach(1..<6) { AppListRow(Text(verbatim: "Row \($0)")) }
            }
            .pageTitle(Text(verbatim: "Gear")) {
                AppIconButton(.add, label: .gearAdd) {}
                AppIconButton(.more, label: .gearMore) {}
            }
            .environment(\.inPane, true)
        }

        /// A form's header with its bar actions: Save, Publish held back, and an action running, its spinner in its place.
        static var pageBarSave: some View {
            List {
                ForEach(1..<6) { AppListRow(Text(verbatim: "Row \($0)")) }
            }
            .pageTitle(Text(verbatim: "Edit gear")) {
                AppBarAction(.actionSave) {}
                AppBarAction(.segmentCreatePublish, enabled: false) {}
                AppBarAction(.createDiveSitePublish, busy: true) {}
            }
            .environment(\.inPane, true)
        }

        /// A deeper page's header in a column: a back button at its leading end, alone and with actions at the trailing end.
        static var pageBarBack: some View {
            VStack(spacing: 0) {
                List { ForEach(1..<4) { AppListRow(Text(verbatim: "Row \($0)")) } }
                    .pageTitle(Text(verbatim: "Leave Activity Tracker"), back: {})
                List { ForEach(1..<4) { AppListRow(Text(verbatim: "Row \($0)")) } }
                    .pageTitle(Text(verbatim: "Sport zones"), back: {}) {
                        AppIconButton(.add, label: .gearAdd) {}
                    }
            }
            .environment(\.inPane, true)
            .environment(\.paneRoot, false)
        }

        /// A page's title with a subtitle under it: in the stack's bar, and in a column header with a back button.
        static var pageBarSubtitle: some View {
            VStack(spacing: 0) {
                NavigationStack {
                    List { ForEach(1..<4) { AppListRow(Text(verbatim: "Row \($0)")) } }
                        .pageTitle(Text(verbatim: "Followers"), subtitle: Text(verbatim: "@alice.test"))
                }
                List { ForEach(1..<4) { AppListRow(Text(verbatim: "Row \($0)")) } }
                    .pageTitle(Text(verbatim: "Following"), subtitle: Text(verbatim: "@bob.test"), back: {})
                    .environment(\.inPane, true)
                    .environment(\.paneRoot, false)
            }
        }

        /// A deeper page that can't go back right now, as a running leave: no back button.
        static var pageBarNoBack: some View {
            List { ForEach(1..<4) { AppListRow(Text(verbatim: "Row \($0)")) } }
                .pageTitle(Text(verbatim: "Leave Activity Tracker"), back: {}, canGoBack: false)
                .environment(\.inPane, true)
                .environment(\.paneRoot, false)
        }

        /// Pictures before they load, or with none: avatars with their initials, at two sizes, and a thumbnail's fill.
        static var images: some View {
            HStack(spacing: 16) {
                Avatar(url: nil, name: "Bob")
                Avatar(url: nil, name: "carol")
                Avatar(url: nil, name: "Dave", size: 64)
                Thumbnail(url: nil)
                Thumbnail(url: nil, size: 64)
            }
            .padding(24)
        }

        /// Rows of things: one that opens with a summary, one with a control at its end, the control unavailable, and a row with no
        /// control and a note.
        static var itemRows: some View {
            List {
                Section {
                    AppItemRow(
                        Text(verbatim: "Gravel bike"), lines: [Text(verbatim: "Bike · Public")], summary: Text(verbatim: "3,200 km"),
                        opens: {}
                    ) { Thumbnail(url: nil) }
                    AppItemRow(Text(verbatim: "Bob"), lines: [Text(verbatim: "@bob.test")], opens: {}) {
                        Avatar(url: nil, name: "Bob")
                    } trailing: {
                        AppSecondaryButton(.actionUnblock, small: true) {}
                    }
                    AppItemRow(Text(verbatim: "Carol"), lines: [Text(verbatim: "@carol.test")], opens: {}) {
                        Avatar(url: nil, name: "Carol")
                    } trailing: {
                        AppSecondaryButton(.actionUnblock, small: true) {}.disabled(true)
                    }
                    AppItemRow(
                        Text(verbatim: "dave.test"), lines: [Text(verbatim: "@dave.test"), Text(.blockedOnBluesky)], opens: {}
                    ) {
                        Avatar(url: nil, name: "dave.test")
                    } trailing: {
                        EmptyView()
                    }
                }
            }
        }

        /// Gear as every list of it shows it (DESIGN.md "Gear item row"): a public bike with its total, skis followers see, retired
        /// shoes, and a new helmet with no total and no picture.
        static var gearItemRows: some View {
            List {
                Section {
                    GearItemRow(
                        name: "Gravel bike", type: "bike", kind: Text(verbatim: "Gravel"), visibility: "public",
                        total: (Text(verbatim: "3,200"), Text(verbatim: "km")), opens: {})
                    GearItemRow(
                        name: "Powder skis", type: "ski", kind: Text(verbatim: "Freeride"), visibility: "followers",
                        total: (Text(verbatim: "41,000"), Text(verbatim: "m")), opens: {})
                    GearItemRow(
                        name: "Race flats", type: "shoes", kind: Text(verbatim: "Road"), retired: true,
                        total: (Text(verbatim: "612"), Text(verbatim: "km")), opens: {})
                    GearItemRow(name: "New helmet", type: "helmet", kind: Text(verbatim: "Helmet"))
                }
            }
        }

        /// Places as every list of them shows them (DESIGN.md "Place row"): Explore's rows with their marks and distances, trails and roads
        /// among a dive site, a gym, a beach, a crag and a hill.
        static var placeRows: some View {
            List {
                Section {
                    if let explore = Samples.explore["loaded"] {
                        ForEach(explore.areaPlaces, id: \.place.key.value) { found in
                            PlaceRow(
                                mark: PlaceMark(ExploreTexts.shared.mark(place: found.place)),
                                name: Text(ExploreTexts.shared.name(place: found.place)),
                                line: Text(ExploreTexts.shared.line(place: found.place, units: UnitSystem.Metric)),
                                value: ExploreTexts.shared.value(
                                    place: found.place, metersAway: found.metersAway, units: UnitSystem.Metric),
                                opens: {}
                            )
                            .amongSites()
                        }
                    }
                }
            }
        }

        /// Crags as Explore lists them (sites/crags): a crag's sandstone swatch with its grades and routes trailing, and a boulder
        /// field's boulder with its problems.
        static var cragRows: some View {
            List {
                Section {
                    siteRows(["crag", "boulderField"])
                }
            }
        }

        /// Indoor venues among other sites as Explore lists them (sites/venues): a gym's and a rec centre's steel swatches holding
        /// their lead facility's glyph over their facilities, beside a summit's granite, a dive site's ring and a crag's sandstone, so the
        /// marks can be told apart.
        static var venueRows: some View {
            List {
                Section {
                    siteRows(["venueGym", "venueRecCentre", "summit", "crag", "renamed"])
                }
            }
        }

        /// The sample sites `keys` as Explore's rows.
        private static func siteRows(_ keys: [String]) -> some View {
            ForEach(keys, id: \.self) { key in
                if let site = Samples.diveSiteVariants[key]?.site {
                    PlaceRow(
                        mark: PlaceMark(SiteBrowseTexts.shared.mark(site: site)),
                        name: Text(verbatim: PlaceNameTexts.shared.currentName(site: site)),
                        line: Text(SiteBrowseTexts.shared.line(site: site)),
                        value: SiteBrowseTexts.shared.cragValue(site: site), opens: {})
                }
            }
        }

        /// The route chips (climbing/route-records, climbing/route-ticks): grade chips in each system and with no grade, and the result
        /// chips, a send outlined in the label colour and a fall or attempt quieter.
        static var routeChips: some View {
            List {
                Section {
                    FlowRow {
                        ForEach(["5.9", "5.11c", "5.13a", "V5", "7a+", "6b"], id: \.self) { GradeChip(grade: $0) }
                        GradeChip(grade: nil)
                    }
                    FlowRow {
                        ForEach(["onsight", "flash", "redpoint", "pinkpoint", "repeat", "attempt", "topRope", "follow"], id: \.self) {
                            ResultChip(result: $0)
                        }
                    }
                    FlowRow {
                        ForEach(["flash", "redpoint", "attempt"], id: \.self) { ResultChip(result: $0, boulder: true) }
                    }
                }
            }
        }

        /// The pyramid (climbing/route-ticks): the page's, with a grade chosen, then the Climbing card's mini-pyramid; and a route's
        /// Grade card bars.
        static var pyramids: some View {
            List {
                if let state = Samples.climbingPyramid["grade"], let chart = state.chart {
                    Section { PyramidChartView(chart: chart, selected: state.grade) { _ in }.chartPanel() }
                }
                if let chart = Samples.profileVariants["climbing"]?.climbingChart {
                    Section { PyramidChartView(chart: chart, compact: true).frame(width: 96) }
                }
                if let card = Samples.route["loaded"]?.gradeCard {
                    Section { GradeBarsView(card: card) }
                }
            }
        }

        /// A chosen place's card (DESIGN.md "Map browse"): a trail's, with Length, Segments and Away, and a dive site's.
        static var selectionCards: some View {
            List {
                if let trail = Samples.explore["selectedTrail"]?.selection(units: UnitSystem.Metric) {
                    Section { BrowseSelectionCard(selection: trail, clear: {}, open: {}) }
                }
                if let site = Samples.explore["selectedSite"]?.selection(units: UnitSystem.Metric) {
                    Section { BrowseSelectionCard(selection: site, clear: {}, open: {}) }
                }
            }
        }

        /// People as every list of them shows them (DESIGN.md "Person row"): a mutual and a follower with their badges, sports and latest
        /// activity, someone followed, a request waiting for approval, and someone with nothing to show, with a list's own action.
        static var personRows: some View {
            let people = Samples.people
            let follows = SearchPackage.AthleteSearchSamples.shared.follows
            let clock = Samples.clock
            return List {
                Section {
                    ForEach([people.mutual, people.follower, people.followed, people.requested], id: \.did.value) { account in
                        PersonRow(
                            account, badge: PeopleTexts.shared.badge(account: account, viewer: follows.viewer),
                            activity: PeopleTexts.shared.latestActivity(account: account, now: clock.now, units: .Metric), opens: {}
                        ) {
                            PersonFollowButton(account: account, follows: follows)
                        }
                    }
                }
                Section {
                    PersonRow(people.quiet, opens: {}) {
                        AppSecondaryButton(.actionUnblock, small: true) {}
                    }
                }
            }
            .environment(\.clock, clock)
        }

        /// Filter menus over a list: one narrowing it (filled), one showing everything, and a choice with nothing to choose, as its label.
        static var menuChips: some View {
            List {
                HStack(spacing: 8) {
                    AppMenuChip(
                        nil, filled: true, selection: .constant("45–54"), options: ["All ages", "45–54"], optionLabel: { $0 })
                    AppMenuChip(
                        "Gender", filled: false, selection: .constant("All genders"), options: ["All genders", "Women"],
                        optionLabel: { $0 })
                    Text(verbatim: "Run").font(.subheadline.weight(.medium))
                }
                .listStatusRow()
            }
        }

        /// Add as the shell's action (ui/app-shell): its own violet disc and the folded card's labelled pill, each opening the system menu
        /// of Kotlin's choices, on the page and on dusk.
        static var shellAdd: some View {
            VStack(spacing: 16) {
                HStack(spacing: 16) {
                    ShellAddMenu(canRecord: true, choose: { _ in }) { ShellAddLabel() }
                    ShellAddMenu(canRecord: false, choose: { _ in }) { ShellAddLabel(size: 56) }
                }
                HStack(spacing: 16) {
                    ShellAddMenu(canRecord: true, choose: { _ in }) { ShellAddLabel() }
                }
                .padding(16)
                .frame(maxWidth: .infinity)
                .background(ShellColors.dusk, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(.systemGroupedBackground))
        }

        /// The Your week card (ui/app-shell) in each sample: a full week, Monday folded, one run, a new best day.
        static func yourWeek(_ name: String) -> some View {
            ScrollView {
                if let week = Samples.yourWeek[name] {
                    YourWeekCard(week: week).padding(16)
                }
            }
            .background(Color(.systemGroupedBackground))
            .environment(\.stats, Stats(units: .Imperial))
        }

        /// The tab bar with You as the athlete's photo (ui/app-shell): chosen and ringed, or not, and the person icon with no photo.
        static func youTab(photo: Bool, selected: Bool) -> some View {
            let picture = photo ? samplePhoto : nil
            return TabView(selection: .constant(selected ? 3 : 0)) {
                ForEach(Array([AppIcon.feed, .search, .clubs].enumerated()), id: \.offset) { index, icon in
                    Tab(value: index) {
                        Color(.systemGroupedBackground)
                    } label: {
                        Label {
                            Text(verbatim: ["Feed", "Search", "Clubs"][index])
                        } icon: {
                            Image(icon)
                        }
                    }
                }
                Tab(value: 3) {
                    Color(.systemGroupedBackground)
                } label: {
                    GalleryYouTabLabel(photo: picture, selected: selected)
                }
            }
        }

        /// The tab bar accessory's dusk pill (ui/app-shell) over each Your week sample: this week's time, its mini bars and Add.
        static func weekPill(_ name: String) -> some View {
            WeekPillView(week: Samples.yourWeek[name], add: { _ in })
                .padding(16)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color(.systemGroupedBackground))
                .environment(\.stats, Stats(units: .Imperial))
        }

        /// The recording as the accessory (ui/app-shell): running with Pause, paused with Resume, and a recording kept with no sport.
        static func recordingPill(_ name: String) -> some View {
            recordingPills[name].map { RecordingPillView(pill: $0, open: {}, pause: {}, resume: {}) }
                .padding(16)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(Color(.systemGroupedBackground))
                .environment(\.stats, Stats(units: .Imperial))
        }

        nonisolated static let recordingPillNames = ["running", "paused", "noSport", "long"]

        static let recordingPills: [String: RecordingPill] = [
            "running": RecordingPill(elapsedSeconds: 1_471, distanceMeters: 5_150, sport: "run", paused: false),
            "paused": RecordingPill(elapsedSeconds: 1_471, distanceMeters: 5_150, sport: "run", paused: true),
            "noSport": RecordingPill(elapsedSeconds: 312, distanceMeters: 800, sport: nil, paused: false),
            "long": RecordingPill(elapsedSeconds: 15_912, distanceMeters: 162_400, sport: "ride", paused: false),
        ]

        /// The athlete's clubs as the iPad sidebar lists them, two with unread discussions and one whose count couldn't be read.
        static let sidebarClubs = [
            SidebarClub(did: "did:plc:wasatch", name: "Wasatch Trail Runners", avatar: nil, unread: 0),
            SidebarClub(did: "did:plc:divers", name: "Salt Lake Divers", avatar: nil, unread: 2),
            SidebarClub(did: "did:plc:lonepeak", name: "Lone Peak Riders", avatar: nil, unread: 14),
            SidebarClub(did: "did:plc:bonneville", name: "Bonneville Swim Club", avatar: nil, unread: nil),
        ]

        /// What an Inbox with `new` unseen comments holds, `more` than were counted.
        static func inbox(new: Int32 = 0, more: Bool = false) -> InboxCounts {
            InboxCounts(
                followRequests: 0, moreFollowRequests: false, activityInvites: 0, clubInvites: 0, clubReports: 0, approvedClubs: 0,
                new: new,
                moreNew: more, anyListed: new > 0)
        }

        /// The shell's tabs (ui/ios-native-shell) around stand-in pages: on an iPhone the tab bar with Search apart and You as the photo;
        /// with `sidebar`, the iPad's sidebar with Add activity and Your clubs. The accessory needs iOS 26.1, above the references' OS, so
        /// it's drawn on its own (`weekPill`, `recordingPill`).
        static func shellTabs(
            chosen: TopLevelDestination = .Feed, sidebar: Bool, clubs: [SidebarClub] = sidebarClubs, inbox: InboxCounts = inbox()
        ) -> some View {
            ShellTabs(
                destinations: [.Feed, .Explore, .Clubs, .You], chosen: chosen, photo: YouTabImages(samplePhoto, scale: 3), sidebar: sidebar,
                clubs: clubs, inbox: inbox,
                accessory: FeedAccessory(
                    week: Samples.yourWeek["full"], recording: nil, add: { _ in }, openRecording: {}, pause: {}, resume: {}),
                choose: { _ in }, add: { _ in }
            ) { destination in
                NavigationStack {
                    TabPageStandIn(title: destination.title)
                }
            }
            .environment(\.stats, Stats(units: .Imperial))
        }

        /// Settings in You's tab beside the iPad's sidebar (ui/settings-layout): the list beside its page where the column has room
        /// for both, as Kotlin's `settingsSplitFits` decides from the stack's size, and one column where it hasn't.
        static func settingsBesideSidebar() -> some View {
            ShellTabs(
                destinations: [.Feed, .Explore, .Clubs, .You], chosen: .You, photo: YouTabImages(samplePhoto, scale: 3), sidebar: true,
                clubs: sidebarClubs, inbox: inbox(),
                accessory: FeedAccessory(week: nil, recording: nil, add: { _ in }, openRecording: {}, pause: {}, resume: {}),
                choose: { _ in }, add: { _ in }
            ) { destination in
                if destination == .You, let state = Samples.settings["loaded"] {
                    SettingsBesideSidebar(state: state)
                } else {
                    NavigationStack { TabPageStandIn(title: destination.title) }
                }
            }
        }

        /// A stand-in photo for the avatar: a violet and amber diagonal, so the crop and ring read.
        static let samplePhoto: UIImage = UIGraphicsImageRenderer(size: CGSize(width: 64, height: 64)).image { context in
            UIColor(red: 0.36, green: 0.25, blue: 0.77, alpha: 1).setFill()
            context.fill(CGRect(x: 0, y: 0, width: 64, height: 64))
            UIColor(red: 0.96, green: 0.72, blue: 0.24, alpha: 1).setFill()
            let path = UIBezierPath()
            path.move(to: CGPoint(x: 64, y: 0))
            path.addLine(to: CGPoint(x: 64, y: 64))
            path.addLine(to: CGPoint(x: 0, y: 64))
            path.close()
            path.fill()
        }

        /// Chips' pieces: a chip that opens a sheet, with the menu chip's chevron, filled and not, and a menu chip's label in a menu of
        /// its own.
        static var chipPieces: some View {
            List {
                HStack(spacing: 8) {
                    AppChip(filled: true) {
                    } label: {
                        HStack(spacing: 4) {
                            Text(verbatim: "Ride, Run")
                            AppMenuChipChevron()
                        }
                    }
                    AppChip(filled: false) {
                    } label: {
                        HStack(spacing: 4) {
                            Text(verbatim: "All types")
                            AppMenuChipChevron()
                        }
                    }
                    Menu {
                        Button(String(localized: .actionEdit)) {}
                    } label: {
                        AppMenuChipLabel(Text(verbatim: "Last 30 days"), filled: true)
                    }
                    .chipStyle(filled: true)
                }
                .listStatusRow()
            }
        }

        /// Smaller row pieces: a subheading over some of a section's rows, a lock line, choices as chips, a place's three sign swatches, the
        /// shell's round button face and an organization's rows (one that opens its page, one that picks).
        static var rowPieces: some View {
            List {
                Section {
                    RowSubheading(Text(verbatim: "Grade 5.10"))
                    LockLabel(Text(verbatim: "Followers see the map"), spoken: Text(verbatim: "Only followers see the map")).font(.footnote)
                        .foregroundStyle(.secondary)
                    FlowRow(spacing: 8, lineSpacing: 8) {
                        ChipChoices(items: ["Ride", "Run", "Hike"], id: \.self, isChosen: { $0 == "Run" }, choose: { _ in }) {
                            Text(verbatim: $0)
                        }
                    }
                    HStack(spacing: 12) {
                        SignSwatch(glyph: "ic_amenity_toilets", style: .crag)
                        SignSwatch(glyph: "ic_amenity_toilets", style: .water)
                        SignSwatch(glyph: "ic_amenity_toilets", style: .venue)
                        SignSwatch(glyph: "ic_amenity_toilets", style: .venue, size: 16)
                        ShellDisc(
                            image: Image(AppIcon.add), size: 36, font: .system(size: 16, weight: .semibold), ink: ShellColors.onDusk,
                            ground: ShellColors.selected)
                    }
                    OrganizationRow(
                        did: "did:plc:utahmtb", name: "Utah High School Cycling League", avatar: nil,
                        lines: [Text(verbatim: "League · Utah")], opens: {})
                    OrganizationRow(
                        did: "did:plc:utahmtb", name: "Utah High School Cycling League", avatar: nil,
                        lines: [Text(verbatim: "League · Utah")], picks: true, opens: {})
                }
            }
        }

        /// Tiles inset in a card: at the usual inset, and at a tighter one from top and bottom.
        static var insetTiles: some View {
            VStack(spacing: 16) {
                AppCard {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: "Proposed name").font(.caption).foregroundStyle(.secondary)
                        Text(verbatim: "Ridge Climb").font(.headline)
                    }
                    .insetTile()
                }
                AppCard {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(verbatim: "FTP").font(.caption).foregroundStyle(.secondary)
                        Text(verbatim: "265 W").font(.headline)
                    }
                    .insetTile(vertical: 10)
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .background(Color(.systemGroupedBackground))
        }

        /// Marks of how much is picked (all, part, none, and none muted less), and a photo's, picked and not.
        static var selectionMarks: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 16) {
                    SelectionMark(.all)
                    SelectionMark(.partial)
                    SelectionMark(.none)
                    SelectionMark(.none, emptyStyle: .secondary)
                }
                .font(.title3)
                HStack(spacing: 12) {
                    Color.teal.frame(width: 72, height: 72).overlay(alignment: .topTrailing) {
                        SelectionMark(onPhoto: true).font(.title3).padding(4)
                    }
                    Color.orange.frame(width: 72, height: 72).overlay(alignment: .topTrailing) {
                        SelectionMark(onPhoto: false).font(.title3).padding(4)
                    }
                }
            }
            .padding(24)
        }

        /// A form's failure and work in progress, each in a section of its own, over the form's other rows.
        static var formSections: some View {
            Form {
                FormErrorSection(offline)
                FormErrorSection(.segmentCreateLimit)
                FormErrorSection(nil as UiError?)
                Section { Text(verbatim: "Title") }
                FormProgressSection()
            }
        }

        /// The shared activity form (DESIGN.md "Activity form"): the figures card, Photos with one picked, then the sport, title and
        /// description, gear and who sees it strips, folded.
        static var activityForm: some View {
            let forms = RecordPackage.FormSamples.shared
            return Form {
                ActivityFormSections(
                    title: forms.title, titleHint: nil, details: forms.details,
                    sport: ActivityFormSport(summary: written("Road Ride")),
                    figures: forms.figures.elements(as: LabeledText.self), gear: forms.gear, visibility: forms.visibility)
            }
        }

        /// A paged list in the state the block list's sample `name` is in (`PagedStates`: loading, failed, empty, loaded, refreshing,
        /// refreshFailed, loadingMore, pageFailed, end), with plain rows.
        @ViewBuilder static func paged(_ name: String) -> some View {
            if let accounts = Samples.blockList[name]?.accounts {
                PagedList(
                    accounts, of: BlockListAccount.self, errorKind: .LoadBlocks, id: { $0.profile.did.value },
                    retry: {}, loadMore: {}
                ) {
                    EmptyView()
                } row: { account in
                    Text(verbatim: account.profile.handle.value)
                } empty: {
                    EmptyMessage(.blockedAccountsEmpty)
                }
            }
        }

        /// A paged list with rows of its own around the items: "Choices" over them and "Your place" after them, loaded (`after`), and
        /// while a first page loads with the top kept (`keepsTop`).
        @ViewBuilder static func pagedWithRows(_ name: String) -> some View {
            if let state = Samples.blockList[name == "keepsTop" ? "loading" : "loadingMore"]?.accounts {
                PagedList(
                    state, of: BlockListAccount.self, errorKind: .LoadBlocks, id: { $0.profile.did.value }, keepsTop: name == "keepsTop",
                    retry: {}, loadMore: {}
                ) {
                    Text(verbatim: "Choices").listStatusRow()
                } row: { account in
                    Text(verbatim: account.profile.handle.value)
                } after: {
                    Section {
                        Text(verbatim: "carol.test")
                    } header: {
                        Text(.leaderboardYourPlace)
                    }
                } empty: {
                    EmptyMessage(.blockedAccountsEmpty)
                }
            }
        }

        nonisolated static let pagedWithRowsNames = ["after", "keepsTop"]

        nonisolated static let pagedNames = [
            "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
        ]

        static var cards: some View {
            VStack(spacing: 16) {
                AppCard {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: "Distance").font(.caption).foregroundStyle(.secondary)
                        Text(StatText.shared.distance(meters: 4_828, units: .Imperial)).font(.title2.bold())
                    }
                }
                AppCard {
                    HStack(spacing: 12) {
                        SportIcon(KotlinActivityType(sport: "run", subSport: nil))
                        Text(verbatim: Labels.sport("run"))
                        Spacer()
                        Image(.like, filled: true).foregroundStyle(Color(.like))
                    }
                }
                HStack(spacing: 24) {
                    AppProgress()
                    AppProgress(small: true)
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .background(Color(.systemGroupedBackground))
        }

        /// The three place signs (ui/card-pages): a trail's, a paved trail's whose name wraps over its centre line, and a dive site's.
        static var placeSigns: some View {
            VStack(spacing: 12) {
                if let sign = Samples.segment["loaded"]?.sign(units: .Metric) { PlaceSignView(sign: sign) }
                if let sign = Samples.path["pavedLongName"]?.sign(units: .Metric) { PlaceSignView(sign: sign) }
                if let sign = Samples.diveSite["loaded"]?.sign(units: .Metric) { PlaceSignView(sign: sign) }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        }

        /// A page whose headline names it (ui/card-pages), at rest or [scrolled] past the headline: its bar takes the name only then.
        static func headlinePage(scrolled: Bool) -> some View {
            HeadlinePage().defaultScrollAnchor(scrolled ? .bottom : .top)
        }

        /// The lap track signs (segments/lap-tracks): a running track's tartan with lane lines, a kart circuit's asphalt with its kerb, a
        /// dirt pump track's park brown, each with the lap tile, and the swatches an activity's Tracks rows lead with.
        static var trackSigns: some View {
            VStack(spacing: 12) {
                ForEach(["runningTrack", "kartCircuit", "pumpTrack"], id: \.self) { sample in
                    if let sign = Samples.segmentVariants[sample]?.sign(units: .Metric) { PlaceSignView(sign: sign) }
                }
                HStack(spacing: 12) {
                    ForEach([PlaceSignLook.Tartan, .Kerb, .Trail, .Paved], id: \.self) { TrackSwatch(look: $0) }
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        }

        /// Trail ratings (segments/trail-ratings): each level's swatch, an unrated one, and the legend of a sample map, every level (the
        /// Trail page's; Explore's map has none).
        static var ratings: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 16) {
                    ForEach([TrailRating.EASIEST, .EASY, .INTERMEDIATE, .DIFFICULT, .EXTREME], id: \.self) { RatingSwatch(rating: $0) }
                    RatingSwatch(rating: nil, showsUnrated: true)
                }
                if let browse = Samples.explore["selectedTrail"] {
                    RatingLegendView(map: browse.browse.segmentsMap)
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Color(.quaternarySystemFill))
        }

        /// Line charts: one in the accent colour with a gap, a profile tinted by grade, that profile with its readout shown, and with two
        /// stretches marked under it in their rating colours, the second shaded.
        static var charts: some View {
            List {
                LineChartView(chart: Samples.plainChart).chartPanel()
                LineChartView(chart: Samples.profileChart).chartPanel()
                LineChartView(chart: Samples.profileChart, selected: 80).chartPanel()
                LineChartView(chart: Samples.spannedChart).chartPanel()
            }
        }

        /// A goal's charts (goals/goals-page): a weekly goal's period bars with every kind of bar and their legend's swatches, and a
        /// one-span goal's running total against its dashed even pace, with Today marked.
        static var goalCharts: some View {
            List {
                if let detail = Samples.goalDetail["loaded"], let history = detail.content.data as? GoalHistory,
                    let bars = detail.bars(detail: history)
                {
                    PeriodBars(chart: bars, height: 120).chartPanel()
                    HStack(spacing: 12) {
                        ForEach([PeriodBarKind.Met, .Missed, .Skipped, .Paused, .Current], id: \.self) { PeriodBarSwatch(kind: $0) }
                    }
                }
                if let detail = Samples.goalDetailVariants["span"], let history = detail.content.data as? GoalHistory,
                    let pace = detail.paceChart(detail: history)
                {
                    LineChartView(chart: pace, height: 160).chartPanel()
                }
            }
        }

        /// An activity card's lines: a run's pace with the faster pace at the top, and a ride's heart rate, each its average dashed.
        static var activityCharts: some View {
            List {
                LineChartView(chart: Samples.paceChart).chartPanel()
                LineChartView(chart: Samples.heartRateChart, selected: 20).chartPanel()
            }
        }

        /// Break charts: the sample ride's heart rate with its pause and dropout labelled, the same with the readout inside the pause, and a
        /// line whose three close pauses share one label beside a dropout labelled on its own.
        static var breakCharts: some View {
            List {
                LineChartView(chart: Samples.heartRateChart).chartPanel()
                LineChartView(chart: Samples.heartRateChart, selectedBreak: 0).chartPanel()
                LineChartView(chart: Samples.clusteredChart).chartPanel()
            }
        }

        /// Step charts: a threshold's steps with its dots and values, the same with a readout, and its sparkline.
        static var stepCharts: some View {
            List {
                LineChartView(chart: Samples.stepChart, height: 150).chartPanel()
                LineChartView(chart: Samples.stepChart, height: 150, selected: 1).chartPanel()
                LineChartView(chart: Samples.sparklineChart, height: 26).frame(width: 150)
            }
        }

        /// The rest of an activity's charts (ios-native-activity-rest): power over the elevation, the power curve, a pedal pair's two legs,
        /// the gears and assist mode in steps, a dive's depth filled to the surface with its switch, warning and ceiling, and two tanks.
        static var layeredCharts: some View {
            List {
                ForEach(Array(Samples.layeredCharts.enumerated()), id: \.offset) { _, chart in LineChartView(chart: chart).chartPanel() }
            }
        }

        private static func written(_ text: String) -> any AppText { AppText.Companion.shared.written(text: text) }

        /// Save bars (DESIGN.md "Save bar"): two changes named under their count, nothing to save with Save off, and the pane card a wide
        /// page puts at the top of its side pane.
        static var saveBars: some View {
            VStack(spacing: 16) {
                SaveBar(title: Text(verbatim: "2 changes"), line: Text(verbatim: "Title, Who sees it"), saveLabel: written("Save")) {}
                SaveBar(
                    title: Text(verbatim: "No changes"), line: Text(verbatim: "Nothing to save yet"), saveLabel: written("Save"),
                    enabled: false
                ) {}
                SaveBar(title: Text(verbatim: "1 change"), line: Text(verbatim: "Sport"), saveLabel: written("Save"), inPane: true) {}
                    .padding(.horizontal, 16)
            }
            .padding(.vertical, 16)
            .background(Color(.systemGroupedBackground))
        }

        /// The save bar's publish form on a create form (DESIGN.md "Save bar"): ready, unavailable with its reason, and publishing.
        static var publishBars: some View {
            VStack(spacing: 16) {
                SaveBar(
                    title: Text(verbatim: "Publishes the site"), line: Text(verbatim: "Ring, centre, name · for anyone to reuse"),
                    saveLabel: written("Publish")
                ) {}
                SaveBar(
                    title: Text(verbatim: "Publishes the site"), line: Text(verbatim: "Name the site to publish"),
                    saveLabel: written("Publish"),
                    enabled: false
                ) {}
                SaveBar(
                    title: Text(verbatim: "Publishes the segment"),
                    line: Text(verbatim: "Line and name · public whatever this activity's visibility"), saveLabel: written("Publish"),
                    enabled: false, busy: true
                ) {}
            }
            .padding(.vertical, 16)
            .background(Color(.systemGroupedBackground))
        }

        /// Notices (DESIGN.md "Notices"): one alone, one with More and an action, numbered rows on their grey discs, and Done beside a
        /// destructive Block, outlined in red.
        static var notices: some View {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    NoticeCard(title: written("Your session expired"), line: written("Sign in again to carry on."))
                    NoticeCard(
                        title: Text(.noticePermissionsTitle), line: Text(.loginSignInAgain),
                        more: Text(verbatim: "Sign in again to give the app the permissions it needs.")
                    ) {
                        AppSecondaryButton(.actionSignInAgain) {}
                    }
                    AppCard {
                        VStack(alignment: .leading, spacing: 12) {
                            NumberedRow(1) { Text(verbatim: "It went to the app's moderators, who review it.").font(.subheadline) }
                            NumberedRow(2) { Text(verbatim: "Each time they open it, it's recorded.").font(.subheadline) }
                        }
                    }
                    HStack(spacing: 8) {
                        Spacer()
                        AppSecondaryButton(.actionDone) {}
                        AppDestructiveButton(written("Block Bob")) {}
                    }
                }
                .padding(16)
            }
            .background(Color(.systemGroupedBackground))
        }

        /// Photo descriptions (feed/photo-descriptions): the ALT chip on a light and a dark photo, undescribed and described, then the
        /// reminder of the photos with no description.
        static var photoDescriptions: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 8) {
                    RoundedRectangle(cornerRadius: 8).fill(Color(red: 0.86, green: 0.90, blue: 0.82)).frame(width: 88, height: 88)
                        .overlay(alignment: .bottomLeading) { PhotoAltChip(described: false, index: 0) {} }
                    RoundedRectangle(cornerRadius: 8).fill(Color(red: 0.18, green: 0.23, blue: 0.16)).frame(width: 88, height: 88)
                        .overlay(alignment: .bottomLeading) { PhotoAltChip(described: true, index: 1) {} }
                }
                PhotoReminderNote(descriptions: Samples.photoReminder)
            }
            .padding(16)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .background(Color(.systemGroupedBackground))
        }

        /// The description sheet's content, writing a description and past the limit.
        static func photoDescriptionSheet(_ descriptions: PhotoDescriptions) -> some View {
            PhotoDescriptionSheet(descriptions: descriptions, index: Int(descriptions.editing ?? 0)) { _ in
                Rectangle().fill(Color(red: 0.56, green: 0.64, blue: 0.52)).frame(width: 240, height: 160)
            }
        }

        /// Strips: settings strips folded and open (a title over its summary, one with who may see it at the end, one with a summary
        /// too long for two lines), and a strip of figures closed with its glance and open with its chevron turned.
        static var strips: some View {
            List {
                Section {
                    DisclosureGroup(isExpanded: .constant(false)) {
                        EmptyView()
                    } label: {
                        StripLabel(Text(verbatim: "Heart rate"), summary: Text(verbatim: "Max heart rate · 5 zones"))
                    }
                    DisclosureGroup(isExpanded: .constant(false)) {
                        EmptyView()
                    } label: {
                        StripLabel(Text(verbatim: "Location"), summary: Text(verbatim: "Burlington, Vermont, United States")) {
                            AudienceMark(audience: written("Followers"), description: nil, icon: .Followers)
                        }
                    }
                    DisclosureGroup(isExpanded: .constant(true)) {
                        Text(verbatim: "Zones from your threshold pace").font(.footnote).foregroundStyle(.secondary)
                    } label: {
                        StripLabel(
                            Text(verbatim: "Running"),
                            summary: Text(
                                verbatim: "Threshold pace 4:30 /km · Max heart rate 188 bpm · FTP 260 W · Resting heart rate 48 bpm")
                        ) {
                            AudienceMark(audience: written("Public"), description: nil, icon: .Public)
                        }
                    }
                }
                Section {
                    figureStrip(open: false)
                    figureStrip(open: true)
                }
            }
        }

        /// Choices in a strip: one open, its options each with what it means and one unavailable with why, a closed strip under it,
        /// and an explanation folded to its line with More.
        static var choices: some View {
            List {
                Section {
                    DisclosureGroup(isExpanded: .constant(true)) {
                        ChoiceList(Text(verbatim: "Heart rate"), options: choiceOptions, selected: "followers") { _ in }
                    } label: {
                        StripLabel(Text(verbatim: "Heart rate"), summary: Text(verbatim: "Followers"))
                    }
                    DisclosureGroup(isExpanded: .constant(false)) {
                        EmptyView()
                    } label: {
                        StripLabel(Text(verbatim: "Power"), summary: Text(verbatim: "Only me"))
                    }
                } footer: {
                    Explanation(
                        ExplanationText(
                            line: written("Shares a copy of your routes with the app's server to find your segments."),
                            more: written("No one else sees it. Turning this off deletes those copies.")))
                }
            }
        }

        private static let choiceOptions = [
            ChoiceOption(
                key: "public", title: written("Public"), line: written("Anyone, signed in or not"),
                unavailable: written("Wider than who sees new activities")),
            ChoiceOption(key: "followers", title: written("Followers"), line: written("People who follow you"), unavailable: nil),
            ChoiceOption(
                key: "mutuals", title: written("Mutuals"), line: written("People you follow who follow you back"), unavailable: nil),
            ChoiceOption(key: "self", title: written("Only me"), line: written("No one else"), unavailable: nil),
        ]

        private static func figureStrip(open: Bool) -> some View {
            FigureStripHeader(open: open, toggle: {}, spoken: Text(verbatim: "Heart rate"), hint: Text(verbatim: "")) {
                StripPair {
                    Text(verbatim: "Heart rate").font(.headline)
                } second: {
                    MarkBadge(text: written("Only me"))
                }
            } figures: {
                StripPair(alignment: .firstTextBaseline, spacing: 6) {
                    Text(verbatim: "148").font(.title3.weight(.semibold)).monospacedDigit()
                } second: {
                    Text(verbatim: "Avg bpm").font(.caption).foregroundStyle(.secondary)
                }
            } glance: {
                LineChartView(chart: Samples.sparklineChart, height: 28, interactive: false)
                ZoneStripBar(rows: zoneRows)
            }
        }

        /// The GPS status in each of its four states, larger so the bars read, then in the status pill as it floats over a live map.
        static var gpsStatus: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 20) {
                    ForEach(GpsGlyph.allCases, id: \.self) { GpsStatus($0, size: 26) }
                }
                ForEach(GpsGlyph.allCases, id: \.self) { state in
                    StatusPill {
                        GpsStatus(state)
                        Text(state.name).font(.subheadline)
                    }
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(.secondarySystemBackground))
        }

        /// The heart rate glyph in each of its four states, larger, then beside the GPS status in the tappable status pill.
        static var heartStatus: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 24) {
                    ForEach(HeartGlyph.allCases, id: \.self) { HeartStatus($0, rate: "142", size: 32) }
                }
                ForEach(HeartGlyph.allCases, id: \.self) { state in
                    StatusPillButton(label: Text(verbatim: "\(state)"), action: {}) {
                        GpsStatus(.good)
                        HeartStatus(state, rate: "142")
                    }
                }
            }
            .padding(24)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color(.secondarySystemBackground))
        }

        /// Stats: three counts in equal columns, and one led from the leading edge.
        static var stats: some View {
            VStack(spacing: 24) {
                HStack(spacing: 0) {
                    StatBlock(value: Text(verbatim: "128"), label: Text(verbatim: "Activities")).frame(maxWidth: .infinity)
                    Divider().frame(height: 32)
                    StatBlock(value: Text(verbatim: "1,204"), label: Text(verbatim: "Followers")).frame(maxWidth: .infinity)
                    Divider().frame(height: 32)
                    StatBlock(value: Text(verbatim: "87"), label: Text(verbatim: "Following")).frame(maxWidth: .infinity)
                }
                StatBlock(value: Text(verbatim: "42.2 km"), label: Text(verbatim: "Distance"), alignment: .leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(24)
        }

        /// Marks: who may see each detail, lined up down a column; the badges, plain and with an icon; and notices, plain and an error.
        static var marks: some View {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    AudienceMark(audience: written("Public"), description: nil, icon: .Public)
                    AudienceMark(audience: written("Followers"), description: nil, icon: .Followers)
                    AudienceMark(audience: written("Mutuals"), description: nil, icon: .Mutuals)
                    AudienceMark(audience: written("Only me"), description: nil, icon: .OnlyMe)
                }
                FlowRow(spacing: 6, lineSpacing: 6) {
                    MarkBadge(text: written("Only me"))
                    MarkBadge(text: written("Follows you"))
                    MarkBadge(text: written("Approves followers"), icon: .lock)
                    MarkBadge(text: written("PR"), icon: .trophy)
                    MarkBadge(text: written("PR"), icon: .trophy, solid: true)
                }
                FlowRow(spacing: 6, lineSpacing: 6) {
                    StatusBadge(mark: StatusMark(text: written("Pending"), kind: .Pending))
                    StatusBadge(mark: StatusMark(text: written("Full"), kind: .Full))
                    StatusBadge(mark: StatusMark(text: written("Open"), kind: .Open))
                    StatusBadge(mark: StatusMark(text: written("Closed"), kind: .Closed))
                }
                FlowRow(spacing: 8, lineSpacing: 8) {
                    SportCapsule {
                        SportIcon(KotlinActivityType(sport: "run", subSport: nil), size: 18).foregroundStyle(.secondary)
                        Text(verbatim: "Run")
                    }
                    SportCapsule {
                        Image(AppIcon.add).imageScale(.small)
                        Text(verbatim: "Add")
                    }
                    .foregroundStyle(Color.accentColor)
                }
                NoticeChip(notice: NoticeText(text: written("Labelled: graphic media"), isError: false))
                NoticeChip(
                    notice: NoticeText(
                        text: written("This activity was taken down for breaking the community guidelines."), isError: true))
            }
            .padding(24)
            .frame(maxWidth: .infinity, alignment: .leading)
        }

        /// Time in zones as one bar in the zone palette, recovery through purple.
        static var zoneBar: some View {
            ZoneStripBar(rows: zoneRows).padding(24)
        }

        private static var zoneRows: [ZoneRow] {
            let tones: [(ZoneTone, Double)] = [
                (.Recovery, 0.08), (.Blue, 0.22), (.Green, 0.34), (.Yellow, 0.18), (.Orange, 0.1), (.Red, 0.06), (.Purple, 0.02),
            ]
            return tones.enumerated().map { index, tone in
                ZoneRow(
                    label: written("Z\(index + 1)"), name: written(""), range: written(""), time: written(""), fraction: tone.1,
                    tone: tone.0)
            }
        }

        static var icons: some View {
            VStack(alignment: .leading, spacing: 16) {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 8), spacing: 12) {
                    ForEach(AppIcon.allCases, id: \.self) { Image($0) }
                }
                LazyVGrid(columns: Array(repeating: GridItem(.flexible()), count: 8), spacing: 12) {
                    ForEach(["run", "ride", "swim", "hike", "ski", "yoga", "dive", "quidditch"], id: \.self) { sport in
                        SportIcon(KotlinActivityType(sport: sport, subSport: nil)).foregroundStyle(.tint)
                    }
                }
            }
            .padding(24)
        }

        /// Photos in a form with their Remove buttons (an activity's tile and a trail report's tighter one), and photos a label covers,
        /// at each size: a gallery page on black, a media strip's tile, and a small tile in a row.
        static var photos: some View {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 12) {
                    RemovablePhotoTile(size: 88, label: Text(.detailsPhoto), removeLabel: Text(.detailsRemovePhoto), remove: {}) {
                        Color.teal
                    }
                    RemovablePhotoTile(
                        size: 72, cornerStyle: .continuous, inset: 2, label: Text(.trailPhotosTitle),
                        removeLabel: Text(.trailReportRemovePicked), remove: {}
                    ) { Color.orange }
                }
                HStack(alignment: .top, spacing: 12) {
                    CoveredPhoto(reason: Text(verbatim: "Graphic content"), show: Text(.labelShow), style: .tile, reveal: {}) {
                        Color.teal
                    }
                    .frame(width: 140, height: 100).clipShape(RoundedRectangle(cornerRadius: 8))
                    CoveredPhoto(reason: Text(verbatim: "Graphic content"), show: Text(.trailPhotoHidden), style: .smallTile, reveal: {}) {
                        Color.orange
                    }
                    .frame(width: 72, height: 72).clipShape(RoundedRectangle(cornerRadius: 8))
                }
                CoveredPhoto(reason: Text(verbatim: "Graphic content"), show: Text(.labelShow), style: .screen, reveal: {}) {
                    Color.teal
                }
                .frame(width: 345, height: 140).background(.black).clipped()
            }
            .padding(24)
        }

        /// The action row (DESIGN.md "Action row"): Like given with its count, a comment count, Repost and Quote with none (zero), and
        /// More as a menu's label; then a comment's row, Like and Reply.
        static var likes: some View {
            let texts = CommentsTexts.shared
            let card = PostCardContent.Companion.shared
            return VStack(alignment: .leading, spacing: 16) {
                CardActionRow(
                    like: CardAction(
                        icon: .like, count: CardCount.Companion.shared.of(count: 3, name: "like_count"), label: texts.like, given: true,
                        action: {}),
                    comment: CardAction(
                        icon: .comment, count: CardCount.Companion.shared.of(count: 12, name: "comments_count"),
                        label: card.openComments(), action: {}),
                    repost: CardAction(icon: .repost, count: nil, label: card.quote(), action: {}),
                    quote: CardAction(icon: .quote, count: nil, label: card.quote(), action: {})
                ) {
                    Menu {
                        Button(String(localized: .actionEdit)) {}
                    } label: {
                        AppIconLabel(.more)
                    }
                    .tint(.secondary)
                }
                CardActionRow(
                    like: CardAction(
                        icon: .like, count: CardCount.Companion.shared.of(count: 2, name: "like_count"), label: texts.like, action: {}),
                    comment: CardAction(icon: .reply, count: nil, label: texts.reply, text: texts.reply, action: {})
                )
                .font(.footnote)
            }
            .padding(24)
        }

        static var messages: some View {
            VStack(spacing: 24) {
                ErrorMessage(offline) {}
                ErrorMessage(UiError(kind: .SaveProfile, reason: nil))
                ErrorMessage(offline, layout: .row) {}
            }
            .padding(24)
        }

        /// What a list says with nothing in it: a short line, and a longer one wrapping centred, as a list's status rows.
        static var emptyMessages: some View {
            List {
                EmptyMessage(.blockedAccountsEmpty).listStatusRow()
                EmptyMessage(.starredSegmentsEmpty).padding(.vertical, 24).listStatusRow()
                EmptyMessage(.uploadsEmpty).listStatusRow()
            }
        }

        /// An open page: a named group of rows split by hairlines, one with no name, and one holding a tile.
        static var openPage: some View {
            List {
                OpenGroup(top: 16) {
                    ForEach(["Bench press", "Squat", "Deadlift"], id: \.self) { Text(verbatim: $0) }
                } heading: {
                    SectionHeader(Text(verbatim: "Sets"), trailing: { Text(verbatim: "9 sets").foregroundStyle(.secondary) })
                }
                OpenGroup { Text(verbatim: "All data") }
                OpenItem { Text(verbatim: "After a band").openRow(bottom: 12) }
                OpenItem(banded: false) { Text(verbatim: "After a hairline").openRow(top: 12) }
                OpenGroup {
                    Text(verbatim: "A quoted item on its tile").insetTile().openRow()
                } heading: {
                    SectionHeader(Text(verbatim: "Quotes"))
                }
            }
            .openPage()
        }

        /// The system's segmented control as pages place it: two views, a value not chosen yet, and a club's five views at the last.
        static var segmentedChoices: some View {
            VStack(alignment: .leading, spacing: 24) {
                segmented(["Your clubs", "Discover"], chosen: 0).segmentedChoice()
                segmented(["Allow", "Don't allow"], chosen: -1).segmentedChoice(chosen: false)
                segmented(["Going", "Maybe", "Not going"], chosen: 1).segmentedChoice().controlSize(.large)
                ClubViewRow(titles: ["Feed", "Events", "Discussions (12)", "Stats", "About"], selected: 4) { _ in }
            }
            .padding(16)
        }

        private static func segmented(_ titles: [String], chosen: Int) -> some View {
            Picker(selection: .constant(chosen)) {
                ForEach(titles.indices, id: \.self) { Text(verbatim: titles[$0]).tag($0) }
            } label: {
                EmptyView()
            }
        }

        /// The loaded-content layout in the state `name` gives: `loading`, `failed`, `loaded`, `refreshing` or `refreshFailed`.
        @ViewBuilder static func content(_ name: String) -> some View {
            if let state = contentStates[name] {
                ContentStateView(state, as: UiError.self, errorKind: .LoadFeed, retry: {}) { _ in
                    List {
                        RefreshStatusView(state: state, errorKind: .LoadFeed) {}
                        ForEach(1..<4) { Text(verbatim: "Loaded row \($0)") }
                    }
                }
            }
        }

        nonisolated static let contentNames = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]

        private static var offline: UiError { UiError(kind: .LoadFeed, reason: DataError.Network.shared) }

        private static var contentStates: [String: KotlinContentState] {
            // Any Kotlin object stands in for the loaded value: the layout only needs something to hand its content.
            let data = UiError(kind: .LoadFeed, reason: nil)
            let network = DataError.Network.shared
            return [
                "loading": Samples.content.loading(data: data),
                "failed": Samples.content.failed(data: data, reason: network),
                "loaded": Samples.content.loaded(data: data, origin: .Network),
                "refreshing": Samples.content.refreshing(data: data),
                "refreshFailed": Samples.content.refreshFailed(data: data, reason: network),
            ]
        }
    }

    /// A field over a text field state of its own, as a presenter would give one.
    private struct GalleryField: View {
        private let state: KotlinTextFieldState
        private let layout: AppTextField.Layout
        private let supportingText: String?
        private let isError: Bool
        private let hint: Text?
        @State private var model: TextFieldModel

        init(
            text: String, layout: AppTextField.Layout = .stacked, hint: Text? = nil, supportingText: String? = nil, isError: Bool = false
        ) {
            let state = TextFieldPackage.textFieldStateOf(initialText: text)
            self.state = state
            self.layout = layout
            self.hint = hint
            self.supportingText = supportingText
            self.isError = isError
            _model = State(initialValue: TextFieldModel(state))
        }

        var body: some View {
            switch layout {
            case .stacked:
                AppTextField(label: .loginHandleLabel, model: model, state: state, supportingText: supportingText, isError: isError)
            case .row:
                AppTextField(
                    label: .gearName, model: model, state: state, layout: .row, hint: hint, supportingText: supportingText,
                    isError: isError)
            case .multiline:
                AppTextField(label: .gearNotes, model: model, state: state, layout: .multiline)
            case .bare:
                AppTextField(label: .detailCommentPlaceholder, model: model, state: state, layout: .bare, hint: hint)
            case .listRow:
                AppTextField(label: .detailCommentPlaceholder, model: model, state: state, layout: .listRow, hint: hint)
            }
        }
    }

    #Preview("Buttons") { DesignGallery.buttons }
    #Preview("Photo descriptions") { DesignGallery.photoDescriptions }
    #Preview("Photo description sheet") { DesignGallery.photoDescriptionSheet(Samples.photoDescribing) }
    #Preview("Shell Add") { DesignGallery.shellAdd }
    #Preview("You tab") { DesignGallery.youTab(photo: true, selected: true) }
    #Preview("Your week") { DesignGallery.yourWeek("full") }
    #Preview("Your week, folded") { DesignGallery.yourWeek("folded") }
    #Preview("Week pill") { DesignGallery.weekPill("full") }
    #Preview("Recording pill") { DesignGallery.recordingPill("running") }
    #Preview("Recording pill, paused") { DesignGallery.recordingPill("paused") }
    #Preview("Tabs") { DesignGallery.shellTabs(sidebar: false) }
    #Preview("Sidebar", traits: .landscapeLeft) { DesignGallery.shellTabs(sidebar: true) }
    #Preview("Track signs") { DesignGallery.trackSigns }
    #Preview("Notices") { DesignGallery.notices }
    #Preview("Save bars") { DesignGallery.saveBars }
    #Preview("Publish bars") { DesignGallery.publishBars }
    #Preview("GPS status") { DesignGallery.gpsStatus }
    #Preview("Heart rate status") { DesignGallery.heartStatus }
    #Preview("Activity form") { DesignGallery.activityForm }
    #Preview("Choice buttons") { DesignGallery.choiceButtons }
    #Preview("Fields") { DesignGallery.fields }
    #Preview("Form rows") { DesignGallery.formRows }
    #Preview("Rows") { DesignGallery.rows }
    #Preview("Section headers") { DesignGallery.sectionHeaders }
    #Preview("Check rows") { DesignGallery.checkRows }
    #Preview("Page bar") { DesignGallery.pageBar }
    #Preview("Page bar with actions") { DesignGallery.pageBarActions }
    #Preview("Page bar with bar actions") { DesignGallery.pageBarSave }
    #Preview("Page bar with back") { DesignGallery.pageBarBack }
    #Preview("Page bar with a subtitle") { DesignGallery.pageBarSubtitle }
    #Preview("Page bar that can't go back") { DesignGallery.pageBarNoBack }
    #Preview("Images") { DesignGallery.images }
    #Preview("Item rows") { DesignGallery.itemRows }
    #Preview("Gear item rows") { DesignGallery.gearItemRows }
    #Preview("Place rows") { DesignGallery.placeRows }
    #Preview("Selection cards") { DesignGallery.selectionCards }
    #Preview("Person rows") { DesignGallery.personRows }
    #Preview("Filter menus") { DesignGallery.menuChips }
    #Preview("Chip pieces") { DesignGallery.chipPieces }
    #Preview("Row pieces") { DesignGallery.rowPieces }
    #Preview("Inset tiles") { DesignGallery.insetTiles }
    #Preview("Selection marks") { DesignGallery.selectionMarks }
    #Preview("Form sections") { DesignGallery.formSections }
    #Preview("Paged list") {
        TabView {
            ForEach(DesignGallery.pagedNames, id: \.self) { DesignGallery.paged($0) }
        }
        .tabViewStyle(.page)
    }
    #Preview("Paged list with rows around") {
        TabView {
            ForEach(DesignGallery.pagedWithRowsNames, id: \.self) { DesignGallery.pagedWithRows($0) }
        }
        .tabViewStyle(.page)
    }
    #Preview("Cards") { DesignGallery.cards }
    #Preview("Trail ratings") { DesignGallery.ratings }
    #Preview("Charts") { DesignGallery.charts }
    #Preview("Activity charts") { DesignGallery.activityCharts }
    #Preview("Break charts") { DesignGallery.breakCharts }
    #Preview("Step charts") { DesignGallery.stepCharts }
    #Preview("Layered charts") { DesignGallery.layeredCharts }
    #Preview("Strips") { DesignGallery.strips }
    #Preview("Choices") { DesignGallery.choices }
    #Preview("Choices at a large size") { DesignGallery.choices.dynamicTypeSize(.accessibility2) }
    #Preview("Stats") { DesignGallery.stats }
    #Preview("Marks") { DesignGallery.marks }
    #Preview("Zone bar") { DesignGallery.zoneBar }
    #Preview("Icons") { DesignGallery.icons }
    #Preview("Photos") { DesignGallery.photos }
    #Preview("Likes") { DesignGallery.likes }
    #Preview("Messages") { DesignGallery.messages }
    #Preview("Empty messages") { DesignGallery.emptyMessages }
    #Preview("Content") {
        TabView {
            ForEach(DesignGallery.contentNames, id: \.self) { DesignGallery.content($0) }
        }
        .tabViewStyle(.page)
    }
    /// A scrolling page with its name as a headline at the top, titling its bar by `headlineTitle` (`DesignGallery.headlinePage`).
    private struct HeadlinePage: View {
        @State private var gone = false
        @State private var headlineBottom: CGFloat = 0

        var body: some View {
            NavigationStack {
                ScrollView {
                    VStack(alignment: .leading, spacing: 12) {
                        Text(verbatim: "Ridge Trail")
                            .font(.largeTitle.bold())
                            .accessibilityAddTraits(.isHeader)
                            .onGeometryChange(for: CGFloat.self) {
                                $0.frame(in: .scrollView).height
                            } action: {
                                headlineBottom = $0
                            }
                        ForEach(1...30, id: \.self) { row in
                            AppCard { Text(verbatim: "Card \(row)").frame(maxWidth: .infinity, alignment: .leading) }
                        }
                    }
                    .padding(16)
                }
                .headlineTitle($gone, headlineBottom: headlineBottom + 16)
                .background(Color(.systemGroupedBackground))
                .pageTitle(Text(verbatim: "Ridge Trail"), titleShown: gone)
            }
        }
    }
#endif

#if DEBUG
    /// You's tab label in the gallery, its photo drawn at the screen's scale as the session's tab bar draws it.
    private struct GalleryYouTabLabel: View {
        let photo: UIImage?
        let selected: Bool
        @Environment(\.displayScale) private var scale

        var body: some View {
            YouTabLabel(
                title: AppText.Companion.shared.written(text: "You"), images: YouTabImages(photo, scale: scale), selected: selected)
        }
    }

    /// A tab's page in the shell's gallery: its title over the grouped ground, as a tab's root page stands.
    private struct TabPageStandIn: View {
        let title: any AppText

        var body: some View {
            List {
                Section {
                    Text(verbatim: "The tab's first page shows here.").foregroundStyle(.secondary)
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle(Text(title))
        }
    }

    /// Settings as You's stack lays it out: beside its page when the stack is wide and tall enough for both, the size a stack reports to
    /// Kotlin (`TabStack.setSize`), else one column. A snapshot has no stack, so it asks the same bounds Kotlin's `settingsSplitFits`
    /// holds (700 by 500 points).
    private struct SettingsBesideSidebar: View {
        let state: SettingsState
        @State private var size: CGSize = .zero

        var body: some View {
            let split = size.width >= 700 && size.height >= 500
            NavigationStack {
                SettingsColumns(
                    list: {
                        SettingsView(state: state)
                            .environment(\.settingsLayout, split ? .beside(SettingsRows.activityDefaults) : .single)
                    },
                    page: split
                        ? List { Text(.settingsActivityDefaults).font(.headline) }.listStyle(.insetGrouped) : nil)
            }
            .onGeometryChange(for: CGSize.self) {
                $0.size
            } action: {
                size = $0
            }
        }
    }
#endif
