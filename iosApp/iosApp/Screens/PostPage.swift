import SwiftUI

/// A post's page (feed/post-page), drawn from the states `PostPagePresenter` publishes: the post's native card, a failed action, its
/// action row with who liked and reposted it once shown, and its comments in brief (`CommentsPreviewRows`), all in one section, which
/// open the Comments screen. A post the AppView doesn't
/// serve the viewer says it isn't available. The quote sheet and the delete confirmation are the page's `QuoteFields`; Report on the
/// post opens the native report sheet from its `Reporting` (`reporting(_:)`). Every word and condition is
/// Kotlin's (`PostPageTexts`, `PostPage`'s getters, `PostCardContent`, `CommentsTexts`), shared with the Compose page.
/// Named `PostPage`, so Kotlin's loaded page is `LoadedPostPage` here.
struct PostPage: View {
    let state: PostPageState

    var body: some View {
        Group {
            if state.notFound {
                EmptyMessage(PostPageTexts.shared.unavailable, fillsPage: true, lines: .leading)
            } else {
                ContentStateView(state.content, errorKind: .LoadPost, retry: retry) {
                    if let page = state.page {
                        list(page)
                    }
                }
            }
        }
        .pageTitle(Text(PostPageTexts.shared.title)) {
            // Share in the bar (ui/share-link); the post's own Report stays on its card.
            ShareLinkButton(link: state.notFound ? nil : state.page?.shareLink)
        }
        .quoteSheet(state.page?.quote)
    }

    private func list(_ page: LoadedPostPage) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadPost, retry: retry).listStatusRow()
            Section {
                PostCardView(
                    content: PostCardContent.Companion.shared.of(post: page.post, viewerDid: page.viewerDid.value, reason: nil),
                    send: { send(PostPageEvent.Post(event: $0)) },
                    showsActions: false, canReport: page.reporting.available)
            }
            ListErrorRow(page.error)
            // Everything social about the post in one section: its action row, who liked and reposted it once shown, then its comments in
            // brief.
            Section {
                actions(page)
                if let likers = page.likesList { people(likers) }
                if let reposters = page.repostsList { people(reposters) }
                CommentsPreviewRows(preview: page.comments)
            }
        }
        .listStyle(.insetGrouped)
        .cardSpacing()
        .reporting(page.reporting)
    }

    /// The post's action row (DESIGN.md "Action row"): Like, Repost and Quote act, and their counts show or hide who liked and reposted it
    /// and open its quotes; the comment icon and count open the Comments screen.
    private func actions(_ page: LoadedPostPage) -> some View {
        let texts = PostPageTexts.shared
        let comments = page.comments
        return PostActionRow(
            content: PostCardContent.Companion.shared.of(post: page.post, viewerDid: page.viewerDid.value, reason: nil),
            send: { send(PostPageEvent.Post(event: $0)) },
            canReport: page.reporting.available,
            likes: page.showsLikesToggle
                ? CountTap(label: texts.likesToggle(shown: page.likesList != nil)) { send(PostPageEvent.ToggleLikesList.shared) } : nil,
            comments: CountTap(label: comments.openText) { comments.eventSink(CommentsPreviewEvent.OpenAll.shared) },
            reposts: page.showsRepostsToggle
                ? CountTap(label: texts.repostsToggle(shown: page.repostsList != nil)) { send(PostPageEvent.ToggleRepostsList.shared) }
                : nil,
            quotes: page.showsQuotes ? CountTap(label: texts.showQuotes) { send(PostPageEvent.OpenQuotes.shared) } : nil
        )
        // The hairline under it runs the section's width, as under the rows that follow.
        .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
    }

    /// Who liked or reposted it: progress, why it couldn't load, the empty message, or a row per athlete opening their profile.
    private func people(_ list: LikesList) -> some View {
        LikersList(list: list, empty: Text(PostPageTexts.shared.noLikes)) { send(PostPageEvent.OpenProfile(did: $0.did)) }
    }

    private func retry() {
        send(PostPageEvent.Retry.shared)
    }

    private func send(_ event: any PostPageEvent) {
        state.eventSink(event)
    }
}

/// A post's quotes (feed/quote-posts) as native post cards, newest first, a page at a time, with the empty message, and "This post isn't
/// available" once the viewer may no longer see the quoted post. A failed action shows over them.
struct PostQuotesView: View {
    let state: PostQuotesState

    var body: some View {
        Group {
            if state.notFound {
                EmptyMessage(PostPageTexts.shared.unavailable, fillsPage: true, lines: .leading)
            } else {
                PagedList(
                    state.quotes, of: PostView.self, errorKind: .LoadQuotes, id: { $0.uri.value },
                    sections: { posts in PagedSection.each(posts) { $0.uri.value } },
                    retry: { send(PostQuotesEvent.Retry.shared) }, loadMore: { send(PostQuotesEvent.LoadMore.shared) }
                ) {
                    ListErrorRow(state.error)
                } row: { post in
                    PostCardView(
                        content: PostCardContent.Companion.shared.of(post: post, viewerDid: state.viewerDid, reason: nil),
                        send: { send(PostQuotesEvent.Post(event: $0)) }, canReport: state.reporting.available)
                } empty: {
                    EmptyMessage(PostPageTexts.shared.quotesEmpty)
                }
            }
        }
        .pageTitle(Text(PostPageTexts.shared.quotesTitle))
        .cardSpacing()
        .quoteSheet(state.quote)
        .reporting(state.reporting)
    }

    private func send(_ event: any PostQuotesEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Post page") {
        SamplePages(Samples.postPage) { state in NavigationStack { PostPage(state: state) } }
    }

    #Preview("Post page, beyond loading") {
        SamplePages(Samples.postPageVariants) { state in NavigationStack { PostPage(state: state) } }
    }

    #Preview("Quotes") {
        SamplePages(Samples.postQuotes) { state in NavigationStack { PostQuotesView(state: state) } }
    }
#endif
