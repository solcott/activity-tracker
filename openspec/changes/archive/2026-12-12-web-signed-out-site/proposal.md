# Proposal

## Why

Signed in, the web now looks like a website; signed out, it still opens straight onto the sign-in screen, which is where anyone following a shared link lands first. A visitor sees an app's sign-in form, not a site that says what this is.

## What Changes

- **The header signed out.** The violet header shows signed out too: the mark and name, and Sign in and Create an account in place of Add and You.
- **The front page is sign-in.** The web's signed-out root becomes a page under the header: a heading in the sky saying what the app is (your activities in your own ATProto account, you choose who sees each part), the default ranges, then sign-in's promises beside its form (stacked on narrow windows), and the footer. It keeps the redesigned sign-in's content (`archive/2026-12-02-signin-safety-redesign`). There's no separate sign-in page.
- **Shared links signed out** keep today's behaviour (the link waits through sign-in), and the login screen now says what's waiting ("Someone shared an activity with you") in the promises' place, on every platform. On the web the sky reads "Sign in to see this activity" and the address bar keeps the link's path.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-signed-out-site-*.html`; they're working material and aren't committed.

- **Surfaces:** the web's signed-out front page and sign-in, wide and narrow.
- **Builds on** `web-shell` and the sign-in redesign (`LoginUi`, its surface brief `surfaces/cott-activitytracker-app-login-loginui-kt-e9d22228.md`). Web only: Android, desktop and iOS keep their sign-in.
- **Recorded:** the direction goes into the shell's surface brief (or a brief of its own on `LoginUi`), and the change gets a row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review against it, its verdict recorded in the brief, and DESIGN.md's "Web shell" and "Sign-in" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: the signed-out header, front page and footer.
- `auth/oauth-session`: the promises beside the form on the web, and the shared link's notice.
- `ui/web-history`: a waiting link keeps its address signed out.

## Impact

- **UI:** `App.kt`'s signed-out branch on the web framed by the header; `WebHeader` and `WebFooter` with a signed-out mode; `LoginUi` laid out under the sky; iOS `LoginView` draws the new notice.
- **Links:** `:app-links` names the kind of page a link opens; `LinkRequests` tells sign-in what's waiting. No new routes.
- **Depends on** `web-shell` (archived) and `web-footer-everywhere` (the footer's About).
- **Decided:** a shared public activity is not shown signed out in this change; that needs its own privacy review and is a later change.
