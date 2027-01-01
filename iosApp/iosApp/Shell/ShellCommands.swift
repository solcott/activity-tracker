import PresenterHost
import SwiftUI

/// What the front window's session does for a keyboard shortcut, and whether it takes any now. The session is known only to the views, so
/// they hand it to the app's commands as a focused value (`SessionView`).
struct ShellShortcuts {
    /// Off over a full-screen flow, whose own page has its way out (`SessionHost.takesShortcuts`).
    let enabled: Bool
    let run: (ShellShortcut) -> Void
}

extension FocusedValues {
    /// The signed-in session of the window in front; nil while signed out.
    @Entry var shellShortcuts: ShellShortcuts?
}

/// An iPad's keyboard shortcuts (ui/ios-native-shell), which iPadOS lists in the menu bar and while ⌘ is held: desktop's set, in its
/// words. What each does is Kotlin's (`SessionHost.run`). Back is the navigation stack's own.
struct ShellCommands: Commands {
    @FocusedValue(\.shellShortcuts) private var shortcuts

    var body: some Commands {
        CommandGroup(replacing: .newItem) {
            command(.desktopNewActivity, "n", .NewActivity)
            command(.desktopImportFile, "o", .ImportFile)
        }
        CommandGroup(replacing: .appSettings) {
            command(.desktopSettings, ",", .Settings)
        }
        CommandGroup(after: .textEditing) {
            command(.desktopFind, "f", .FindAthletes)
        }
        CommandGroup(before: .sidebar) {
            command(.navFeed, "1", .Feed)
            command(.navExplore, "2", .Explore)
            command(.navClubs, "3", .Clubs)
            command(.navYou, "4", .You)
        }
        CommandGroup(replacing: .help) {
            Button(.desktopHelp) { shortcuts?.run(.Help) }.disabled(!enabled)
        }
    }

    private var enabled: Bool { shortcuts?.enabled ?? false }

    private func command(_ title: LocalizedStringResource, _ key: KeyEquivalent, _ shortcut: ShellShortcut) -> some View {
        Button(title) { shortcuts?.run(shortcut) }
            .keyboardShortcut(key)
            .disabled(!enabled)
    }
}
