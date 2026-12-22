import SwiftUI

/// Share in a page's bar (ui/share-link): the system share sheet with the page's link, which its state gives (`shareLink`), and nothing
/// when there is none (a build with no https link host).
struct ShareLinkButton: View {
    let link: String?

    var body: some View {
        if let link, let url = URL(string: link) {
            ShareLink(item: url) {
                AppIconLabel(.share)
            }
            .accessibilityLabel(Text(ShareTexts.shared.share))
        }
    }
}

/// Share as a menu (ui/share-link), for a page with more to do under it: the share row first, which opens the system share sheet, then
/// `more`. With no link the menu holds `more` alone.
struct ShareLinkMenu<More: View>: View {
    let link: String?
    @ViewBuilder let more: More

    var body: some View {
        Menu {
            if let link, let url = URL(string: link) {
                ShareLink(item: url) {
                    Label {
                        Text(ShareTexts.shared.share)
                    } icon: {
                        Image(AppIcon.share)
                    }
                }
            }
            more
        } label: {
            AppIconLabel(.share)
        }
        .accessibilityLabel(Text(ShareTexts.shared.menuLabel))
    }
}
