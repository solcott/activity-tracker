## 1. Contrast

- [x] 1.1 `BrandSchemeContrastTest` in `:ui-designsystem` `commonTest`: every pair `ui/accessibility` lists, in `BrandLight` and `BrandDark`, failing with the scheme, pair and ratio
- [x] 1.2 Dark `outline` to #96929C in `Color.kt`; check the dark screenshots that change and rewrite their references
- [x] 1.3 Swift `AppColorsContrastTests` over the asset catalog's accent, on-accent, secondary container and like colours in light and dark

## 2. Keyboard

- [x] 2.1 `KeyboardWrappersTest` in `:ui-designsystem` `jvmTest`: Tab reaches and Enter and Space activate `AppButton`, `AppTextButton`, `AppIconButton`, `AppFilterChip` and a clickable `AppItemRow`; Space toggles `AppSwitch` and `AppCheckbox`; Escape dismisses `AppAlertDialog`/`AppConfirmDialog` and `AppBottomSheet`
- [x] 2.2 Keyboard walk on desktop (feed, activity, record form, search, clubs, profile, settings, a sheet and a dialog); fix what fails in the wrappers, note anything screen-specific
  - Fixed in the wrappers: `FocusRing` draws a second, inner stroke in `surface`, since one primary stroke vanished on a filled primary button; `AppTextField` moves focus on Tab and Shift+Tab, since a field of several lines (the default) took Tab as a character and a filtered one (Add activity's Distance) kept focus for good; `AppSegmentedControl`'s segments, `AppViewRow`'s pills, `AppSwitch`, `AppCheckbox`, `AppSlider` and `AppMenu`'s items gained the ring; `AppDatePickerDialog`'s buttons are `AppTextButton`s
  - Fixed after the walk: a row spanning a card (a `HighlightPlacement.Fill` row at its top or bottom) drew its ring with the highlight's 8dp corners, which the card's 16dp clip cut off; `AppCard` now provides `LocalFocusRingClip`, and a ring that reaches a card's corner takes that corner, concentric with it
  - Fixed in the shell: the desktop panel's rows (`DesktopShell`'s `PanelRow`) set no indication, so they took focus without a ring
  - Passed: sign-in, the toolbar, profile, comments (the ⋮ menu opens on Enter, arrows move, Escape closes it and focus returns), the delete dialog (Tab stays inside, Escape cancels and focus returns), the activity page, Add activity (Tab down the fields and into an open strip), search (Space chooses a segment, a chip's menu opens on Enter and closes on Escape), clubs, settings (a toggle row takes focus whole); each fix checked again in the rebuilt app
  - Fixed after the walk: `AppRangeSlider`'s thumbs show the ring, drawn round each thumb (`FocusRing.ringOnly(outset)`, since the thumb is too small to ring inside); Left and Right move between a segmented control's segments, wrapping round without choosing, as on macOS; Escape leaves a page as its back arrow does, through the page's own Back (`AppTopBar`), so Edit activity, Edit profile and Edit gear still ask before dropping changes and Record's Save step steps back to Finish. It never worked on desktop: `App` called Circuit's two-argument `rememberCircuitNavigator`, which installs no back handler, so Escape reached the window's back dispatcher with nothing listening; the navigator now names `enableBackHandler` and pops a page without a back of its own. Android keeps its predictive back
- [x] 2.3 `adaptive-ui.md` gains the contrast and keyboard expectations

## 3. Verify

- [x] 3.1 `./gradlew :ui-designsystem:jvmTest`, the screenshot suite, and the iOS Swift contrast test
- [x] 3.2 `./gradlew check`
