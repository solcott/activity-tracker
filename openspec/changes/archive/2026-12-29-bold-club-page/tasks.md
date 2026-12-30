# Tasks

## 1. Shared rules

- [x] 1.1 Add the four header palettes beside the avatar tones, light and dark ranges, with contrast tests at 4.5:1 for white, muted white and a button's label on every ground
- [x] 1.2 Add `ClubRidge.of(did)` to `:core-model`; verify with tests for fixed points on a few DIDs, no two equal, points inside the height, summits that are corners, and the mirrored run past 1200dp meeting without a step
- [x] 1.3 Add `ClubPageTexts.weekFigures`, `ClubState.eventToday` and the cover and home area in place of `ClubMosaic`; verify singular counts, a sport without distance, nothing counted, a cancelled event, an event in another time zone and a non-member
- [x] 1.4 Add samples: no photo quiet and busy, event today, cover, cover that fails, each tone, every main action, badges, a long name; verify `ClubSamples` covers them on both UIs

## 2. iPhone, then a look together

- [x] 2.1 Let `HeaderColors`, `headerBar` and `headerBehind` take a ground; verify the activity page's snapshots don't change
- [x] 2.2 Build the club header in `ClubPage` with the ridge, the sun and the figures, the Member menu in the toolbar and the week under it, and remove `ClubIdentityRow`; verify snapshots light, dark and at an accessibility size
- [x] 2.3 Add the cover photo with its loading and failed states; verify over a white, a black and a harsh photo that Back, Member and the status bar read
- [x] 2.4 Move the home area to About; verify its snapshot
- [x] 2.5 Run it on the iPhone simulator with a club with a photo and one without, on every view, scrolled and pulled down, with reduced motion on and off and with VoiceOver's order read, and show the user before group 3

## 3. Android, desktop and web

- [x] 3.1 Give `HeaderColors` a neutral scheme over any ground; verify contrast and keyboard focus tests on all four
- [x] 3.2 Move the activity page's wide layout to `:app-common-ui` and use it in both; verify the activity page's screenshots don't change
- [x] 3.3 Build the header, ridge, sun, cover and figures in `ClubUi` at every width, with the Member menu in the bar; verify UI tests for a member, a visitor, a cover with no ridge, the bar taking the name, and the view row pinning
- [x] 3.4 Move the home area to About and remove `ClubIdentityRow` and the mosaic; verify the club UI tests and that a search finds neither
- [x] 3.5 Draw it under the web's bar with no strip, and let desktop's toolbar take the club's colour; verify `WebShellTest` and `DesktopShellTest`, and in the running apps at 390, 840 and 1440dp

## 4. iPad

- [x] 4.1 Lay the wide page out as the header over two columns; verify iPad snapshots both ways up and beside the sidebar

## 5. Finish

- [x] 5.1 Update DESIGN.md: a "Club header" section for "Club identity row", the four grounds in the tokens, and the exceptions to the violet ground and sign colour rules; verify `impeccable context` reports no stale map
- [x] 5.2 Re-record the changed Android references and iOS snapshots and look at every one
- [x] 5.3 Go through both clubs on Android, iPhone, desktop and web, light and dark, then run the full `check` and `scripts/ios-test.sh`
