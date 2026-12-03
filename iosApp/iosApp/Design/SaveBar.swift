import SwiftUI

/// A form's Save, with what it saves in two lines beside it (DESIGN.md "Save bar"; the shared `AppSaveBar`): the title ("2 changes")
/// over a muted line ("Title, Who sees it"), and the filled Save at the trailing end. At the bottom of a page it sits in a
/// `safeAreaInset` on the bar material with a hairline above; `inPane` draws it as a card at the top of a wide page's side pane. The two
/// lines are read together, and VoiceOver hears them change.
struct SaveBar: View {
    let title: Text
    let line: Text?
    let saveLabel: any AppText
    var enabled = true
    var inPane = false
    let save: () -> Void

    var body: some View {
        if inPane {
            AppCard { content }
        } else {
            content
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity)
                .background(.bar)
                .overlay(alignment: .top) { Divider() }
        }
    }

    private var content: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                title.font(.subheadline.weight(.semibold))
                if let line {
                    line.font(.footnote).foregroundStyle(.secondary).lineLimit(2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.updatesFrequently)
            AppButton(saveLabel, filled: true, action: save)
                .controlSize(.large)
                .disabled(!enabled)
        }
    }
}
