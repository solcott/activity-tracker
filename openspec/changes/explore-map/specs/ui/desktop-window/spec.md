# ui/desktop-window Specification

## MODIFIED Requirements

### Requirement: Keyboard shortcuts
The window SHALL answer these shortcuts, written with ⌘ on macOS and Ctrl elsewhere: ⌘N New activity, ⌘O Import a file, ⌘F focus the toolbar's search field, ⌘1 to ⌘4 Feed, Explore, Clubs and You, ⌘[ and ⌘] Back and Forward, ⌘, Settings, ⌘W Close window, and ⌃⌘S (Ctrl+Alt+S elsewhere) hide or show the sidebar. Each menu item SHALL show its shortcut, and each toolbar button's tooltip SHALL name it. A shortcut SHALL NOT fire while a text field holds the keys it uses, other than ⌘ combinations the field doesn't handle.

#### Scenario: Switching tabs
- **WHEN** the athlete presses ⌘3
- **THEN** the Clubs tab shows where they left it

#### Scenario: A tooltip
- **WHEN** the pointer rests on the toolbar's back button
- **THEN** a tooltip reads "Back (⌘[)"
