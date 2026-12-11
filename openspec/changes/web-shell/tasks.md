# Tasks

## 1. Design system

- [x] 1.1 `WebChromeColors` (light and dark) in `theme/Color.kt`
- [x] 1.2 `WebChrome`, `WebPage` and `LocalWebChrome` in `adaptive/WebChrome.kt`
- [x] 1.3 `SkyTopBar`: heading in the sky, scroll-away layout, page registration
- [x] 1.4 `RidgeRanges` with eased corners at a fixed 1440dp span
- [x] 1.5 `WebChromeTitle` for the header's small title
- [x] 1.6 `WebChromeFooter`, widened past the column's padding
- [x] 1.7 `AppTopBar` and `rememberAppTopBarScrollBehavior` branch on `LocalWebChrome`; `ReadableScrollColumn` ends with the footer
- [x] 1.8 `AppIcon.Menu` and the `nav_menu`, `web_footer_tagline`, `web_footer_explore` strings; `generateIosResources`

## 2. Shell

- [x] 2.1 `WebHeader`: mark, links with underline, Add menu, You ring, compact Menu, shadow once scrolled
- [x] 2.2 `WebFooter` links (Explore, You, Export your data)
- [x] 2.3 `AppShell`'s Website style on the web, providing the chrome
- [x] 2.4 Settings' split panes clear the chrome
- [x] 2.5 `ListScreen` ends with the footer; `FeedUi` drops its Add under the header

## 3. Verification

- [x] 3.1 Check in the web app at 1440 and 390 wide, light and dark: header, sky, scroll-away, compact menu, footer, Settings split
- [x] 3.2 Impeccable finish review against the brief; fixes for narrow ranges, header sizes and the footer's export link
- [x] 3.3 detekt, `composeStabilityCheck`, `checkModuleBoundaries`, the touched modules' jvmTests
- [x] 3.4 UI test (`ui/designsystem` jvmTest): `AppTopBar` under `LocalWebChrome` draws the sky heading and registers its title; the title shows in `WebChromeTitle` once collapsed
- [x] 3.5 UI test (`composeApp` jvmTest): `AppShell` on `UiPlatform.Web` shows the header's links, Add and You, and the compact Menu under 600dp; the desktop platform still shows the sidebar
- [x] 3.6 `./gradlew check` (Android screenshots unchanged)
- [x] 3.7 DESIGN.md "Web shell" and the redesign status row

## Workflow follow-up

- Archive this change once the tasks above are done, which creates `openspec/specs/ui/web-shell/spec.md`.
