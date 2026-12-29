import SwiftUI

/// A few people the athlete follows on Bluesky who use the app (graph/bluesky-suggestions), as the empty feed and Search show them: a
/// section headed "People you follow on Bluesky" with See all, each a `PersonRow` with its follow button, and Dismiss under it. Draws
/// nothing while Kotlin's `BlueskyGlimpse` holds no one, as the shared `BlueskyGlimpseCard` does.
struct BlueskyGlimpseSection: View {
    let glimpse: BlueskyGlimpse

    var body: some View {
        if glimpse.shows {
            PageGroup {
                ForEach(glimpse.accounts.elements(as: ProfileViewBasic.self), id: \.did.value) { account in
                    PersonRow(account, opens: { glimpse.eventSink(BlueskyGlimpseEvent.Open(did: account.did)) }) {
                        PersonFollowButton(account: account, follows: glimpse.follows)
                    }
                }
            } heading: {
                SectionHeader(
                    Text(.blueskySuggestionsTitle),
                    trailing: {
                        AppTextButton(.blueskySuggestionsSeeAll) { glimpse.eventSink(BlueskyGlimpseEvent.SeeAll.shared) }
                            .font(.subheadline)
                    })
            } footer: {
                HStack {
                    Spacer()
                    AppTextButton(.blueskySuggestionsDismiss) { glimpse.eventSink(BlueskyGlimpseEvent.Dismiss.shared) }
                        // An open page's footer is grey text; this is still a button.
                        .foregroundStyle(.tint)
                }
            }
        }
    }
}
