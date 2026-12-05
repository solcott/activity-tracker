import AppCommonApi
import SwiftUI

/// Content a screen loads, laid out as ui/content-loading says: progress until the first answer, what failed with Retry when nothing
/// has loaded, and from then on the content, kept through every refresh. Which of the three is Kotlin's `ContentShown`, the rule the
/// shared UI follows too.
///
/// `content` draws the loaded value and places `RefreshStatusView` where a failed or running refresh should show over it. The value
/// reaches Swift untyped, since Swift export erases the state's type parameter, so the view names the type it expects.
struct ContentStateView<Value, Content: View>: View {
    private let state: KotlinContentState
    private let errorKind: UiError.Kind
    private let retry: () -> Void
    private let content: () -> Content?

    init(
        _ state: KotlinContentState, as value: Value.Type = Value.self, errorKind: UiError.Kind, retry: @escaping () -> Void,
        @ViewBuilder content: @escaping (Value) -> Content
    ) {
        self.state = state
        self.errorKind = errorKind
        self.retry = retry
        self.content = { (state.data as? Value).map(content) }
    }

    var body: some View {
        switch ContentShown.Companion.shared.of(state: state, errorKind: errorKind).sealedType() {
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
        self.state = state
        self.errorKind = errorKind
        self.retry = retry
        self.content = content
    }
}

/// Content a list loads under rows that stay through every load state (a feed's filter bar, a tab's view picker, a board's choices), as
/// rows of that list: until the first answer the load's progress or failure as a status row (`FirstLoadStatus` `inList`), then
/// `content`'s rows, which place `RefreshStatusView` where they want it. Which of the three is Kotlin's `ContentShown`, as for
/// `ContentStateView`; `content` reads the loaded value from its state's typed getters.
struct ContentStateRows<Content: View>: View {
    private let state: KotlinContentState
    private let errorKind: UiError.Kind
    private let retry: () -> Void
    private let content: () -> Content

    init(_ state: KotlinContentState, errorKind: UiError.Kind, retry: @escaping () -> Void, @ViewBuilder content: @escaping () -> Content) {
        self.state = state
        self.errorKind = errorKind
        self.retry = retry
        self.content = content
    }

    var body: some View {
        switch ContentShown.Companion.shared.of(state: state, errorKind: errorKind).sealedType() {
        case .progress:
            FirstLoadStatus(error: nil, inList: true, retry: retry)
        case .failure(let failure):
            FirstLoadStatus(error: failure.value.error, inList: true, retry: retry)
        case .content:
            content()
        }
    }
}

/// Over loaded content: why the last refresh failed, with Retry, or a small spinner while one runs (unless `showsProgress` is off,
/// for a pull to refresh that shows its own). Nothing once it settles, or before anything has loaded.
struct RefreshStatusView: View {
    let state: KotlinContentState
    let errorKind: UiError.Kind
    var showsProgress = true
    let retry: () -> Void

    var body: some View {
        if case .content(let content) = ContentShown.Companion.shared.of(state: state, errorKind: errorKind).sealedType() {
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
    if case .content(let shown) = ContentShown.Companion.shared.of(state: content, errorKind: errorKind).sealedType() {
        return shown.value.refreshing
    }
    return false
}
