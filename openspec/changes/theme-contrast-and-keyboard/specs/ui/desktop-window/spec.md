## ADDED Requirements

### Requirement: The window works from the keyboard
Alongside its shortcuts, the desktop window SHALL meet `ui/accessibility`'s keyboard requirement: Tab moves through the sidebar, the toolbar and the open screen in reading order, Enter and Space act, and Escape closes an open dialog, sheet or menu.

#### Scenario: Escape in a sheet
- **WHEN** the gear picker sheet is open on desktop and the athlete presses Escape
- **THEN** the sheet closes and focus returns to the control that opened it
