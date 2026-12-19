# Tasks

## 1. Measure the hosts

- [x] 1.1 On the local stack, try `provisionGroup` and a club sign-in on group-host 0.15.0 with a scope holding `include:app.activitytracker.authClub` (once the set from 2.2 is published), and record in design.md D6 whether the host resolves it or answers `invalid_scope`; verify by the recorded answer and the host's log line.
- [x] 1.2 Confirm the local PDS grants `include:app.activitytracker.authAthlete?aud=<AppView DID>#activity_appview` and returns it expanded into granular `repo:`/`rpc:`/`space:` scopes, by signing in with a hand-built request (`curl` against the PDS's PAR endpoint, or a JVM test against the stack) and recording the granted scope in design.md's Context.

## 2. The permission-set lexicons

- [x] 2.1 Add `AppScopes.writtenCollections` (every `app.activitytracker` collection clients write to a repo) and the list of AppView methods clients call, fed by the outbox's operation kinds and the space writers; verify with `OutboxOperationTest` failing for an operation kind whose collection is missing from it.
- [x] 2.2 Write `lexicons/app/activitytracker/authAthlete.json` and `authClub.json` (`type: permission-set`, plain-words `title` and `description` naming no NSID) per design D1, with the AppView methods' `rpc:` using `inheritAud`; verify with `./gradlew lintLexicons` and `docker/scripts/publish-lexicons.sh` publishing both.
- [x] 2.3 Add `PermissionSetCoverageTest` in `:core-lexicon` (design D4: every written collection and called method covered, nothing outside our namespace, no `blob:` in a set, no `transition:` in the "on" scopes, every `include:` names a set that exists); verify it fails when a collection is removed from the athlete set and passes otherwise (`./gradlew :core-lexicon:jvmTest --tests "*.PermissionSetCoverageTest"`).
- [x] 2.4 Mirror the two sets in the lexicon tooling so `LexiconMirrorTest` accepts `permission-set` lexicons (an override with its reason if they get no Kotlin model); verify `./gradlew :core-lexicon:jvmTest`.

## 3. Building the scope

- [x] 3.1 Add the `activitytracker.permissionSets` Gradle property (default `true`), generated into the client config and passed to the AppView's run task and image as `APPVIEW_PERMISSION_SETS`; verify the generated config and `scripts/run-appview.sh`'s environment carry it.
- [x] 3.2 Turn `AppScopes`' constants into builders of the AppView DID and the switch (`default`, `club`, `declared`; design D2, D3), with the "off" builders giving today's strings exactly; verify with a unit test comparing "off" to the current constants and checking "on" names both sets, the blob, `space.for-my.activity` and events-space scopes, and no `transition:`.
- [x] 3.3 Pass the AppView DID and switch through `NetworkConfigs`, `AppAtproto`, `ClubSignIns` and `ClubRepository.provisionGroup`, and update the test fixtures that use `AppScopes.DEFAULT_SCOPE`/`CLUB_SCOPE`; verify with `./gradlew fastCheck`.
- [x] 3.4 Build the AppView's hosted client metadata `scope` from its own `serviceDid` and the switch; verify with an AppView test that the metadata's scope equals `AppScopes.declared(serviceDid)` in both switch positions.
- [x] 3.5 Update `docker.md`, `data-and-auth.md` and the `local-stack` skill (the sets, `publish-lexicons.sh` publishing them, the switch); verify `scripts/check-agent-sync.sh` passes.

## 4. Sessions and refusals

- [x] 4.1 Map a PDS refusal for a missing scope on any call (repo writes, blob uploads, service-auth minting, space calls) to one `ScopeMissing` failure that feature code turns into `UiError.Kind.SignInAgain` with the feature's own line; verify with tests for a refused like, a refused photo upload and a refused `getServiceAuth`, each giving the sign-in-again notice and leaving the session signed in.
- [x] 4.2 Hold a queued save refused for a missing scope as a refused change with reason `NeedsSignIn` (keeps its hold key, never discarded on its own, retried after the next sign-in); verify in `OutboxRejectionTest` that the write survives, later writes to the record wait, and it uploads after a new session with the scope.
- [x] 4.3 Show held `NeedsSignIn` changes in the refused-uploads list with Sign in again in place of Retry and Discard's segmented choice, on Compose and SwiftUI, with strings in `:ui-resources` and the iOS catalog (`generateIosResources`); verify with a presenter test, an `app/fixtures` sample, the Android screenshot reference and the iOS snapshot.
- [x] 4.4 Show the login screen's failure "<host> couldn't load Activity Tracker's permissions. Try again in a few minutes." when the authorization request fails `invalid_scope` naming one of our sets, with no retry at a wider scope; verify with a login presenter test using a fake PDS that refuses the set.
- [x] 4.5 Club sessions keep the spelled-out `CLUB_SCOPE` in both switch positions until the group host can resolve `authClub` (design D6, decided after 1.1); verify `ClubSignIns` and `provisionGroup` still ask for `AppScopes.CLUB_SCOPE`.
- [x] 4.6 Confirm a session granted `transition:generic` keeps working (saves, likes, service auth, spaces) and the Account page calls it current; verify with a session test using the old scope string.

## 5. End to end

- [x] 5.1 On the local stack, sign in fresh on Android, iOS, desktop and web: the consent screen shows the athlete set's title and description; a Public and a Followers activity save, a photo uploads, the feed loads, a club event RSVP and a discussion comment write; verify by each appearing in the AppView and no `ScopeMissingError` in the client logs.
- [x] 5.2 Sign in as a club and provision a new one on the local group host; verify the club's profile edit and a thread pin succeed.
- [x] 5.3 Run `./gradlew check`; verify it passes.

## Workflow follow-up

- Move club sessions to `AppScopes.club(true)` with the D6 fallback once the group host resolves `authClub` by DNS.
- Flip `activitytracker.permissionSets` on in production with the namespace change (BACKLOG), once its lexicons resolve by DNS.
- Archive the change after review.
