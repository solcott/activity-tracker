import SwiftUI

/// One person, drawn the same way in every list of people (DESIGN.md "Person row", graph/people-lists; the shared `PersonRow`): a 44-point
/// avatar, the name in semibold with an optional relationship `badge` (a quiet `MarkBadge`) or `status` (a state such as Banned, a `StatusBadge`), the handle, then a muted line of their sports
/// as icons and their latest `activity`, and one `trailing` action (Follow, Remove, Unblock, an Inbox's answer) that takes its own taps.
/// Tapping the rest of the row opens what `opens` opens. What the badge and the activity line say is Kotlin's (`PeopleTexts`).
struct PersonRow<Trailing: View>: View {
    private let account: ProfileViewBasic
    private let badge: (any AppText)?
    private let status: StatusMark?
    private let activity: (any AppText)?
    private let sports: [String]
    private let opens: (() -> Void)?
    private let trailing: Trailing

    /// `activity` is the line under the handle beside the sport icons: the latest activity, or a list's own note. `sports` defaults to
    /// the account's own, at most `PeopleTexts.MAX_SPORT_ICONS`.
    init(
        _ account: ProfileViewBasic, badge: (any AppText)? = nil, status: StatusMark? = nil, activity: (any AppText)? = nil,
        sports: [String]? = nil, opens: (() -> Void)? = nil, @ViewBuilder trailing: () -> Trailing
    ) {
        self.account = account
        self.badge = badge
        self.status = status
        self.activity = activity
        self.sports =
            sports ?? PeopleTexts.shared.sports(account: account, max: PeopleTexts.shared.MAX_SPORT_ICONS).elements(as: String.self)
        self.opens = opens
        self.trailing = trailing()
    }

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        // At accessibility sizes the action goes under the person, so neither squeezes the other.
        if typeSize.isAccessibilitySize {
            VStack(alignment: .leading, spacing: 8) {
                person
                trailing
            }
        } else {
            HStack(spacing: 12) {
                person
                trailing
            }
        }
    }

    @ViewBuilder private var person: some View {
        if let opens {
            // Plain, so it is this button alone that takes the taps on it: a list row's buttons in the default style would all fire.
            Button(action: opens) { identity.contentShape(Rectangle()) }
                .buttonStyle(.plain)
        } else {
            identity
        }
    }

    private var identity: some View {
        let name = AppStrings.string(LabelText.shared.name(account: account))
        return HStack(alignment: .center, spacing: 12) {
            Avatar(url: account.avatar, name: name, size: PersonRowLayout.avatar)
            VStack(alignment: .leading, spacing: 2) {
                // The badge goes under a long name rather than squeezing it.
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 8) {
                        nameText.fixedSize()
                        badges
                    }
                    VStack(alignment: .leading, spacing: 2) {
                        nameText
                        badges
                    }
                }
                if let handle = LabelText.shared.handleLine(handle: account.handle.value) {
                    Text(handle).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                }
                if !sports.isEmpty || activity != nil {
                    // The activity line beside the icons while it fits, and whole under them when it doesn't.
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: 6) {
                            icons
                            activityText?.fixedSize()
                        }
                        VStack(alignment: .leading, spacing: 2) {
                            if !sports.isEmpty { HStack(spacing: 6) { icons } }
                            activityText
                        }
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var badges: some View {
        MarkBadge(text: badge)
        if let status {
            StatusBadge(mark: status)
        }
    }

    private var nameText: some View {
        Text(verbatim: AppStrings.string(LabelText.shared.name(account: account))).font(.body.weight(.semibold)).foregroundStyle(.primary)
            .lineLimit(3)
    }

    @ViewBuilder private var icons: some View {
        ForEach(sports, id: \.self) { sport in
            SportIcon(KotlinActivityType(sport: sport, subSport: nil), size: 16).foregroundStyle(.secondary)
        }
    }

    private var activityText: (some View)? {
        activity.map { Text($0).font(.subheadline).foregroundStyle(.secondary).lineLimit(3) }
    }
}

extension PersonRow where Trailing == EmptyView {
    /// A row with no action of its own.
    init(
        _ account: ProfileViewBasic, badge: (any AppText)? = nil, status: StatusMark? = nil, activity: (any AppText)? = nil,
        sports: [String]? = nil, opens: (() -> Void)? = nil
    ) {
        self.init(account, badge: badge, status: status, activity: activity, sports: sports, opens: opens) { EmptyView() }
    }
}

/// A person row's follow action (graph/people-lists, Following from a row; the shared `PersonFollowButton`): Follow as a bordered button
/// with the app's colour, Following and Requested quiet in the secondary colour, a spinner and held while the write runs. Never filled,
/// which every row would repeat. Nothing on the viewer's own row.
struct PersonFollowButton: View {
    let account: ProfileViewBasic
    let follows: RowFollows

    var body: some View {
        if let follow = follows.follow(account: account) {
            let pending = follows.isPending(account: account)
            Button {
                follows.eventSink(follows.toggle(account: account))
            } label: {
                ZStack {
                    // The label keeps the button's width while the spinner shows over it.
                    Text(PeopleTexts.shared.follow(follow: follow)).opacity(pending ? 0 : 1)
                    if pending { AppProgress(small: true) }
                }
                // Following and Requested in every row's status colour (`personRowStatus`), in the bordered button's own small type, which
                // the status's matches; Follow in the app's colour.
                .foregroundStyle(follow == .Follow ? AnyShapeStyle(.tint) : AnyShapeStyle(PersonRowStatus.color))
            }
            .buttonStyle(.bordered)
            .controlSize(.small)
            .disabled(pending)
        }
    }
}

/// A person row's status at its trailing end (Invited, Member, Pending, Joined; Following and Requested on `PersonFollowButton`): one
/// quiet type and colour on every list of people, the type a small bordered button's label has.
enum PersonRowStatus {
    static let font = Font.subheadline
    /// The secondary label colour itself: inside a tinted bordered button `.secondary` resolves to the tint.
    static let color = Color(.secondaryLabel)
}

extension View {
    /// This text as a person row's status (`PersonRowStatus`).
    func personRowStatus() -> some View {
        font(PersonRowStatus.font).foregroundStyle(PersonRowStatus.color)
    }
}

/// Where a person row's parts sit.
enum PersonRowLayout {
    /// The avatar's size, as the shared row's 44.
    static let avatar: CGFloat = 44
}
