import SwiftUI

/// An activity's photos full screen on black (feed/activity-media, moderation/labels), drawn from the states `MediaGalleryPresenter`
/// publishes: swiped a photo at a time; a tap zooms the photo showing, for pinch, double tap and pan, and swiping waits until a tap lets
/// it go; Close (which leaves zoom first), the counter over more than one photo, and Report on someone else's photo in a menu; a labelled
/// photo covered until the viewer reveals it, a tap revealing rather than zooming; and the owner's taken-down photos as placeholders.
/// Every word and condition is Kotlin's (`MediaGalleryTexts`), as the shared gallery's are. The host hides the tabs over it.
struct MediaGalleryView: View {
    let state: MediaGalleryState

    var body: some View {
        GalleryFrame(
            state.content, errorKind: .LoadActivity, error: state.error, retry: retry, back: { send(MediaGalleryEvent.Back.shared) }
        ) {
            let photos = state.items.elements(as: MediaPhoto.self)
            if !photos.isEmpty {
                pager(photos)
                    .overlay(alignment: .bottomLeading) {
                        if !state.zoomed, !state.takenDown, state.shownAlt != nil { altCaption }
                    }
            }
        } bar: {
            bar
        }
        .statusBarHidden(state.zoomed)
        .reporting(state.reporting)
    }

    /// Close, and the counter and photo menu at the other end.
    private var bar: some View {
        let texts = MediaGalleryTexts.shared
        return GalleryChrome(
            counter: texts.counter(state: state), showsMenu: texts.offersReport(state: state),
            close: { send(MediaGalleryEvent.Back.shared) }
        ) {
            Button {
                send(MediaGalleryEvent.ReportPhoto.shared)
            } label: {
                Text(texts.reportPhoto)
            }
        }
    }

    /// A page per photo, swiped, bound to the state's page; while one is zoomed it alone shows, so a pan moves the photo, not the pager.
    @ViewBuilder private func pager(_ photos: [MediaPhoto]) -> some View {
        let page = min(Int(state.page), photos.count - 1)
        if state.zoomed, !state.takenDown {
            ZoomablePhoto(url: photos[page].url) { send(MediaGalleryEvent.ToggleZoom.shared) }
                .ignoresSafeArea()
                .accessibilityLabel(Text(MediaGalleryTexts.shared.photoLabel(state: state, index: Int32(page))))
        } else {
            TabView(selection: Binding(get: { page }, set: { send(MediaGalleryEvent.PageChanged(page: Int32($0))) })) {
                ForEach(Array(photos.enumerated()), id: \.offset) { index, photo in
                    GalleryPhoto(photo: photo, index: index, state: state) { send(MediaGalleryEvent.ToggleZoom.shared) }
                        .tag(index)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            .ignoresSafeArea()
        }
    }

    /// The showing photo's ALT badge, when it has a description (feed/photo-descriptions): tapping it opens the description over the
    /// photo on a scrim, up to 280 points and scrolling past that, and tapping again closes it.
    private var altCaption: some View {
        let texts = MediaGalleryTexts.shared
        return VStack(alignment: .leading, spacing: 8) {
            if let alt = texts.alt(state: state) {
                ScrollView {
                    Text(alt)
                        .font(.body)
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                }
                .scrollBounceBehavior(.basedOnSize)
                .frame(maxHeight: 280)
                .fixedSize(horizontal: false, vertical: true)
                .background(.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
            Button {
                send(MediaGalleryEvent.ToggleAlt.shared)
            } label: {
                Text(texts.altBadge)
                    .font(.subheadline.bold())
                    .foregroundStyle(.white)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(.black.opacity(0.7), in: RoundedRectangle(cornerRadius: 6, style: .continuous))
                    .frame(minHeight: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(texts.altToggle(state: state)))
        }
        .padding(16)
    }

    private func send(_ event: any MediaGalleryEvent) {
        state.eventSink(event)
    }

    private func retry() {
        send(MediaGalleryEvent.Retry.shared)
    }
}

/// One page of the gallery: the taken-down placeholder, the label's cover with Show, or the photo fitted to the screen, which a tap zooms.
private struct GalleryPhoto: View {
    let photo: MediaPhoto
    let index: Int
    let state: MediaGalleryState
    let tap: () -> Void

    var body: some View {
        let texts = MediaGalleryTexts.shared
        if state.takenDown {
            Text(texts.takenDown).foregroundStyle(.white).multilineTextAlignment(.center).padding(24)
        } else if let cover = texts.cover(state: state) {
            // Covered, the photo is neither seen nor reachable: a tap reveals it.
            CoveredPhoto(reason: Text(cover), show: Text(texts.show), style: .screen, reveal: tap) {
                RemoteImage(photo.url, fits: true) { Color.clear }
            }
        } else {
            RemoteImage(photo.url, fits: true) { Color.clear }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .contentShape(Rectangle())
                .onTapGesture(perform: tap)
                .accessibilityElement()
                .accessibilityLabel(Text(texts.photoLabel(state: state, index: Int32(index))))
                .accessibilityHint(Text(texts.zoomHint))
                .accessibilityAddTraits([.isImage, .isButton])
                .accessibilityAction { tap() }
        }
    }
}

#if DEBUG
    #Preview("Media gallery") {
        SamplePages(Samples.mediaGallery) { state in NavigationStack { MediaGalleryView(state: state) } }
    }
#endif
