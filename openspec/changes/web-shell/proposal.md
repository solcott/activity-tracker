# Proposal

## Why

Signed in, the web app wore the desktop app's scaffold: a sidebar of tabs and a plain bar over each screen, so in a browser it read as an app in a tab rather than a website. The web is where people arrive from a shared link, so it should look like a site: a header across the top, the page's heading in the content, a centred page width and a footer.

## What Changes

- **A website header on the web, at every width.** A 60dp violet bar pinned to the top: the peak mark and "Activity Tracker" (opening the feed), Feed, Search and Clubs as links (the current one underlined), then a white Add activity pill (manual activity or file import) and the You ring. Under 600dp it holds the mark, a round Add and a menu of the four destinations. It replaces the sidebar and rail on the web only; Android and desktop keep theirs.
- **Each page's heading in the sky.** A page's top bar becomes its heading in the violet under the header (back, title or title menu, subtitle, actions), over two layered mountain ranges with eased peaks, ending on a strip of the page's own colour. The feed's Add moves to the header.
- **The sky scrolls away.** As the page scrolls, the heading and ranges move up unsquashed under the header; once they have gone the header shows the page's title (with its menu) after a divider, and casts a shadow on the content passing under it.
- **A site footer.** Every page that is a list or a scrolling column ends with the ranges again, seen from the other side, rising into a dusk band with what the app is, Explore (Feed, Search, Clubs) and You (Profile, Settings, Export your data).
- **Settings' split keeps plain bars** under the header for now: one sky over half a window would read as the whole page's (see `settings-split-heading`).

## Capabilities

### New Capabilities
- `ui/web-shell`: the web app's website frame: the header, the sky heading and its scrolling, the ranges, the footer, and which screens it frames.

### Modified Capabilities
- None. The desktop and Android shells, Settings' split and the feed's cards are unchanged; only the web's frame is new.

## Impact

- **Design system** (`ui/designsystem`): `WebChrome.kt` (`WebChrome`, `LocalWebChrome`, `SkyTopBar`, `WebChromeTitle`, `WebChromeFooter`, `RidgeRanges`), `WebChromeColors` in `theme/Color.kt`, `AppTopBar` and `rememberAppTopBarScrollBehavior` branching on `LocalWebChrome`, `ReadableScrollColumn` ending with the footer, `AppIcon.Menu`.
- **Shell** (`composeApp`): `WebHeader.kt` (bar, links, Add, You, compact menu, footer links), `AppShell`'s Website style, `SettingsListDetailDecoration` clearing the chrome in its panes.
- **Shared UI**: `ListScreen` ends with the footer; `FeedUi` drops its Add while the header has one.
- **Strings**: `nav_menu`, `web_footer_tagline`, `web_footer_explore`; the iOS catalog and `AppIcon.swift` regenerate (the iOS app draws none of this).
- **Design record**: the surface brief `.impeccable/surfaces/lcott-activitytracker-app-nav-appshell-kt-dc85e572.md`, the approved sketches in `.impeccable/mocks/decision/sky*.html`, DESIGN.md's "Web shell".
- **Follow-ups**: `feed-side-column`, `settings-split-heading`, `web-live-ranges`, `web-footer-everywhere`, `web-signed-out-site`.
