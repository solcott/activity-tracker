import SwiftUI

/// The profile's tabs (feed/posts; an organization's by its kind, clubs/organization-accounts), under the actions while their lists show,
/// as Kotlin's `ProfileState.tabs` gives them; none for a single tab (a brand's Posts, `showsTabRow`), whose list sits under the header.
struct ProfileTabPicker: View {
    let state: ProfileState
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
            .pickerStyle(.segmented)
            .listStatusRow()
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
