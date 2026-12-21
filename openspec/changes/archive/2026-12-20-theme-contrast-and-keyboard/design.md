## Context

The atproto product guidelines ask for readable contrast in light and dark and for keyboard navigation. Measured before this change (WCAG 2.2 relative luminance):

- `BrandLight`: every pair in the spec passes, the lowest text pair being `tertiary` on `surfaceContainerHighest`.
- `BrandDark`: one pair fails, `outline` (#938F99) on `surfaceVariant` (#48454E) at 2.96:1, under the 3:1 a control boundary needs.
- iOS: the four colours the app defines itself all pass (lowest: the accent on the grouped background, 6.37:1 in light). Everything else on iOS is a system colour.

Keyboard: `FocusRing` already rings every control that isn't a text field, shown only after a key press (`FocusVisibility`). Material's controls on desktop and web already take focus and answer Enter and Space; `BasicAlertDialog` and `ModalBottomSheet` take Escape as a dismiss request on desktop and web.

## Goals / Non-Goals

**Goals:** a test over every text and boundary pair of both schemes and of the iOS colours; the one failing pair fixed; UI tests that hold the wrappers' keyboard behaviour; a keyboard walk of the main screens on desktop and web with what it finds fixed in the wrappers.

**Non-Goals:** screen readers, Dynamic Type, a high-contrast theme, contrast of data colours (zones, grades, trail ratings and place signs have their own tests).

## Decisions

- **Dark `outline` becomes #96929C** (3.08:1 on `surfaceVariant`, 6.07:1 on the surface). It is the nearest step of the same neutral that passes; the difference cannot be seen beside the old value, so it needs no Impeccable round. The proposal's design round was only for failing pairs that need a new colour, and none does.
- **The pairs are listed, not derived.** A test that checks every colour against every other would flag pairs no screen draws (`primary` on `error`). The spec lists the pairs screens use; a new role a screen starts drawing text with goes into the list.
- **The test lives in `commonTest`**, next to `PlaceSignColorsTest`, using Compose's `luminance()` (the WCAG formula), so it runs on every target the module tests.
- **iOS reads the asset catalog** through `UIColor(named:)` resolved in a light and a dark trait collection, so the test checks what ships, not a copy of the values. System colours are resolved the same way for the backgrounds they sit on.
- **Wrapper tests drive real keys** (`performKeyInput { pressKey(...) }`) on the JVM under `runComposeUiTest`, as `FocusVisibilityTest` does: focus with Tab from a focused start, then Enter, Space or Escape.

## Risks / Trade-offs

- A screenshot whose outline sits on `surfaceVariant` in dark changes by one step: the screenshot references are rewritten after checking the diff is only that.
- The keyboard walk is done once by hand; only the wrappers are held by tests. A screen that builds a control outside the wrappers can still miss keys, which `UseAdaptiveComponents` already makes rare.
