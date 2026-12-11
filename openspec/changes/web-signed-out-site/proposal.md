# Proposal

## Why

Signed in, the web now looks like a website; signed out, it still opens straight onto the sign-in screen, which is where anyone following a shared link lands first. A visitor sees an app's sign-in form, not a site that says what this is.

## What Changes

- **The header signed out.** The violet header shows signed out too: the mark and name, and Sign in and Create an account in place of Add and You.
- **A front page.** The web's signed-out root becomes a page under the header: a heading in the sky saying what the app is (your activities in your own ATProto account, you choose who sees each part), the ranges, then sign-in's promises and its two actions, and the footer.
- **Sign-in under the header.** Signing in keeps the redesigned sign-in screen's content (`archive/2026-12-02-signin-safety-redesign`), framed by the header and sky rather than full screen.
- **Shared links signed out** keep today's behaviour (the link waits through sign-in), with the front page's frame around the sign-in step.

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
- `ui/web-shell`: the signed-out header and front page.
- `auth/oauth-session` or `auth/create-account`, where sign-in's entry points are specified (to confirm when the specs are written).

## Impact

- **UI:** `App.kt`'s signed-out branch on the web framed by the header; `WebHeader` with signed-out actions; `LoginUi` laid out under the sky.
- **Links:** `:app-links` routes for the front page and sign-in.
- **Depends on** `web-shell`.
- **Open questions:**
  1. Should a shared link to a public activity show that activity signed out (read-only, from the AppView) rather than asking to sign in first? That is a bigger change, with its own privacy review.
