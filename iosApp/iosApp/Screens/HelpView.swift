import SwiftUI

/// Settings → Help (ui/help): the questions as strips, each opening to its answer, one at a time. The words are Kotlin's (`HelpTexts`),
/// shared with the Compose page.
struct HelpView: View {
    let state: HelpState
    @State private var open: String?

    var body: some View {
        Form {
            Section {
                ForEach(HelpTexts.shared.topics.elements(as: HelpTopic.self), id: \.key) { topic in
                    DisclosureGroup(isExpanded: .strip(topic.key, of: $open)) {
                        Text(topic.answer).font(.subheadline).foregroundStyle(.secondary)
                    } label: {
                        StripLabel(Text(topic.question), summary: nil)
                    }
                }
            }
        }
        .pageTitle(Text(HelpTexts.shared.title))
    }
}

#if DEBUG
    #Preview("Help") {
        SamplePages(Samples.help) { state in NavigationStack { HelpView(state: state) } }
    }
#endif
