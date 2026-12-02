---
version: 1
slug: "cott-activitytracker-app-login-loginui-kt-e9d22228"
primary_target: "feature/login/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/login/LoginUi.kt"
related_targets: ["feature/report/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/report/ReportUi.kt","feature/moderation/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/moderation/ModerationUi.kt","iosApp/iosApp/Screens/LoginView.swift","iosApp/iosApp/Screens/ReportSheet.swift","iosApp/iosApp/Screens/ModerationView.swift"]
---

# Sign-in and safety

Mode: Operate. Audience: an athlete arriving signed out (new to the app or ATProto, or returning after an expiry, a permissions change or leaving), and a signed-in athlete reporting something that's wrong; the app's moderators opening a reported subject on desktop or web. Job: say in a glance what's different about this app, get a returning athlete signed in with one field, give a newcomer a way to an ATProto account without the app running a host, and let a report be sent from one sheet that says what happens next. Constraints: Compose (Android, desktop, web) and SwiftUI each in their idiom; every rule of `auth/oauth-session`, `auth/leaving`, `moderation/reports`, `moderation/private-subjects` and `moderation/labels` stays; the app runs no PDS, so creating an account points to existing hosts; OpenSpec change `signin-safety-redesign`.

## Direction contract

THESIS: Sign-in states the app's three promises (your activities live in your own account, you choose who sees each part, leave any time) as numbered rows, with the one handle field and Sign in pinned at thumb height and a path to create an ATProto account at a host; notices that explain why the athlete is here replace the promises; reporting is one sheet whose sent state says what happens next before offering Block; it refuses the category's logo-and-two-buttons splash and a marketing carousel.

OWN-WORLD: The Trailhead Board: paper-grey ground, the wordmark in ink, a 26px semibold headline, one white hairline card at 16px of numbered rows (a grey numeral disc, semibold title, ink-muted line), the outlined handle field and the full-width filled violet Sign in at the bottom, Create an account as a violet text link; notices as a card of title and line; the report sheet's reasons as a choice list with one-line descriptions; Block outlined in error colour, never filled.

STORY: A newcomer opens the app, reads the three promises, taps Create an account, picks a host and signs up in the browser, and comes back signed in; a returning athlete whose session expired sees a card saying so (and that their recording still runs) above the field with their handle filled, and taps Sign in again; an athlete reports a ride as harassment from one sheet, reads that the moderators will review it and that the author isn't told who reported, and blocks the author from the card.

FIRST VIEWPORT: Phone, signed out: wordmark top-left, "Track every sport. Keep your data." headline, a card of three numbered promise rows; at the bottom the handle field, the filled Sign in, and "New to ATProto? Create an account". With a notice (expired, sign in again, left): the notice card in the promises' place and the field filled. Report: a sheet with Cancel, Report activity and Send in its header, What's wrong? over a choice list of six reasons each with a line, the note field, and the moderators' access note visible.

FORM: Ownership first, the third dealt card (Account check led, Trail board split second), locked 2026-12-01 without a steer. seed: none (unavailable)

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: a notice replaces the promise card in place, so the field and Sign in never move. Motion grammar: the platform's own sheet and keyboard; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/si-ownership.html`, `si-account.html`, `si-split.html`.

## Finish review (2026-12-02)

Verdict: ship after fixes, on Android and iOS captures against this contract and DESIGN.md. Kept: the three-promise card with grey numeral discs; a notice taking exactly the promises' slot while the field and Sign in stay put; Block outlined in the error colour, never filled; report reasons as a choice list, each with its line.

Fixed:
- A failed Send shows at the top of the report sheet.
- A single next step has no numeral.
- The Block card is titled "Stop seeing <name>?".
- "ATProto" is capitalised in the left notice and the leave page.
- The Create an account link wraps as one sentence at large text.
- Wider windows centre the sign-in column instead of pinning it.
- The report sheet has one left edge.
- The button reads "Sign in again" under an expiry or sign-in-again notice.
- iOS Moderation's Open sits with its field.
- FORM's raw seed key was replaced, since the reference couldn't be recovered.

Not taken: the Block card's person row (the report state carries only the author's name), and on Compose the activity's badge stays above its card, since the activity card has no header slot.
