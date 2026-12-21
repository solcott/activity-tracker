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
