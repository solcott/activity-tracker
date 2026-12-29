import SwiftUI

/// The profile's tabs (feed/posts; an organization's by its kind, clubs/organization-accounts), under the actions while their lists show,
/// as Kotlin's `ProfileState.tabs` gives them; none for a single tab (a brand's Posts, `showsTabRow`), whose list sits under the header.
struct ProfileTabPicker: View {
    let state: ProfileState
    /// The room over the tabs, or over the list itself when there are none.
    var top = PageRhythm.groupGap
    let send: (any ProfileEvent) -> Void

    var body: some View {
        if state.showsActivities && state.showsTabRow {
            Picker(selection: Binding(get: { state.shownTab }, set: { send(ProfileEvent.SelectTab(tab: $0)) })) {
                ForEach(state.tabs.elements(as: ProfileTabOption.self), id: \.tab) { option in
                    Text(option.label).tag(option.tab)
                }
            } label: {
                EmptyView()
            }
            .segmentedChoice()
            .openRow(top: top, bottom: 16)
        } else if state.showsActivities {
            Color.clear.frame(height: top).openRow().accessibilityHidden(true)
        }
    }
}

/// The athlete's posts the viewer may see, newest first, as native post cards a page at a time (`PagedRows`, by Kotlin's `PagedShown`
/// as the shared page's `pagedRefreshStatus` and `pagedFooter` lay them out). None while the viewer blocks the athlete.
struct ProfilePosts: View {
    let state: ProfileState
    let send: (any ProfileEvent) -> Void

    var body: some View {
        if state.showsActivities {
            PagedRows(
                state.posts, items: state.posts.items.compactMap { $0 as? PostView }, errorKind: .LoadPosts, id: { $0.uri.value },
                retry: { send(ProfileEvent.RetryPosts.shared) }, loadMore: { send(ProfileEvent.LoadMorePosts.shared) }
            ) { post in
                PostCardView(
                    content: PostCardContent.Companion.shared.of(post: post, viewerDid: state.viewerDid, reason: nil),
                    send: { send(ProfileEvent.Post(event: $0)) }, canReport: state.reporting.available)
            } empty: {
                EmptyMessage(ProfileTexts.shared.postsEmpty)
            }
        }
    }
}

/// A race organizer's races the viewer may see (clubs/organization-accounts), a page at a time, as the club's event cards with their Race
/// and Live marks, past ones muted with no answer under a Past heading by the shown clock (`ProfileState.isPastRace`, `raceHeading`);
/// "No races yet" with none.
struct ProfileRaces: View {
    let state: ProfileState
    let send: (any ProfileEvent) -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        if state.showsActivities {
            PagedRows(
                state.races, items: state.races.items.compactMap { $0 as? ClubEventView }, errorKind: .LoadClubEvents,
                id: { $0.uri.value }, retry: { send(ProfileEvent.RetryRaces.shared) },
                loadMore: { send(ProfileEvent.LoadMoreRaces.shared) }, rows: true,
                heading: { state.raceHeading(index: Int32($0), now: clock.now) }
            ) { race in
                ClubEventCardView(event: race, past: state.isPastRace(race: race, now: clock.now)) {
                    send(ProfileEvent.OpenRace(uri: race.uri.value))
                }
            } empty: {
                EmptyMessage(state.racesEmpty)
            }
        }
    }
}
