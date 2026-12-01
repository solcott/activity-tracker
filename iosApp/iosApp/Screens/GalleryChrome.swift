import AppCommonApi
import SwiftUI

/// A full-screen gallery on black (an activity's photos, a trail's): its pages (`pages`, once the load has something to show), and over
/// them `bar` at the top and, at the bottom, the load's refresh status, a failed action (`error`) and the shown photo's `caption`. Dark
/// whatever the theme, with the stack's bar hidden, and VoiceOver's escape going `back`.
struct GalleryFrame<Pages: View, Bar: View, Caption: View>: View {
    private let content: KotlinContentState
    private let errorKind: UiError.Kind
    private let error: UiError?
    private let retry: () -> Void
    private let back: () -> Void
    private let pages: () -> Pages
    private let bar: Bar
    private let caption: Caption

    init(
        _ content: KotlinContentState, errorKind: UiError.Kind, error: UiError?, retry: @escaping () -> Void, back: @escaping () -> Void,
        @ViewBuilder pages: @escaping () -> Pages, @ViewBuilder bar: () -> Bar, @ViewBuilder caption: () -> Caption
    ) {
        self.content = content
        self.errorKind = errorKind
        self.error = error
        self.retry = retry
        self.back = back
        self.pages = pages
        self.bar = bar()
        self.caption = caption()
    }

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            ContentStateView(content, errorKind: errorKind, retry: retry, content: pages)
            VStack(spacing: 8) {
                bar
                Spacer()
                RefreshStatusView(state: content, errorKind: errorKind, retry: retry)
                if let error { ErrorMessage(error, layout: .row) }
                caption
            }
            .padding(12)
        }
        .environment(\.colorScheme, .dark)
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityAction(.escape, back)
    }
}

extension GalleryFrame where Caption == EmptyView {
    /// A gallery with no caption under its photos (an activity's).
    init(
        _ content: KotlinContentState, errorKind: UiError.Kind, error: UiError?, retry: @escaping () -> Void, back: @escaping () -> Void,
        @ViewBuilder pages: @escaping () -> Pages, @ViewBuilder bar: () -> Bar
    ) {
        self.init(content, errorKind: errorKind, error: error, retry: retry, back: back, pages: pages, bar: bar) { EmptyView() }
    }
}

extension View {
    /// A gallery caption's panel over the photo: white words on a dark rounded panel across the width.
    func galleryCaption() -> some View {
        foregroundStyle(.white)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(.black.opacity(0.55), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

/// A full-screen gallery's bar on black (an activity's photos, a trail's): Close, and at the other end the position ("1 of 16") when
/// there is more than one photo and, while `showsMenu`, the photo's menu of `menu`'s items. Its words are `MediaGalleryTexts`'.
struct GalleryChrome<MenuItems: View>: View {
    private let counter: (any AppText)?
    private let showsMenu: Bool
    private let close: () -> Void
    private let menu: MenuItems

    init(counter: (any AppText)?, showsMenu: Bool, close: @escaping () -> Void, @ViewBuilder menu: () -> MenuItems) {
        self.counter = counter
        self.showsMenu = showsMenu
        self.close = close
        self.menu = menu()
    }

    var body: some View {
        let texts = MediaGalleryTexts.shared
        HStack(spacing: 12) {
            Button(action: close) {
                AppIconLabel(.close)
            }
            .accessibilityLabel(Text(texts.close))
            Spacer(minLength: 8)
            if let counter {
                Text(counter).font(.subheadline.monospacedDigit())
            }
            if showsMenu {
                Menu {
                    menu
                } label: {
                    AppIconLabel(.more)
                }
                .accessibilityLabel(Text(texts.more))
            }
        }
        .foregroundStyle(.white)
    }
}
