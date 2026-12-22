# Design

## Context

See proposal.md for why. Every gap the guidelines audit found has landed as its own change, so this change only keeps the result true. The state it starts from, checked on 2026-12-22:

- **DIDs on screen.** Club review is fixed (d077c6d8). The Account page's technical details are the one deliberate use (`AccountUi.kt`, `AccountView.swift`). One case the audit missed remains: `ClubRepository.joinRequestViews` builds `Handle(request.member.value)` for a requester the AppView can't name. Separately, `LabelText.shownName` and the person rows show `@handle.invalid` for an unresolved handle.
- **Lexicons.** Our 9 unions are all open. Four of our lexicons hold image blobs: `feed.activity#image` and `feed.path#officialPhoto` have `alt`; `actor.profile`'s avatar and `club.profile`'s cover don't, and are decorative. Gear and club photos refer to `feed.activity#image`.
- **Scopes.** `PermissionSetCoverageTest` holds the sets to the collections and methods the app uses, but not to the kind of write. `FakeAthletePds` refuses `putRecord` for `app.bsky.*` by a hard-coded rule added with Bluesky posting.
- **Reuse notes.** `LexiconReuseTest` already fails a record lexicon with no "Reuse:" note (dev/lexicon-reuse).

## Goals / Non-Goals

**Goals:**
- Each mechanical guideline fails `check` with a message that says what to do.
- No baseline entries: every current violation is fixed or allowed by name with a reason.
- One place that says which guidelines apply, where they are met and what enforces them.

**Non-Goals:**
- Type-aware lint. The repo's detekt rules are plain analysis, and this one stays so.
- Hiding DIDs on the admin site, where operators need them, or in logs and exports.
- Judging alt text, permission wording or moderation by machine; those are the review skill's.
- Any change to a lexicon, a scope or what the AppView serves.

## Decisions

**D1. `ShowHandlesNotDids` matches by name, in three shapes.** Without types, the rule recognises a DID by its expression: a name that is `did` or ends in `Did`, or `.value` on one. It reports: (a) one passed to a text sink (`Text`, `AppText.written`, `AnnotatedString` inside a `Text`), or to a parameter named `text`, `title`, `summary`, `label`, `subtitle`, `displayName` or `handle`; (b) one as the fallback of an elvis, `ifEmpty` or `ifBlank` in such a place; (c) `Handle(x.value)` where `x` isn't itself a handle, which is what the join request did (`member` is a `Did` whose name doesn't say so). `.value` on a name that is an account by its role (`account`, `actor`, `athlete`, `author`, `club`, `member`, `requester`, `subject`, `viewer`) counts as a DID too. (a) and (b) apply to `*Ui.kt`, `*Texts.kt`, `*Screen.kt` and `*Parts.kt`; (c) to all client main code. `allowed` in `detekt.yml` lists `AccountUi` with its reason, like `NoDirectPdsWrites`' lists. *Alternative:* a `Did.toString()` that hides the value, or an opt-in annotation on `Did.value`: hundreds of legitimate uses (keys, events, comparisons) would need it.

**D2. The Swift twin is a SwiftLint custom rule.** `no_did_as_text` in `iosApp/.swiftlint.yml`, beside `no_system_clock_in_views`: a regex over `Text(verbatim: ….did)`, `Text(….did…)` and `summary:`/`title:` arguments ending in `.did` or `.did.value`. `AccountView.swift` disables it on its one line with the reason. SwiftLint runs on macOS only, as today.

**D3. An account that can't be named has one text.** The rule lives in `LabelText` (`:app-common-api`), so neither UI repeats it: `handle(…)` returns the "Unknown account" text for `Handle.INVALID` instead of `@handle.invalid`, which carries through `shownName`, "Created by", "Replying to" and proposers' names; and `handleLine(account)` returns null for `Handle.INVALID`, which the lines under a name read (`PersonRow` in Compose and Swift, the profile header). The places that skip `LabelText` and read `handle.value` as a name (`OrganizationTexts.nameOf`, `VouchTexts`, `VerificationTexts`, `TrailStewardTexts`, `CourseGrantTexts`, `VerifiedOrganizationsScreen`, the clubs settings and profile presenters, the activity page's author line) go through it. Search matching and the sign-in's own handle are left alone. The string is club review's, renamed from `club_review_unknown_account` to `unknown_account`, and `ClubModerationTexts.unknownAccount` goes. `joinRequestViews` falls back to `verifiedHandle(member)`, then `Handle.INVALID`; the DID stays in `did`, so Approve and Decline are unaffected. *Alternative:* keep `@handle.invalid`, Bluesky's convention: it reads as a real handle to people who don't know atproto.

**D4. Lexicon checks live in `:tools-lexicon` and run from `:core-lexicon`.** A `LexiconGuidelines` class walks the parsed `LexiconSet` for the namespaces an overrides file owns and returns findings in `MirrorCheck`'s form. `:core-lexicon`'s new `LexiconGuidelinesTest` runs it; `:core-lexicon-atproto`, whose lexicons are upstream's, doesn't. An image field is a `blob` whose `accept` has an `image/` type or `*/*`, or that states no `accept`, found on an object or record (and in array items); it needs a sibling `alt` string. Exemptions are a `decorative` field override with a `reason` in `core/lexicon/lexicon-overrides.json`, for the avatar and the cover. *Alternative:* add it to `MirrorCheck`: that class compares JSON with Kotlin, and these checks never look at Kotlin.

**D5. The fake PDS checks each write against the real scopes.** A test helper, `GrantedWrites`, reads a scope string and answers whether a collection and action are covered. It expands `include:` from `lexicons/**` as the PDS does, reads `repo:` with and without `action=` (none means all three), and `space:` with its collections and actions. `FakeAthletePds` asks it for every `putRecord` (create and update), `createRecord`, `deleteRecord` and each `applyWrites` item, in the repo and in spaces, and answers 403 `ScopeMissingError` as a PDS does. It checks `AppScopes.athlete(…, permissionSets = true)`, the narrowest sign-in, whatever scope the test's session carries, since most tests use the `transition:generic` fallback, which would hide the mistake. A test that sets up an older grant on purpose keeps its own scope. The hard-coded `app.bsky.` rule and the `ATHLETE_REPO_COLLECTIONS` assertion go. The club fixtures' writes are checked the same way against `AppScopes.club(true)` where the group host enforces the scope. *Alternative:* a static list of each collection's write kinds: one more list to forget, where the tests already make the writes.

**D6. Scope breadth is a reviewed list.** A test in `:core-lexicon` beside `PermissionSetCoverageTest` holds, for the athlete, club and fallback sign-ins, each scope and, for a broad one, its reason. Known broad ones: `transition:generic` (fallback deployments only), `repo:space.for-my.activity` and `repo:community.lexicon.preference.ai` (other lexicons' records that the app creates and rewrites), `aud=*` on the group host's and report methods (the host and labeler differ per club and athlete), `authority=*` on spaces (other athletes' and clubs' spaces) and `image/*` uploads. Each reason states the kinds of write the app really makes. Where one isn't used, the reason says so and the scope stays: narrowing it is a scope change of its own.

**D7. The rule names its checks in a form a test can read.** `.agents/rules/atproto-guidelines.md` is a table: guideline, where it is met, enforced by, guide. "Enforced by" names a test class, a detekt rule or a Gradle task in backticks, or says "review". `AtprotoGuidelinesRuleTest` in `:tools-lexicon`, which already reads `upstream.json`, checks that each named test or rule file exists, that each `atproto.com/guides/…` link has a `guide-*` entry, and that every requirement topic has a row. Paths in the front matter: `lexicons/**`, `core/lexicon*/**`, `core/atproto/**`, `core/data-auth/**`, `core/data-profile/**`, `feature/login/**`, `feature/onboarding/**`, `feature/profile/**` and the AppView's `index/**`. The table stays short, since it loads often; details stay in the area rules it points to.

**D8. The skill is report-only and starts from the diff.** `.agents/skills/atproto-guidelines-review/SKILL.md`, modelled on `reuse-audit`: scope (the diff against `main`, or given modules), the rule's "review" rows as its checklist, a sweep for what the lint can't see (a DID under another name, an image drawn without its alt text, a scope wider than its use), then findings ranked by effect on athletes. It has a `.claude/skills` symlink and joins `check-agent-sync.sh`'s list.

## Risks / Trade-offs

- [The DID rule misses one held under another name] → shape (c) catches the handle case, and the review skill looks for the rest. The spec says "recognisably" for this reason.
- [The DID rule flags a legitimate use] → it reports only text sinks and `Handle(…)`; the first run over the code is part of the task, and a false positive is fixed in the rule, not suppressed.
- [Checking every fake write turns up real mismatches] → that is the point. A mismatch is fixed by the narrower write, as Bluesky's was. If one needs a wider scope, stop and ask, since athletes would have to sign in again.
- [Renaming the string and dropping `@handle.invalid` change references] → rerecord only the screenshots and snapshots that show an unresolved handle, after looking at them.
- [The rule goes out of date] → D7's test covers names and links; the weekly watch covers the guides.

## Migration Plan

Nothing stored or served changes. The string rename is within one release. Rollback is reverting the commits; each check stands alone.
