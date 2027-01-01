# ui/desktop-window Specification

## Purpose

How the desktop app's window behaves as a desktop app's: its title bar on each OS, its menu bar and keyboard shortcuts, and the size, place and sidebar it remembers.

## Requirements

### Requirement: The title bar on each OS
On macOS the window SHALL draw its content under a transparent title bar: the traffic lights SHALL sit inside the sidebar panel's top and the toolbar SHALL take the title bar's row, and dragging the toolbar's empty space SHALL move the window and double-clicking it SHALL zoom it as the system's setting says. On Windows and Linux the window SHALL keep the system's title bar, with the menu bar under it, then the panel and the toolbar.

#### Scenario: macOS
- **WHEN** the athlete opens the app on a Mac
- **THEN** the red, yellow and green buttons sit at the top of the dusk panel and the back button, search field and Add activity share their row

#### Scenario: Windows
- **WHEN** the athlete opens the app on Windows 11
- **THEN** the window has Windows' own title bar with its snap layouts, and File, Edit, View, Go, Window and Help under it

### Requirement: The menu bar
The window SHALL have a menu bar: File (New activity, Import a file, Export your data, Close window), Edit (the system's text commands), View (Feed, Explore, Clubs, You, Hide or Show sidebar), Go (Back, Forward), Window and Help (Activity Tracker Help, About). Settings… SHALL be in the app menu on macOS and under File elsewhere. On macOS the menus SHALL be the system menu bar's. A menu item SHALL be disabled while what it does isn't possible, such as Back on a tab's first page or New activity during a full-screen flow.

#### Scenario: Settings on macOS
- **WHEN** the athlete opens the Activity Tracker menu on a Mac
- **THEN** it lists Settings… with ⌘,

#### Scenario: Back at a tab's root
- **WHEN** the feed shows its first page
- **THEN** Go › Back is disabled

### Requirement: Keyboard shortcuts
The window SHALL answer these shortcuts, written with ⌘ on macOS and Ctrl elsewhere: ⌘N New activity, ⌘O Import a file, ⌘F focus the toolbar's search field, ⌘1 to ⌘4 Feed, Explore, Clubs and You, ⌘[ and ⌘] Back and Forward, ⌘, Settings, ⌘W Close window, and ⌃⌘S (Ctrl+Alt+S elsewhere) hide or show the sidebar. Each menu item SHALL show its shortcut, and each toolbar button's tooltip SHALL name it. A shortcut SHALL NOT fire while a text field holds the keys it uses, other than ⌘ combinations the field doesn't handle.

#### Scenario: Switching tabs
- **WHEN** the athlete presses ⌘3
- **THEN** the Clubs tab shows where they left it

#### Scenario: A tooltip
- **WHEN** the pointer rests on the toolbar's back button
- **THEN** a tooltip reads "Back (⌘[)"

### Requirement: The window remembers itself
The window SHALL reopen at the size and position it closed at, on the same display when that display is still connected and centred on the main display otherwise, with its sidebar shown or hidden as it was. It SHALL NOT shrink below 400 by 600dp and SHALL support the system's full screen.

#### Scenario: Reopening
- **WHEN** the athlete closes a 1,000 by 700dp window with the sidebar hidden and opens the app again
- **THEN** it opens 1,000 by 700dp in the same place with the sidebar hidden

#### Scenario: A disconnected display
- **WHEN** the window was last on an external display that is no longer connected
- **THEN** it opens centred on the main display

### Requirement: The window works from the keyboard
Alongside its shortcuts, the desktop window SHALL meet `ui/accessibility`'s keyboard requirement: Tab moves through the sidebar, the toolbar and the open screen in reading order, Enter and Space act, and Escape closes an open dialog, sheet or menu.

#### Scenario: Escape in a sheet
- **WHEN** the gear picker sheet is open on desktop and the athlete presses Escape
- **THEN** the sheet closes and focus returns to the control that opened it
