# Design

## Context

- **Signed out today:** `App.kt` shows `CircuitContent(LoginScreen)` on the app-scoped Circuit with no shell, on every Compose platform. The web gets a full-screen sign-in.
- **The web chrome:** `LocalWebChrome` (`ui/adaptive/WebChrome.kt`) is what turns a page's `AppTopBar` into a heading in the sky, and what draws the footer's ranges and dusk band around `WebChrome.footer`. `WebHeader` and `WebFooter` (`composeApp/nav/WebHeader.kt`) are signed-in only.
- **Sign-in:** `LoginUi` draws the wordmark, the headline, one card of promises or the one notice (`LoginState.notice`: Left, Sign in again, Expired), and the field, Sign in and Create an account at the bottom. Wider windows centre the column.
- **Waiting links:** `LinkRequests` (`:app-host`, `AppScope`) holds the pending `LinkRequest`. `onShownTab` marks the app's own links (a recording's notification, the Account page). The web's start-up URL calls `request`. `BrowserHistorySync` sets the address bar to `/` when a session closes.
- **The footer's About** comes from `web-footer-everywhere`, which this change follows.

## Goals / Non-Goals

**Goals:**
- Sign-in on the web as the site's front page, framed by the header, sky and footer.
- A notice naming what a shared link waits to show, on every platform's login screen.
- The address bar keeping a waiting link's path signed out.

**Non-Goals:**
- Showing any page signed out (a public activity, profile or club). That needs its own privacy review.
- A separate `/signin` page or a marketing page.
- Changing sign-in on Android, desktop or iOS beyond the new notice.

## Decisions

### The signed-out frame
- `App.kt`'s signed-out branch on the web wraps `LoginScreen` in `WebSignedOutShell` (composeApp `nav/`), which pins `WebHeader` in a signed-out form and provides `LocalWebChrome` with a signed-out footer. Other platforms keep the bare `CircuitContent`.
- **Header:** `WebHeader` takes a `WebHeaderMode`: `SignedIn` (today's) or `SignedOut(onSignIn, onCreateAccount)`. Signed out it draws the mark, Sign in as a white text link and Create an account as the white pill, and under 600dp only the mark and a Sign in pill. The mark scrolls the page to the top.
- **Header actions reach the page:** the header can't send `LoginEvent`s itself (the shell doesn't see the login state), so `WebSignedOutShell` provides a `LoginShellActions` local (a `FocusRequester` and a `BringIntoViewRequester` for the field, and a `createAccount` callback) that `LoginUi` fills while it is composed. Sign in focuses and scrolls to the field; Create an account sends `LoginEvent.CreateAccount`.
- **Footer:** `WebFooter` takes the same mode. Signed out it draws the brand and About (Privacy, Source code in debug) without Explore, You or the handle.

### Sign-in laid out on the web
- Under `LocalWebChrome`, `LoginUi` drops its own wordmark and draws its headline as the page heading: `AppTopBar(title = headline, subtitle = lede)` inside an `AppScaffold`, which the chrome turns into the sky. The ranges are the chrome's default ranges, since the signed-out frame passes no week (`web-live-ranges` draws data only when given a week).
- From `Expanded` (840dp) the promises card (or notice) and a sign-in card sit side by side in the 1040dp column, the field, Sign in and Create an account in the card. Narrower, they stack as on a phone. The decision follows the frame, not the platform: only the web provides the chrome.
- The page scrolls in a `ReadableScrollColumn`, so it ends with the footer at the window's foot (`FooterAtFoot`).

### The waiting link's notice
- **Kind:** `SharedPage` (`:feature-login-api`): Activity, Profile, Club, Place, Post, Page. `AppLinkRoutes.sharedPageOf(link)` (`:app-links`, which already sees the login contract) maps a link's first path segment: an activity or its pages is Activity; a profile or its lists Profile; a club Club; a segment, trail or site Place; a post Post; anything else Page.
- **Source:** `WaitingLinks` (`:feature-login-api`, `val shared: StateFlow<SharedPage?>`) is implemented by `LinkRequests` (pending, not `onShownTab`, mapped through `sharedPageOf`) and bound in `AppScope`. `LoginPresenter` takes it and puts it in `LoginState.shared`.
- **Notice:** `LoginNotice.Shared(page)` comes last in `LoginState.notice`'s order (Left, Sign in again, Expired, Shared). `LoginTexts` (`:feature-login-api`) gives the notice's title and line and the sky's heading per kind, as `AppText`s both UIs resolve.
- **iOS:** `LoginView` draws `LoginNotice.Shared` in the promises' place like the others. No layout change on iOS.

### The address bar signed out
`BrowserHistorySync` leaves the address bar alone while signed out and a link waits (the start-up URL is already in it), and sets `/` when no link waits. When the link opens after sign-in, the session's history takes over as today. Sign-in's redirect already keeps the link (`ui/deep-links`).

## Risks / Trade-offs

- **The notice names a kind before the link is resolved.** A link to a deleted activity still says "an activity". It's resolved only after sign-in, as today.
- **A second header mode** in `WebHeader`. Kept as one composable so the bar's measures can't drift between signed in and out.
- **`LoginUi` gains a web layout.** It's gated on `LocalWebChrome`, which only the web shell provides, so Android and desktop screenshots stay as they are.
