---
version: 1
slug: "lcott-activitytracker-app-nav-appshell-kt-dc85e572"
primary_target: "composeApp/src/commonMain/kotlin/io/github/solcott/activitytracker/app/nav/AppShell.kt"
related_targets: ["webApp/src/wasmJsMain/kotlin/io/github/solcott/activitytracker/web/main.kt"]
---

# Web shell (wasmJs): a website, not an app

Scope: the signed-in web shell around every navigable screen, web only (desktop keeps its sidebar, Android its bar and rail). Mode: Operate.
Audience and job: athletes reviewing training, browsing the feed, clubs and places in a browser. They expect a website: a header with links, page headings in the page, a footer.
Constraints: the shared Compose UI and DESIGN.md's components stay; only the shell and the top bar's web form change. Violet now fills chrome on the web (approved system change, to be recorded in DESIGN.md).

## Direction contract
THESIS: The page opens under a violet sky over two mountain ranges, the athlete's own two weeks; it refuses the app shell's sidebar and the app bar spanning the window.
OWN-WORLD: Ridgeline Violet #5B3FC4 sky, far range #7C63DC, near range #B9A8FF, eased peaks (a small round at each peak and valley, straight slopes), page ground #FAFAFA, dusk #2B2140 for the Your week card and footer, Inter, white type on violet.
STORY: The athlete sees where they are (the pinned bar's links and the page's big heading), sees their week in the skyline, and acts from the bar (Add activity) or the heading's actions.
FIRST VIEWPORT: A 60px violet bar pinned at the top (wordmark with peak mark, Feed, Search, Clubs, Add activity white pill, avatar); under it the page's 40px white heading with its actions at the right, then 120px of layered ranges ending in 6px of page ground; the content column (1040px max) starts below. Scrolling moves the heading and ranges up unsquashed; once gone, a 15px title fades into the bar after the links, and content passes under the bar with a soft shadow. Under 600dp the bar is the mark, Add and a menu.
FORM: Content and side column, louder ("Heading in the sky"), position 6 on the ordered list; seed: 2858ca47de208a1b (surface roll, code-led).
FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

DEFERRED (to the side-column phase, decided 2026-12-11):
- Content column starts at the heading's left edge (not centred) once the feed's side column (Your week, Your clubs, Find athletes) fills the right.
- Settings split (≥840dp) gets one full-width "Settings" sky over both panes, capped at the bar's width; today it keeps plain pane bars.
- Ranges driven by week data, peak hover, filters in the bar, About links in the footer, footer on error/empty states.

## Side column round (feed-side-column, 2026-12-11)
Sketch: `.impeccable/mocks/decision/feed-side-column-details.html` (not committed). Verdict:
- **Every wide web page lines up with its heading (1B),** with or without a side column.
- **The apps' column holds Coming up and Find athletes (2A):** the next events across the athlete's clubs, and a search prompt. Your clubs stays in iPad's and desktop's navigation; the web's column keeps Your week and Your clubs, since its header has neither.
- **The week isn't repeated once the card scrolls (3A).**
- **The scrolled web header shows one "All types · Any time" button (4A).**
- **Find athletes is a search field (5A):** Return opens Search with the query. There's no suggestions query.

Finish review (2026-12-12): **ship after fixes, fixed.** Seen in renders: web feed, Clubs and Edit profile at 1,280dp; Android Expanded at 900×500 and 900×1000; iPad at 1,032×800, light and dark.
- A list or form page's cards now line up with the heading as the feed's do. `readableSpan` takes an `inset` that reaches out by the items' own padding, under the heading only.
- A form's save bar stands in the same column on the web.
- Beside the apps' side pane, Record stands over the list's corner instead of over the pane.
- Coming up's failure says "Couldn't load upcoming events" (`LoadUpcomingEvents`).
- Your clubs' names in the web column use the list row's title style, like Coming up's.
Not seen live, since it needs sign-in: the scrolled web header's filter button (4A), the column rising with the sky, Leaderboards and Settings. UI tests cover 4A and the column's rise.

## Settings split round (settings-split-heading, 2026-12-12)

Settings on a wide window, from 840dp, on the web, Android tablets and desktop. iOS is unchanged. Sketch: `.impeccable/mocks/decision/settings-split-heading-details.html`.

1. **A · One sky over the split (web).** "Settings" sits in the sky across the page width. The list and the page sit under it inside the header's 1104dp, the list's edge lined up with the wordmark.
2. **A · Either pane lifts it.** Scrolling either pane down lifts the sky first and the header takes "Settings". The sky returns only when both panes are back at their tops.
3. **C · One footer under both.** The site footer runs full width under the split. It's reached by scrolling on once both panes have reached their ends; a pane that fits counts as at its end.
4. **A · Only the page heads its pane.** A 48dp compact header on the pane's background, with no container: the back arrow when deeper than the first page, the title in `titleMedium`, the actions trailing, and a hairline once scrolled. The list has no header, because the heading says Settings.
5. **A · One bar on the apps.** On an Android tablet, one top bar reads "Settings" with back over both panes. On desktop, the toolbar reads "Settings", with no large title over the split. The page pane keeps its compact header.

Refuses: two full bars side by side, a sky over half the window, and a footer that jumps between pages.

Finish review (2026-12-12, on screenshot-suite renders of the Android tablet, the web theme at 1440 and the desktop theme, and Compose desktop renders of the web theme at 1440 and 900, desktop and tablet, light and dark; captures in `.impeccable/review/settings-split/`, kept local): pass with fixes, all applied. The panes' sides on the web now leave out the panes' own 16dp content margin, so the list's cards sit on the wordmark's edge and the page's cards end on the 1040dp content's edge, as on every web page. The page header's title sat 4dp inside its cards' edge; it's now on it, where a back arrow's glyph sits. The footer was missing from the captures; `web-1440-footer.png` and `web-1440-footer-account.png` show it full width under both panes once both have ended, after a long and a short page. Kept: one heading over the split on every platform, the compact header with no container, no list header. Ceiling, not in this round: on Android tablets and desktop the page's readable column is centred in what the list leaves, about 100dp from it. Still to do: a live check in a signed-in browser at 1440 and 900.

## Live ranges round (web-live-ranges, 2026-12-12)

The sky on the web feed and the athlete's own profile. Sketch: `.impeccable/mocks/decision/web-live-ranges-details.html`. Every pick is the recommended option:
1. **A · The week over the content.** The near range is this week's seven days and the far range is last week's, spanning the content's width and lined up with the cards. Low default foothills carry the ranges to the window's edges.
2. **A · Time.** A day is as tall as its moving time, measured against the busiest day of either week and never against less than an hour.
3. **A · A label over the peak.** On hover or focus, a white pill in the sky's ink ("Fri · 1 h 35 m") sits 8dp over a 4dp dot on the summit. The ranges are one focus stop, and the arrow keys move along the days.
4. **A · Words for screen readers only.** "This week: 4 activities, 4 h 22 m. Last week: 6 activities, 7 h."
5. **A · Days to come are flat ground**, with last week's peaks rising behind.
6. **A · Phones get the week across the width**, with narrower, steeper peaks.
7. **A · The grow-in.** Both ranges rise from the ground over 600 ms, easing out, once per page visit. A later change eases between heights. There's no motion under reduced motion.

Refuses: numbers drawn in the sky, a chart axis, and another athlete's week.

Finish review (2026-12-12, on Compose desktop renders of the web theme at 1440, 900 and 390dp): pass with fixes, all applied. The foothills were one stretched slope of the default range in the far colour alone; they're now a run of low summits in both ranges (every 56dp near, 80dp far, at most 24% and 30% of the height, tapering to the window's edges). The label's dot sat on the round's control point, above the drawn summit; it now sits on the summit (`summitY`). The phone's pill ran to the window's edge; it keeps the page's 16dp margin. DESIGN.md named the wrong curve; corrected. Kept: the week lined up with the 1040dp content, heights strictly by time, flat days to come with last week behind, the label on hover or focus only.

Motion review (2026-12-12, on stepped main-clock frames): fix, all applied. A cold open swapped the default peaks for the week's flat start before the rise; a page expecting the week now draws flat ground with the foothills while it loads (`SkyWeek.Pending`) and rises from it. The rise used ease-in-out; it now eases out from the first frame (emphasized decelerate). Each day animates on its own, so a week arriving mid-rise springs on from its height and speed instead of restarting. The label and arrow keys now survive a change to the week, a summit too near the top puts the label beside it rather than over the heading, and "grown" is kept above the choice of ranges so a week that goes and comes back doesn't rise again. Kept: 600ms, both ranges together, the still foothills, the label riding the summit, reduced motion snapping both the rise and later changes. Still to see in a browser: the wasm build's `prefers-reduced-motion` and a live capture.

## Footer round (web-footer-everywhere, 2026-12-12)

The web footer on every framed page. Sketch: `.impeccable/mocks/decision/web-footer-details.html`.
1. **A · The window's foot.** On a page shorter than the window, the footer sits at the bottom edge and the page's background fills above it.
2. **A · States keep it.** Loading, failure and empty states sit under the sky with the footer at the window's foot.
3. **A · Full width after both columns** on the activity page and other custom layouts. Full-window maps show none.
4. **A · About.** Privacy, Source code, and "Signed in as @handle", whose handle opens the profile.
5. **B · Privacy opens a public page on the AppView's site**, readable signed out, its text approved before release builds link to it.
6. **B · Source code in debug builds only.**
7. **B · Narrow.** Under 600dp, About folds into one `onDuskMuted` line under Explore and You ("Privacy · @alice.test"), each part a link.

**Finish review (2026-12-12, code-only, no captures): fix.** Six material fixes, all applied: short paned pages now show the footer at the window's foot; on paned pages the footer waits for the longer pane, not the shorter (`PanesThenFooter`); "Signed in as @handle" reads on one line where it fits, a longer handle wrapping whole under it, underlined; the privacy page drops its dead Home link; its unconfirmed "we don't sell your data" line is marked for the maintainer to confirm; production web builds count as release (no Source code link). Ceiling: the privacy page uses the admin site's plain tokens, not the brand sky, as the round chose. Before it ships: desktop (1440) and phone (390) captures in `.impeccable/review/`.

**Finish review (2026-12-12, with captures): fix, then ship.** Captures from the wasm dev build at 1440 and 390 (`.impeccable/review/desktop.png`, `mobile.png`, `map.png`, `paned-1440.png`, kept local): the footer sits at the window's foot on the empty feed and one-result search, ends alice's paned profile full width after the longer column and the activity page after its content, map browse has none, and under 600dp About folds into one muted line. Two fixes, both applied: save the paned capture, and say "one line where it fits" (a handle as long as `@draperparks.test` wraps whole under "Signed in as" in the 1440 About column, judged not material). Not material: the wrapped "Signed in as" line sits about 4dp closer to Source code than the link rows.

## Signed-out round (web-signed-out-site, 2026-12-12)

The web signed out: the front page, sign-in and a shared link's arrival. Sketch: `.impeccable/mocks/decision/web-signed-out-site-details.html`. Every pick is the recommended option:
1. **A · The front page is sign-in.** The sky says what this is ("Track every sport. Keep your data." over one line: your activities live in your own ATProto account, and you choose who sees each part). Under it, from 840dp, the promises card sits beside a sign-in card (the handle field, Sign in, "New to ATProto? Create an account"); narrower, the promises stack over the field. The header's Sign in moves focus to the field. There is no separate sign-in page.
2. **A · The header signed out** shows the mark and name, Sign in as a white link where the avatar goes, and Create an account as the white pill where Add activity goes. It shows no Feed, Search or Clubs.
3. **A · The default foothills.** The sky draws the still ranges a page without a week draws: no data, no hover.
4. **A · A shared link's notice.** A visitor arriving by a link sees a notice in the promises' place ("Someone shared an activity with you": it opens once they've signed in, and what they can see depends on who it's shared with). The sky's heading names what's waiting ("Sign in to see this activity", or a profile, club, place or post). The field stays put.
5. **A · No signed-out pages in this change.** Every link asks to sign in first. Showing a public activity signed out is a later change with its own privacy review.
6. **A · A phone** shows the mark and a Sign in pill; Create an account sits on the page under Sign in, and the footer folds to one line.

Refuses: a logo-and-two-buttons splash, a marketing carousel, and browsing the app's tabs signed out.

**Finish review (December 12, 2026): fix, then shipped.** Two passes. The code pass asked for the mark to reopen a collapsed sky and for a phone to show the field bare under the promises, with no card; both are done. The capture pass (the web front page at 1440, 760 and 390, a shared link, an expiry, the mark after scrolling, the signed-in header unchanged) matched every pick and asked for: 6px between the sky's heading and its line (done, in `WebChrome`, so every page with a sky line gets it); the footer tagline breaking between its sentences (done, 345dp); DESIGN.md and the sidecar to say the header's Sign in is muted at rest and a phone has no card (done). Left as follow-ups, outside this round: the phone headline breaking "Keep / your data." (Skia has no balanced line breaking, so it needs a copy decision, such as a compact heading per sentence); the handle field's example "alice.test", a local-dev domain no visitor has (a copy change on every platform); and the sky's focus rings staying after a pointer click (shell-wide, the wordmark and Add activity too).

**Follow-ups done (December 12, 2026).** The phone headline gives each sentence a line under 600dp (`LoginTexts.headlineSentences`; wider and native stay one line). The handle example is "you.bsky.social" on every platform. Rings and the focused look in the web header and footer show for keyboard focus only (`ProvideFocusVisibility`, `collectIsFocusVisibleAsState`), and the ringed controls' ripple takes no focus layer (`withoutFocus`), so a click leaves neither ring nor tint. Back from the PDS, sign-in finishes on "Signing you in…" over a spinner under the mark alone, from the first frame (the redirect starts undispatched and marks `Completing` before it suspends); the user saw it with no flash. Checked in the browser at 1280 and 390.

## Shared pages round (web-shared-pages-signed-out, 2026-12-12)

A Public activity or post opened from a link on the web by a visitor who isn't signed in. Sketch: `.impeccable/mocks/decision/web-shared-pages-signed-out-details.html`. Picks:
1. **A · The page as it is, with one sign-in card.** The activity page (or post page) in the signed-out frame, less everything that isn't Public: hidden route ends stay hidden, a narrower category is simply absent. The sky holds the title and the author line (avatar, name, handle, date). One card after the social counts, "See more from alice" (sign in to like, comment and follow, and what Activity Tracker is), with Sign in filled and Create an account outlined; on a phone, Create an account is a link under Sign in. No pinned bar, no teaser.
2. **B · Counts and Public comments.** The like, comment and repost counts a viewer who isn't signed in is served, and the comments written for everyone by accounts that are served, unhidden and not opted out, read only. Likers, reposters, quotes and Together with stay behind sign-in.
3. **A · Acting goes to the front page, naming the act.** Like, Comment, a count, the author's name and every other link lead to the front page, its sky naming the act ("Sign in to like this activity", "Sign in to comment", "Sign in to see more from alice"), the notice saying the shared page opens again once signed in. The address bar keeps the shared page's path; Back returns to it.
4. **A · A link that can't show looks like any link.** Not Public, opted out, taken down, an account that isn't served, or gone: the front page with "Someone shared an activity with you", exactly as before this change, so a visitor can't tell them apart.
5. **A · A switch strip on Settings,** in Privacy & sharing after Privacy zones: "Show to people who aren't signed in", on by default, its line saying Public activities and posts open from a link without an account, off asks visitors to sign in, and Public records in the account stay readable by other apps.
6. **Rate limit:** queries without a viewer get their own per-address limit, 120 a minute by default; the web app's own origin isn't exempt.

Refuses: a teaser that holds back what anyone may see, a pinned sign-up bar, a second sign-in form in a dialog, a page that says a link is private, and other people's names beyond Public comments.

**Finish review (December 13, 2026): fix, then applied.** Code and the screenshot references (the shared ride and post at 1440 and 390, Settings on Android and iOS). Picks 1A, 3A, 4A and 5A delivered. The reviewer read 2 as the sketch's recommended A (counts only) and asked to drop the comments; this round's pick is 2B (counts and Public comments), so they stay. Applied: anything else opened on a shared page (a photo, the map, a commenter) heads the front page "Sign in to see more" instead of naming the page the visitor came from; DESIGN.md's Web shell says what's browsed signed out (Shared pages, the sign-in card, the reason headings, the Settings switch), and the sidecar has the Sign-in Card. A wide window's sample with no cards showed the page as a narrow column and an empty right side; the sample now says its loads have ended, so it centres one column as the real page does. Left as follow-ups: the post's embedded Vote for and Against ask with the generic "Sign in to see more" rather than naming voting; a capture of a paned signed-out ride at 1440 (a sample with charts).
