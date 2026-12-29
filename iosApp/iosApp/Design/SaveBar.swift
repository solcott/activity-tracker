import SwiftUI

/// A form's Save, with what it saves in two lines beside it (DESIGN.md "Save bar"; the shared `AppSaveBar`): the title ("2 changes")
/// over a muted line ("Title, Who sees it"), and the filled Save at the trailing end. At the bottom of a page it sits in a
/// `safeAreaInset` on the bar material with a hairline above; `inPane` draws it as a grey tile at the top of a wide page's side pane. The two
/// lines are read together, and VoiceOver hears them change.
///
/// A create form takes the same bar to publish: what it makes public over its parts ("Publishes the site" over "Ring, centre, name · for
/// anyone to reuse"), or why it can't yet, and Publish; `busy` shows progress inside it while publishing.
struct SaveBar: View {
    let title: Text
    let line: Text?
    let saveLabel: any AppText
    var enabled = true
    var inPane = false
    var busy = false
    let save: () -> Void

    @Environment(\.dynamicTypeSize) private var textSize

    init(
        title: Text, line: Text?, saveLabel: any AppText, enabled: Bool = true, inPane: Bool = false, busy: Bool = false,
        save: @escaping () -> Void
    ) {
        self.title = title
        self.line = line
        self.saveLabel = saveLabel
        self.enabled = enabled
        self.inPane = inPane
        self.busy = busy
        self.save = save
    }

    /// An edit form's bar over Kotlin's `SavesChanges` (edit activity, gear, a gear collection): its changes in two lines, and Save,
    /// "Saving…" while it runs, pressable when the state says so.
    init(changes: any SavesChanges, inPane: Bool = false, save: @escaping () -> Void) {
        self.init(
            title: Text(changes.changesTitle), line: Text(changes.changesLine), saveLabel: LabelText.shared.save(saving: changes.saving),
            enabled: changes.canSave, inPane: inPane, save: save)
    }

    /// A create form's bar over Kotlin's `PublishesNew` (the activity form, an import, Join activity, an event, a stewardship
    /// application): what it makes or why it can't yet, and its one action with progress while it runs.
    init(publishes: any PublishesNew, inPane: Bool = false, save: @escaping () -> Void) {
        self.init(
            title: Text(publishes.publishTitle), line: publishes.publishLine.map { Text($0) }, saveLabel: publishes.publishLabel,
            enabled: publishes.canPublish, inPane: inPane, busy: publishes.publishing, save: save)
    }

    var body: some View {
        if inPane {
            content.insetTile()
        } else {
            content.bottomBar()
        }
    }

    private var content: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                title.font(.subheadline.weight(.semibold))
                if let line {
                    line.font(.footnote).foregroundStyle(.secondary).lineLimit(textSize.isAccessibilitySize ? 3 : 2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(.updatesFrequently)
            AppButton(saveLabel, filled: true, action: save)
                .controlSize(.large)
                .disabled(!enabled)
                // While it runs, the progress sits inside the pill, which keeps its width.
                .overlay {
                    if busy {
                        Capsule().fill(Color(.tertiarySystemFill)).overlay { AppProgress(small: true) }
                    }
                }
        }
    }
}

/// A form with its `SaveBar` (DESIGN.md "Save bar"): the bar at the bottom in a `safeAreaInset`, or once a side pane fits (`SidePane`)
/// atop a `paneWidth` pane beside the form, as Edit activity lays it out; `bar(true)` may add what goes under the bar in the pane (Edit
/// activity's preview). `showsBar` false (a create form that has nothing to publish) draws the form alone.
struct FormWithSaveBar<Content: View, Bar: View>: View {
    var showsBar = true
    var paneWidth: CGFloat = SidePane.width
    /// The form's mentions, whose list lies over its foot while it's open (`formFoot`).
    var mentions: MentionPickerState?
    @ViewBuilder let form: () -> Content
    @ViewBuilder let bar: (_ inPane: Bool) -> Bar

    var body: some View {
        if showsBar {
            SidePaneReader { wide in
                if wide {
                    HStack(alignment: .top, spacing: 0) {
                        form().formFoot(mentions)
                        ScrollView {
                            VStack(alignment: .leading, spacing: 12) { bar(true) }.padding(16)
                        }
                        .frame(width: paneWidth)
                        .background(Color(.systemGroupedBackground))
                    }
                } else {
                    form().formFoot(mentions) { VStack(spacing: 0) { bar(false) } }
                }
            }
        } else {
            form()
        }
    }
}

extension View {
    /// The page's `SaveBar` over Kotlin's `SavesChanges` at the bottom, in a `safeAreaInset`, while `shown` (a form with nothing to save
    /// yet shows none), with the reminder of photos with no description directly above it while `descriptions` says to remind
    /// (feed/photo-descriptions), and the list of the form's `mentions` over it while that's open (feed/mentions).
    func saveBar(
        changes: any SavesChanges, shown: Bool = true, descriptions: PhotoDescriptions? = nil, mentions: MentionPickerState? = nil,
        save: @escaping () -> Void
    ) -> some View {
        saveBar(SaveBar(changes: changes, save: save), shown: shown, descriptions: descriptions, mentions: mentions)
    }

    /// The same over Kotlin's `PublishesNew`.
    func saveBar(
        publishes: any PublishesNew, shown: Bool = true, descriptions: PhotoDescriptions? = nil, mentions: MentionPickerState? = nil,
        save: @escaping () -> Void
    ) -> some View {
        saveBar(SaveBar(publishes: publishes, save: save), shown: shown, descriptions: descriptions, mentions: mentions)
    }

    private func saveBar(
        _ bar: @autoclosure () -> SaveBar, shown: Bool, descriptions: PhotoDescriptions?, mentions: MentionPickerState?
    ) -> some View {
        formFoot(mentions) {
            if shown {
                VStack(spacing: 0) {
                    if let descriptions, descriptions.remind {
                        PhotoReminderNote(descriptions: descriptions).padding([.horizontal, .bottom], 16)
                    }
                    bar()
                }
            }
        }
    }

    /// A page's bottom bar, as `SaveBar` and the review's answers sit in a `safeAreaInset`: padded, full width, on the bar material with
    /// a hairline above.
    func bottomBar() -> some View {
        padding(.horizontal, 16)
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity)
            .background(.bar)
            .overlay(alignment: .top) { Divider() }
    }
}
