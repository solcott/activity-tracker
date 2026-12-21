# Proposal

## Why

The atproto product guidelines' Polish section asks for alt text, keyboard navigation and readable contrast in both light and dark modes. Alt text is done (`feed/photo-descriptions`). Contrast is checked only in places: `ui/app-shell` requires WCAG AA for text on dusk, and `PlaceSignColorsTest`, `TrailRatingColorsTest` and `GradeBandsTest` check their own palettes. Nothing checks the app's main colour schemes, `BrandLight` and `BrandDark` (`ui/designsystem/.../theme/Color.kt:17,57`), or the iOS app's `AppColors.swift`, so a colour change can drop a text pair below what people can read and no test notices. Keyboard support exists where specs ask for it (the desktop menu bar and shortcuts, `ui/desktop-window`; focus rings, the week chart and the sign-in field, `ui/web-shell`), but only a few screens handle focus at all, and nobody has walked the app with a keyboard alone.

## What Changes

- **Contrast tests over the whole schemes.** A test in `:ui-designsystem` checks every pair a screen draws text or icons with (each `on*` colour on its container, text on surface and surface variants, outline-drawn controls on their background) in both `BrandLight` and `BrandDark`: 4.5:1 for text, 3:1 for large text, icons and control boundaries (WCAG 2.2 AA). The iOS colours get the same check in the Swift tests, against the values `AppColors.swift` holds. A pair that fails is fixed, or listed with its reason (a decorative tint, a disabled state, which WCAG exempts).
- **A keyboard walk on web and desktop.** Every screen reachable on web and desktop is checked for: every action reachable by Tab in reading order, a visible focus ring, Enter and Space activating, Escape closing sheets and dialogs, and focus returning where it came from when one closes. What fails is fixed in the `ui/adaptive` wrappers where possible, so screens inherit it, and the rest screen by screen.
- **A test keeps the wrappers keyboard-ready.** UI tests over the `ui/adaptive` wrappers (buttons, rows, chips, sheets, dialogs, text fields) check that each takes focus and responds to the keys above.
- **The rule is written down.** `adaptive-ui.md` gains the contrast and keyboard expectations, and `atproto-guidelines-enforcement`'s rule points to them.

Out of scope: screen reader passes (TalkBack, VoiceOver), Dynamic Type and font scaling, a separate high-contrast theme; an in-app light or dark choice (the app follows the system).

## Design round

Yes, only for colour pairs the test finds failing: their replacement values in light and dark. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `ui/accessibility`: the contrast thresholds the schemes meet, which pairs are exempt and why, and the keyboard behaviour every screen on web and desktop has.

### Modified Capabilities
- `ui/web-shell`: keyboard behaviour beyond the focus rings it specifies.
- `ui/desktop-window`: the same for desktop.

## Impact

- **Design system:** contrast test in `:ui-designsystem`; possibly adjusted colours in `Color.kt` and `AppColors.swift`, with screenshot references updated.
- **Wrappers:** focus and key handling in `ui/adaptive`; UI tests for them.
- **iOS:** a Swift contrast test.
- **App behaviour:** easier to read and to use without a pointer.
