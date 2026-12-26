---
version: 1
slug: "app-shells-dusk-dock"
primary_target: "composeApp/src/commonMain/kotlin/io/github/solcott/activitytracker/app/nav/AppShell.kt"
related_targets: ["iosApp/iosApp/Shell/SessionView.swift", "desktopApp/src/main/kotlin/io/github/solcott/activitytracker/desktop/main.kt"]
---

# App shells (Android, iOS, desktop): the floating dusk dock

Scope: the signed-in shell around every navigable screen on Android phones and tablets, iPhone and iPad, and desktop. The web keeps its own shell (ui/web-shell). Mode: Operate.
Audience and job: athletes who open the app between and after activities: check the feed, see their week, add or record an activity, reach their clubs. Today the Android and iOS shells are correct but plain, and desktop's only reads as a desktop app in part.
Constraints:
- Platform conventions win where they conflict: iOS keeps Apple's tab bar, sidebar and Liquid Glass; Android uses Material 3 Expressive's own components; desktop uses a real menu bar and the OS window.
- No mountains on desktop. Android and iOS open their tabs in the sky since the phone sky round (below), which replaced "No mountains" there.
- The shared Compose UI and DESIGN.md's components stay; this changes the shell, the feed's top and the week.

## Decision rounds (2026-12-11)
- Round 1: A violet band, B quiet with a week mark, C dusk chrome. Verdict: A's top rejected, B still boring, C acceptable; its Your week card the best idea.
- Round 2: D Your week as the hero, E floating dusk dock, F the week in the chrome.
- **Chosen: E, with D's attached dusk rail on Android tablets and F's attached dusk bar on Android phones** (the phone change made after seeing the dark mocks). Mocks: `.impeccable/mocks/decision/shell-e-final.html` and `shell-e-dark.html` (the chosen shells, light and dark), `shell-e-dock.html` (and `shell-d-hero.html` for the tablet rail); working material, not committed.

## Direction contract
THESIS: Navigation is a dusk dock with the violet Add beside it, floating off the edge on iOS and desktop and attached on Android; the page stays light and opens on the athlete's week. It refuses a plain edge-to-edge bar and a full-width colour band at the top.
OWN-WORLD: Dusk #2B2140 for navigation grounds and the Your week card; Ridgeline Violet #5B3FC4 for the selected destination (a solid pill on dusk) and for Add; Near range #B9A8FF and #9C86F0 for past days' bars, white for today; light page ground #FAFAFA; Inter on Compose, SF on iOS.
STORY: The athlete opens a tab, sees where they are (the violet pill), sees their week (the card), and adds or records from the Add beside the dock, on every platform in the same place relative to the navigation.
FIRST VIEWPORT, per platform:
- **Android phone:** the large title ("Feed") with filters and the avatar; the Your week card (Time, Distance, Activities, seven day bars with today white); F's attached dusk navigation bar at the foot: Feed, Search, Clubs and You (the avatar), the selected one a violet pill (the week edge F mocked along its top was dropped in android-shell-bar's round); the violet Add as an extended FAB above the bar at the right.
- **Android tablet (from 600dp):** D's attached full-height dusk rail: the violet Add at its top, then the destinations, the selected one a violet pill; the Your week card spans the content's top (numbers left, bars right).
- **iPhone:** Apple's Liquid Glass tab bar with Search as its own tab and the avatar as You; above it, the tab bar's bottom accessory as a dusk pill: this week's time, the mini bars and Add (it becomes the live recording while one runs). The Your week card heads the feed. Before iOS 26 the accessory is a safe-area bar above the tab bar.
- **iPad:** sidebar-adaptable tabs: the system sidebar with the destinations and a Your clubs section; the Your week card spans the content's top.
- **Desktop:** an inset, rounded dusk sidebar panel (10dp from the window's edges) with the destinations and Your clubs; a unified toolbar (sidebar toggle, back, forward, a search field with ⌘F, Add activity with ⌘N); a real menu bar (File, Edit, View with ⌘1 to ⌘4, Go, Window, Help); the Your week card spans the content's top.
DARK (mocked, `shell-e-dark.html`): the page on Night Ground #141316, cards on Night Container; the dock, the Your week card and the desktop sidebar panel on dusk #2A2140 with a 1px #CABEFF hairline at 14 to 16%; the attached Android bar and tablet rail on a deeper dusk #1E1830; past days' bars #8E78E0, today white; iOS keeps the system's dark glass and grouped backgrounds.
FORM: E · Floating dusk dock (round 2); Android tablet rail from D, Android phone bar from F.
FINISH: each platform's change ends with the Impeccable finish review against this contract, its verdict recorded here, and DESIGN.md updated.

## Shared pieces round (app-shell-foundation, 2026-12-11)
Sketch: `.impeccable/mocks/decision/app-shell-foundation-pieces.html` (not committed). Verdict:
- **Empty week: fold to one line (1C).** With no activity this week the Your week card is a slim dusk row, "Your week" over "No activities yet", with a violet Add; it opens to the full card with the first activity.
- **Bar scale: the best day of this week or last (2B).** Bars are drawn from time, full height being the larger of this week's and last week's longest day.
- **Dark: dusk one step up with a hairline (3A).** #2A2140, a 1px #CABEFF hairline at 15%, past days #8E78E0, today white.
- **You when selected: the pill plus a ring (4B).** The avatar sits in the same selected pill as every destination, with a 2px ring (white on dusk, violet on glass).
- **Add's choices: Android's Expressive FAB menu (5A), iOS's system menu from the accessory's Add (5C), desktop's split button (5E):** Add activity opens Manual activity (⌘N), its arrow lists Manual activity and Import a file (⌘O).
- Only the feed gets the card in this change; the web keeps its week for the side column and the sky.
- **Finish review (2026-12-11, from code; nothing rendered yet): pass with fixes.** Palette, card, folded state, bar scale, dark and Add's three presentations match. Fixed: You keeps the person glyph until the photo has loaded; the ring is white on dusk and violet on light or glass (DESIGN.md); the folded Add's touch target is at least 48dp; the wide card's bars cap at 360dp. Kept: the card's time reads "6 h 12", as the spec's scenario does, rather than the stat figures' "6 h 12 min". The platform rounds render these pieces and run the screenshot pass.

## Open for the per-platform rounds
- Clubs' and You's first pages: whether they get a card of their own in the Your week slot (D's idea) or only the feed has one.

## Android round (android-shell-bar, 2026-12-11)
Sketch: `.impeccable/mocks/decision/android-shell-bar-details.html` (not committed). Verdict:
- **No week edge.** The seven segments along the phone bar's top are dropped; the bar is plain dusk, and the week shows only in the Your week card.
- **Add hides on scroll down (2C)** and comes back on any scroll up.
- **The pill moves as Material's own (3A):** the old one fades as the new one grows in place.
- **The tablet rail is Expressive's 96dp collapsed rail with a 56dp Add (4B).**
- **The rail carries no week (5A):** the card at the feed's top is the week.
- **Finish review (2026-12-12, from the screenshot suite's phone and tablet renders, light and dark; the emulator didn't answer under load, so not from a device): pass with one fix.** Phone: the attached dusk bar (#2B2140, #1E1830 in dark) with no shadow and no week edge, Feed in the violet pill, the others white at reduced emphasis, You as the avatar; the violet Add 16dp above the bar at the trailing edge with Material's own elevation; the Your week card heads the feed. Tablet: the 96dp dusk rail full height with Add at its top and the labelled destinations under it, the card spanning the content's top beside it. Fixed: the rail's Add sat against the rail's start edge, now centred. Departures, kept: Add is the foundation's toggle FAB (Expressive's FAB menu), not an extended "Add" button; a page with its own bottom bar (a Save bar, a comment field) covers Add, which steps aside; reduced motion is Android's animator scale, which makes Add's slide instant rather than a fade.

## iOS round (ios-shell-dock, 2026-12-11)
Sketch: `.impeccable/mocks/decision/ios-shell-dock-details.html` (not committed). Verdict:
- **No folded form (1 removed):** the tab bar doesn't minimize on scroll, so the accessory never folds inline; it stays the full pill.
- **Recording: time, distance and Pause (2B),** Music's mini-player pattern; a tap elsewhere opens Record.
- **Before iOS 26 no pill (3B):** Add stays in the feed's navigation bar and the week is the card's alone.
- **The accessory is the feed's (4B):** it shows on Feed only. (While a recording runs it shows on every tab, as a mini player does: the recording isn't the feed's.)
- **iPad's Your clubs rows carry unread discussion counts (5B).**
- **iPad's sidebar opens with an Add activity row (6B),** beside the accessory on Feed.
- **The sidebar and Settings' split follow the content's width (7A):** no new rule.
- **Finish review (2026-12-12, from renders of the shell in a real window on an iPhone Duo with iOS 27.1, the only device this Mac's 27.1 runtime takes, and a 13-inch iPad with iOS 26.0, plus the snapshot suite's iPhone and iPad images on 26.0, light and dark): pass with fixes.** iPhone: the dusk week pill sits in the tab bar's accessory on Feed only, with the bar's Add gone; while recording, the red-dot pill shows on every tab with time, distance and Pause; Search is the system's search tab; You is the avatar. iPad: the sidebar opens with Add activity, then Feed, Search, Clubs and You, then Your clubs with letter logos and unread counts; 13-inch landscape shows sidebar, Settings' list and its page as three columns. Fixed: the destinations' section drew an empty header with a collapse chevron in the sidebar (the destinations are now plain tabs); an upright iPad's top tab bar showed Your clubs as a tab of its own (now the sidebar's alone). Corrected in the spec: an upright 11-inch iPad shows the top tab bar instead of the sidebar, so Settings' column is 834 points and splits; one column needs a column under 700 points (Slide Over, a narrow Split View). Not seen: the pill on an iPad, since the accessory needs 26.1 and only the Duo runs 27.1 here; the dark sidebar snapshot draws the sidebar as an overlay (an artifact of faking the pad idiom on a phone, noted in the test), so the dark sidebar on a real iPad in landscape is unreviewed. Left as it was: Settings' search field spans both of its columns beside the sidebar, as it did before this change.

## Desktop round (desktop-shell-dock, 2026-12-11)
Sketch: `.impeccable/mocks/decision/desktop-shell-dock-details.html` (not committed). Verdict:
- **macOS draws into the title bar with the window's own properties (1A):** full-size content view and a transparent title bar, the traffic lights inside the dusk panel, the toolbar in the title bar's row. No library: Jewel's decorated window would need JetBrains Runtime shipped and brings IntelliJ's UI and icons.
- **Windows and Linux keep the system title bar, with the menu bar under it (2A).**
- **Narrow windows collapse the panel to a 64dp column of icons under 840dp (3A).**
- **Search is a field in the toolbar (4A):** ⌘F focuses it, Return opens Search with the query.
- **The panel's Your clubs carry unread discussion counts (5A),** as iPad's sidebar.
- **Finish review (2026-12-12, on headless Compose renders at 1,280dp, 760dp and with the sidebar hidden, light and dark; no Hot Reload or OS capture, and no comp-diff run, so judged by eye and sampled pixels): pass with fixes.** Panel geometry, dusk grounds and the dark hairline (#CABEFF at about 15%), the near-range icons, the 64dp icon column, the toolbar's buttons and search field, the 30px title and the menu bar (from code) match. Fixed: the large title starts on the cards' edge in the page's readable column; Add is a 30dp toolbar control with 8dp corners; the toolbar hairline is `outlineVariant` at 35%; a club's count is a white 18% chip, not violet; "Your clubs" is white at 55% (AA); the search field is named for screen readers. Open: the traffic lights inside the panel (1A) are unverified on a real macOS window, and AWT leaves them at the title bar's stock place, which likely straddles the panel's top-left corner. Fixed after: an empty unified `NSToolbar` while the shell's toolbar shows centres the lights on the toolbar's row inside the panel, checked on the real macOS window (2026-12-12), with toolbar clicks still reaching the app.

## Phone sky round (phone-sky, 2026-12-26)
Asked for after the web's sky landed: "Adding the header/footer helped the web app not be so boring. The desktop app is mostly ok right now, but the Android and iOS app are still a little boring." Sketch: `.impeccable/mocks/decision/phone-horizon.html` (not committed). Verdict:
- **A, Violet sky,** over a quieter dusk sky and ranges without a sky: the web's scene in the web's own violet on Feed, Clubs, You and sign-in. It replaces "No mountains" and round 1's rejection of a violet band, on Android and iOS only.
- **The feed's ranges are the athlete's week** and rise once; a finger sliding across them reads each day with a haptic tick.
- **The Your week card goes** where the sky holds the week. Desktop keeps it; iOS keeps the feed's pill.
- **Explore and pushed pages keep plain bars.**
- **Finish review: fix, then four of five cleared.** Cleared: the iPad's title showing twice, its sky's height (now one low sky, deliberately fixed over both columns), its columns' uneven tops, and Android's week figures wrapping. The fifth, sign-in's sky hiding a notice in a short window, was cleared only in part; it now allows for the system's bars too and `LoginUiTest` holds it, after the verdict. Not seen by the review: the rise, the landing, haptics, a label on a full-height peak, and Android live past sign-in.
