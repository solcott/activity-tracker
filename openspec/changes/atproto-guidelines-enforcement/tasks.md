# Tasks

## 1. Accounts that can't be named

- [x] 1.1 Rename the string `club_review_unknown_account` to `unknown_account` (`generateIosResources`), and put the rule in `LabelText`: `handle` reads "Unknown account" for `Handle.INVALID`, and `handleLine(account)` is null for it; drop `ClubModerationTexts.unknownAccount`. Tests in `:app-common-api` cover a name, a handle, neither, and a name with a broken handle
- [x] 1.2 Read `handleLine` in the Compose and Swift `PersonRow`s and profile headers, and send the places that show `handle.value` as a name (design D3) through `LabelText`; look at and rerecord only the screenshots and snapshots that show an unresolved handle
- [x] 1.3 Make `ClubRepository.joinRequestViews` fall back to the verified handle, then `Handle.INVALID`, and correct its KDoc; `ClubSettingsRepositoryTest` covers a served profile, a verified handle and neither, and that approving still sends the requester's DID

## 2. DIDs shown as text

- [x] 2.1 Add the detekt rule `ShowHandlesNotDids` (design D1's three shapes, with an `allowed` list) and `ShowHandlesNotDidsTest`: each shape reported; keys, event arguments, comparisons, avatar seeds and `Handle(x.handle)` passed
- [x] 2.2 Switch it on in `detekt.yml` with `AccountUi` allowed and its reason; run detekt over every module and fix what it finds, with no baseline entry. Undo 1.3's fix locally to confirm the rule catches it
- [x] 2.3 Add the SwiftLint rule `no_did_as_text`, disabled on `AccountView.swift`'s one line with the reason; confirm it fails on a scratch view that shows `account.did.value` and passes over the app

## 3. Lexicon checks

- [x] 3.1 Add `LexiconGuidelines` to `:tools-lexicon`: closed unions, and image blobs with no `alt` beside them, for the namespaces an overrides file owns; a `decorative` field override with a required reason, and stale ones reported. Fixture tests cover each scenario in dev/lexicon-mirror's delta
- [x] 3.2 Run it over our lexicons in `:core-lexicon`'s `LexiconGuidelinesTest`, with the profile's avatar and the club's cover declared decorative

## 4. Permissions

- [x] 4.1 Add `GrantedWrites` to `:core-data`'s test fakes: parse a scope string, expand `include:` from `lexicons/**`, and answer whether a repo or space write of a kind is covered. Unit tests cover no `action=`, some actions, wildcards, space collections and the Bluesky scope
- [x] 4.2 Have `FakeAthletePds` check every put, create, delete and `applyWrites` item against the permission-set sign-in (or the grant a test sets up on purpose) and answer 403 `ScopeMissingError`; remove the hard-coded `app.bsky.` rule and the `ATHLETE_REPO_COLLECTIONS` assertion. Confirm that writing the Bluesky post with a put fails `BlueskyPostTest`
- [x] 4.3 Check the club fixtures' writes the same way against `AppScopes.club(true)` where the group host enforces the scope
- [x] 4.4 Fix each mismatch 4.2 and 4.3 turn up with the narrower write. Stop and ask before widening a scope, since athletes would have to sign in again
- [x] 4.5 Add the scope breadth test beside `PermissionSetCoverageTest`: the listed scopes of the athlete, club and fallback sign-ins, with a reason for each broad one (design D6)
- [x] 4.6 Offer Verified organizations to a club's owners alone, and Sign in as the club on its page when the session here doesn't cover vouches

## 5. Rule, skill and agents

- [x] 5.1 Write `.agents/rules/atproto-guidelines.md`: the front matter's paths and the table of guideline, where it is met, what enforces it and its guide (design D7), checking each claim against the code; add it to `CLAUDE.md`'s rules table
- [x] 5.2 Add `AtprotoGuidelinesRuleTest` to `:tools-lexicon`: every check the rule names exists, every guide it links has a watch entry, and every topic the spec lists has a row; add any missing `guide-*` entry to `lexicons/upstream.json`
- [x] 5.3 Write the report-only `atproto-guidelines-review` skill (design D8), with its `.claude/skills` symlink and its entry in `scripts/check-agent-sync.sh`, and add it to `CLAUDE.md`
- [x] 5.4 Add "look for an existing lexicon first" (reuse, extend, define, then the "Reuse:" note) as the first step of the `lexicon-change` skill, and the matching check to `lexicon-auditor`
- [x] 5.5 Add the new detekt rule to `CLAUDE.md`'s `:detekt-rules:test` line, and point `lexicons.md` and `data-and-auth.md` to the new checks in one line each

## 6. Verify

- [x] 6.1 Run the review skill on this change's own diff, and on the Bluesky sharing commits as a known case; fix what it gets wrong in the rule or the skill
- [x] 6.2 Look at a club's join requests with an unnamed requester in the desktop and web looks and in the iOS snapshot
- [x] 6.3 `scripts/check-agent-sync.sh`, `scripts/check-public-safety.sh`, `openspec validate atproto-guidelines-enforcement`, then the full `check` and `scripts/ios-test.sh`
