# ui/accessibility Specification

## Purpose

Anyone can read and work the app: its colours keep text and control boundaries at WCAG contrast in light and dark, and on web and desktop every control works from the keyboard, which the `ui/adaptive` wrappers provide so a screen built from them needs no key handling of its own.

## Requirements

### Requirement: Text reads at 4.5:1 in both schemes
In both colour schemes the Compose apps draw with (`BrandLight`, `BrandDark`), every pair a screen draws text in SHALL reach 4.5:1 (WCAG 2.2 AA): each `on*` colour on its own colour, and `onSurface`, `onSurfaceVariant`, `primary`, `secondary`, `tertiary` and `error` on the surface and every surface container.

#### Scenario: Secondary text on a card
- **WHEN** a card on `surfaceContainerHighest` shows a line in `onSurfaceVariant`
- **THEN** it reads at least 4.5:1 in light and in dark

### Requirement: Control boundaries read at 3:1
`outline`, which draws control boundaries, SHALL reach 3:1 on the surface and every surface container in both schemes, and `inversePrimary` 3:1 on the inverse surface. `outlineVariant` (decorative dividers), `scrim` and disabled colours SHALL be exempt, as WCAG exempts decoration and inactive controls.

#### Scenario: Dark outline
- **WHEN** an outlined text field sits on `surfaceVariant` in dark mode
- **THEN** its border reads at least 3:1

### Requirement: A test holds the schemes' contrast
A test SHALL check every pair the two requirements above list, in both schemes, and fail naming the scheme, the pair and its ratio.

#### Scenario: A colour change that drops a pair
- **WHEN** someone changes the dark scheme's `outline` to a colour that reads 2.9:1 on `surfaceVariant`
- **THEN** the contrast test fails and names BrandDark, outline on surfaceVariant and 2.9

### Requirement: The iOS app's own colours meet the same thresholds
The colours the iOS app defines itself (`AccentColor`, `OnAccentColor`, `SecondaryContainerColor`, `LikeColor`) SHALL meet the thresholds above against the system colours they sit on, in light and dark, and a Swift test SHALL check them from the asset catalog. System colours are Apple's to keep readable and SHALL NOT be checked.

#### Scenario: A lighter accent
- **WHEN** someone lightens `AccentColor` so the white label on it reads 4:1
- **THEN** the Swift contrast test fails

### Requirement: Every control works from the keyboard
On web and desktop every control a screen offers SHALL be reachable with Tab and Shift+Tab and ringed (`FocusRing`) while the keyboard holds it. Enter or Space SHALL activate a button, an opening row, a chip or a menu item, and Space SHALL toggle a switch or checkbox.

#### Scenario: Activating a button
- **WHEN** the keyboard has moved focus to an `AppButton` and the athlete presses Enter
- **THEN** the button's action runs once

#### Scenario: Toggling a switch
- **WHEN** focus is on an `AppSwitch` and the athlete presses Space
- **THEN** the switch changes

### Requirement: Escape closes what is open
On web and desktop Escape SHALL close an open dialog, sheet or menu the same way its Cancel does, and focus SHALL return to the control that opened it.

#### Scenario: Closing a dialog
- **WHEN** a confirm dialog is open and the athlete presses Escape
- **THEN** the dialog closes as Cancel would, and nothing it confirms happens

### Requirement: The wrappers carry the keyboard behaviour
The `ui/adaptive` wrappers SHALL provide the keyboard behaviour above, so a screen built from them has it without code of its own, and UI tests over the wrappers SHALL hold it.

#### Scenario: A new screen
- **WHEN** a screen is built only from `AppButton`, `AppItemRow`, `AppSwitch` and `AppConfirmDialog`
- **THEN** it works from the keyboard with no key handling of its own
