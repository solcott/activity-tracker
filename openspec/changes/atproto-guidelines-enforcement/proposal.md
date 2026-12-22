# Proposal

## Why

The atproto product guidelines (atproto.com/guides/product-guidelines) set out what a good atproto app does: sign in with OAuth and a handle, show handles rather than DIDs, ask only for the permissions it needs, reuse existing lexicons before defining new ones, tolerate unknown fields and union members, handle edits, deletes and account events, give images alt text, and moderate. An audit against the app found most of this already true, and seven gaps, each now its own change. But nothing keeps it true. A new screen can show a DID, a new lexicon can duplicate a community one, and a new scope can widen what we ask for, and only a reviewer who has read the guidelines would notice. The repo already enforces its own invariants with rules, skills, hooks, detekt rules and tests; the guidelines should be enforced the same way.

## What Changes

- **A rule that loads where the guidelines apply.** `.agents/rules/atproto-guidelines.md` (with its `.claude` mirror) states each guideline as it applies here, with the code that already meets it and the check that enforces it: OAuth and handle sign-in, handles shown and DIDs stored, the narrowest permissions, reuse/extend/define for lexicons, open unions and unknown fields, edits, deletes and account events, alt text, moderation, and honouring the athlete's AI preference (`community-lexicon-reuse`) in any feature that feeds their data to a model. It loads on lexicons, `core/atproto`, sign-in, profile and AppView index files.
- **A review skill.** `atproto-guidelines-review` reads a diff or a set of modules against the rule and the guides the upstream watch tracks, and reports each departure with file:line and the guideline. It's report-only, like `reuse-audit`.
- **Lexicon reuse before definition.** The `lexicon-change` skill and the `lexicon-auditor` agent gain a first step for a new record or field: look for an existing lexicon that fits (Lexicon Community, for-my.space, the Atmosphere Groups spec, Bluesky, Lexicon Garden), then extend it, and only then define our own, with the reason in the lexicon's description.
- **Mechanical checks where a guideline is mechanical.**
  - A detekt rule, `ShowHandlesNotDids`, flags code that shows a `Did`'s string rather than the actor's name or handle, or that puts one in a `Handle`. A SwiftLint rule does the same for the iOS views. The Account page's folded "Technical details" DID is deliberate and allowed. Club review, the violation the audit found, has since been fixed (d077c6d8).
  - A test over the OAuth scopes fails when a sign-in asks for a scope its list doesn't name, or for a broad one (`transition:*`, a wildcard collection, every action on another app's collection) without a reason beside it.
  - The tests' fake PDS refuses a write the permission sets don't allow, by kind: a put needs create and update, a create only create, a delete only delete. Posting to Bluesky asked for create and delete but wrote with a put, so a real PDS refused every post while the tests passed.
  - A lexicon check fails on a closed union (`closed: true`) in our own lexicons, so other apps can always add members.
  - A lexicon check fails when an image def in our own lexicons (an object holding an image blob that people see) has no `alt` property; decorative images (avatars, banners) are listed as exceptions with a reason.
- **The guides the rule cites are watched.** It relies on `track-upstream-lexicons`' guide entries, so a changed guideline shows up in the weekly issue and the rule is updated by hand.

- **The rule also covers what the second review found.** Records the client rewrites keep unknown fields (`preserve-unknown-record-fields`, which brings its own mirror check), colour contrast and keyboard use (`theme-contrast-and-keyboard`, with its own tests), and moderation reports having an owner (`moderation-report-handling`). The rule states each and points to its check.

- **One bug fixed: a join request shown by its DID.** When the AppView can't name someone who asks to join a club, `ClubRepository.joinRequestViews` puts their DID in the handle field, so the owner sees `@did:plc:…`. It shows their verified handle instead, or "Unknown account" when there is none, as club review does. The Inbox's club invites had the same fault, showing a club's DID when the AppView couldn't name it, and read the same way now. An account whose handle doesn't resolve reads "Unknown account" everywhere, not `@handle.invalid`.
- **A second bug, found by the new check: a club couldn't vouch.** Neither club sign-in asked to write `actor.vouch` in the club's repo, so its host refuses the write. Both now ask to create, update and delete that one collection (the user agreed to the wider scope). Clubs signed in to before sign in again before vouching: Verified organizations offers it. The page is now for a club's owners alone, since its host lets no one else write its public repo.

Out of scope: fixing the gaps themselves (each is its own change: `oauth-permission-sets`, `lexicon-record-validation`, `sign-in-handle-typeahead`, `bluesky-graph-and-profile-reuse`, `photo-alt-text`, `shareable-link-previews`, `community-lexicon-reuse`, `preserve-unknown-record-fields`, `theme-contrast-and-keyboard`, `moderation-report-handling`); our own namespace and publishing our lexicons (BACKLOG, and the production blocker in `docs/runbooks/appview-production.md`), which also gates turning permission sets on in release builds and sending `validate=true`.

## Design round

None. No layout changes: an account with no name and no working handle reads "Unknown account", the text club review already uses.

## Capabilities

### New Capabilities
- `dev/atproto-guidelines`: which guidelines the build enforces and how (the display check for DIDs, the scope breadth check), and what the rule and review skill cover.

### Modified Capabilities
- `auth/permission-sets`: the coverage check also covers the kind of write (create, update or delete), and broad scopes need a reason.
- `dev/lexicon-mirror`: our own lexicons may not declare closed unions, and their image defs carry `alt` unless declared decorative.

## Impact

- **Agent tooling:** new `.agents/rules/atproto-guidelines.md`, new `atproto-guidelines-review` skill, `lexicon-change` and `lexicon-auditor` updated, symlinks in `.claude/`, `CLAUDE.md`'s rules table.
- **Build:** a new detekt rule in `detekt-rules/` with tests, and its SwiftLint twin in `iosApp/.swiftlint.yml`; the scope breadth test in `:core-lexicon`; the open-union and alt-text checks in `:tools-lexicon`, run over our own lexicons by `:core-lexicon`'s tests; the write check in `:core-data`'s test fakes.
- **Depends on:** `track-upstream-lexicons` for the guide watch (landed).
- **App behaviour:** an account that can't be named reads "Unknown account" instead of its DID or `@handle.invalid`. No lexicon, scope, server or stored-data change.
