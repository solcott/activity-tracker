import AppCommonApi
import SwiftUI

/// Content a screen loads, laid out as ui/content-loading says: progress until the first answer, what failed with Retry when nothing
/// has loaded, and from then on the content, kept through every refresh. Which of the three is Kotlin's `ContentShown`, the rule the
/// shared UI follows too.
///
/// `content` draws the loaded value and places `RefreshStatusView` where a failed or running refresh should show over it. The value
/// reaches Swift untyped, since Swift export erases the state's type parameter, so the view names the type it expects.
struct ContentStateView<Value, Content: View>: View {
    private let shown: ContentShown
    private let retry: () -> Void
    private let content: () -> Content?

    init(
        _ state: KotlinContentState, as value: Value.Type = Value.self, errorKind: UiError.Kind, retry: @escaping () -> Void,
        @ViewBuilder content: @escaping (Value) -> Content
    ) {
        self.shown = ContentShown.Companion.shared.of(state: state, errorKind: errorKind)
        self.retry = retry
        self.content = { (state.data as? Value).map(content) }
    }

    var body: some View {
        switch shown.sealedType() {
        case .progress:
            FirstLoadStatus(error: nil, retry: retry)
        case .failure(let failure):
            FirstLoadStatus(error: failure.value.error, retry: retry)
        case .content:
            if let content = content() {
                content
            }
        }
    }
}

extension ContentStateView where Value == Void {
    /// Content whose value is a list, which `content` reads from a typed getter on its state: through the erased value a list arrives
    /// as a Swift array, and an empty one can't be read at all (the roadmap's phase 4 probes, gear pages). This form never reads it.
    init(_ state: KotlinContentState, errorKind: UiError.Kind, retry: @escaping () -> Void, @ViewBuilder content: @escaping () -> Content) {
        self.init(ContentShown.Companion.shared.of(state: state, errorKind: errorKind), retry: retry, content: content)
    }

    /// Content whose `ContentShown` its state already gives (a review's queue, the Inbox's page), which `content` reads from typed getters.
    init(_ shown: ContentShown, retry: @escaping () -> Void, @ViewBuilder content: @escaping () -> Content) {
        self.shown = shown
        self.retry = retry
        self.content = content
    }
}

/// Content a list loads under rows that stay through every load state (a feed's filter bar, a tab's view picker, a board's choices), as
/// rows of that list: until the first answer the load's progress or failure as a status row (`FirstLoadStatus` `inList`), then
/// `content`'s rows, which place `RefreshStatusView` where they want it. Which of the three is Kotlin's `ContentShown`, as for
/// `ContentStateView`; `content` reads the loaded value from its state's typed getters.
///
/// `compact` draws the status as a row of a small card (a side pane's section) rather than the list's own message: see
/// `FirstLoadStatus`.
struct ContentStateRows<Content: View>: View {
    private let shown: ContentShown
    private let compact: Bool
    private let retry: () -> Void
    private let content: () -> Content

    init(
        _ state: KotlinContentState, errorKind: UiError.Kind, compact: Bool = false, retry: @escaping () -> Void,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.init(ContentShown.Companion.shared.of(state: state, errorKind: errorKind), compact: compact, retry: retry, content: content)
    }

    /// Rows over a `ContentShown` its state already gives.
    init(_ shown: ContentShown, compact: Bool = false, retry: @escaping () -> Void, @ViewBuilder content: @escaping () -> Content) {
        self.shown = shown
        self.compact = compact
        self.retry = retry
        self.content = content
    }

    var body: some View {
        switch shown.sealedType() {
        case .progress:
            FirstLoadStatus(error: nil, inList: true, compact: compact, retry: retry)
        case .failure(let failure):
            FirstLoadStatus(error: failure.value.error, inList: true, compact: compact, retry: retry)
        case .content:
            content()
        }
    }
}

/// Over loaded content: why the last refresh failed, with Retry, or a small spinner while one runs (unless `showsProgress` is off,
/// for a pull to refresh that shows its own). Nothing once it settles, or before anything has loaded.
struct RefreshStatusView: View {
    private let shown: ContentShown
    private let showsProgress: Bool
    private let retry: () -> Void

    init(state: KotlinContentState, errorKind: UiError.Kind, showsProgress: Bool = true, retry: @escaping () -> Void) {
        self.init(ContentShown.Companion.shared.of(state: state, errorKind: errorKind), showsProgress: showsProgress, retry: retry)
    }

    /// Over content whose `ContentShown` its state already gives.
    init(_ shown: ContentShown, showsProgress: Bool = true, retry: @escaping () -> Void) {
        self.shown = shown
        self.showsProgress = showsProgress
        self.retry = retry
    }

    var body: some View {
        if case .content(let content) = shown.sealedType() {
            if let error = content.value.refreshError {
                ErrorMessage(error, layout: .row, retry: retry)
            } else if content.value.refreshing, showsProgress {
                AppProgress(small: true).frame(maxWidth: .infinity)
            }
        }
    }
}

/// Whether a page's loaded content is refreshing (`ContentShown`'s rule), for `pullToRefresh(refreshing:refresh:)` over a `ContentState`.
@MainActor
func refreshing(_ content: KotlinContentState, _ errorKind: UiError.Kind) -> Bool {
    refreshing(ContentShown.Companion.shared.of(state: content, errorKind: errorKind))
}

/// Whether loaded content whose `ContentShown` its state already gives is refreshing.
@MainActor
func refreshing(_ shown: ContentShown) -> Bool {
    if case .content(let content) = shown.sealedType() {
        return content.value.refreshing
    }
    return false
}

extension ContentShown {
    /// Whether the content shows: it has loaded, whatever a refresh is doing.
    var showsContent: Bool {
        if case .content = sealedType() { true } else { false }
    }
}
