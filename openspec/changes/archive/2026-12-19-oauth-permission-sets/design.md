# Design

## Context

See proposal.md for why. The scope strings live in `AppScopes` (`:core-lexicon`) as constants: `DEFAULT_SCOPE` (athletes), `CLUB_SCOPE` (a club's own session, from `provisionGroup` or signing in as the club) and `DECLARED_SCOPE` (their union, the hosted client metadata's `scope`). `NetworkConfigs` and `AppAtproto` pass them to `OAuthClientConfig`.

What the PDS (`@atproto/oauth-scopes` 0.6.0, `@atproto/oauth-provider` 0.30.0 in the pinned image) does with a set, read from its code:
- **What a set may hold.** `include:<nsid>` keeps only `repo:`, `rpc:` and `space:` permissions from the set. `repo:` collections and `rpc:` methods must sit under the set's own NSID group (`app.activitytracker.` for `app.activitytracker.authAthlete`). A `space:` permission is checked only on its space type, so its collections may be anyone's. `blob:` permissions are dropped.
- **Audiences.** An `rpc:` permission in a set may not name an audience. It either uses `aud=*` or, with `inheritAud: true`, takes the `aud` of the `include:` scope, which must be an absolute DID reference (`did:…#fragment`).
- **The granted scope.** The provider turns each `include:` into the granular scopes it grants (`buildTokenScope`), so the scope the client is told it holds lists `repo:…`, `rpc:…` and `space:…` values, never the `include:`. The app's grant checks (`SessionClients.hasClubScopes`, `canWriteToClubDiscussions`, `canDeleteSpaces`) already read granular `space:` values, and keep working.

`publish-lexicons.sh` already publishes every lexicon whose main def is `permission-set` from `lexicons.test`, so the local PDS resolves the sets as soon as their JSON exists.

**Measured on the local PDS (task 1.2).** With both sets published from `lexicons.test`, the PDS's own `IncludeScope` expands `include:app.activitytracker.authAthlete?aud=did:web:localhost%253A8081%23activity_appview` into four granular scopes: one `repo:` naming the 49 collections, the two `space:` grants and one `rpc:` naming the 95 methods with `aud=did:web:localhost%3A8081#activity_appview`. The club set expands the same way into its three `space:` grants and `rpc:app.activitytracker.club.notifyClub?aud=*`. A DID holding `%` (the local `did:web`) is escaped once more inside the include's query, as the scope parser decodes it.

What the app writes outside `app.activitytracker` in a repo: only `space.for-my.activity` (feed/formy-mirror). In spaces it writes `community.lexicon.calendar.rsvp` into clubs' events spaces, which are a `community.lexicon.calendar.collection` space type. Blobs are images, activity files and avatars.

## Goals / Non-Goals

**Goals:**
- New sign-ins on a deployment with the sets carry no `transition:` scope, and grant nothing the app doesn't use.
- Existing sessions never break.

**Non-Goals:**
- Choosing the production namespace (BACKLOG). The sets live under `app.activitytracker` like every lexicon today, and move with them.
- Localized set titles. The lexicon format allows them; English only for now, like the rest of the lexicons' descriptions.

## Decisions

### D1. Two sets, plus four scopes beside them
`app.activitytracker.authAthlete` holds:
- `repo:` for every `app.activitytracker` collection the app writes to the athlete's repo;
- `rpc:` for every `app.activitytracker` query and procedure clients call on the AppView, with `inheritAud: true`;
- the athlete space grant (today's `space:app.activitytracker.space.athlete?authority=*&…`);
- the club discussion space grant (today's `CLUB_DISCUSSION_SCOPE`; its type is ours, its collections may be anyone's).

`app.activitytracker.authClub` holds what `CLUB_SCOPE` asks for under our namespace: the club, club discussion and club trails space grants, and `rpc:app.activitytracker.club.notifyClub` with `aud=*`.

Beside them, as plain scopes:
- `blob:image/*` plus the activity file types the app uploads, listed by MIME type from `ActivityFileReader`'s formats;
- `repo:space.for-my.activity`;
- the Atmosphere Groups sets (unchanged);
- clubs' events space grants: the member's (today's `CLUB_EVENTS_SCOPE`) for athletes, and the club's for club sessions;
- the group host's internal methods an athlete calls with service auth as a founder or member (`provisionGroup`, `deleteGroup`, `listSpaceRecords`, `checkGroupHandle`, `updateGroupHandle`), which no Atmosphere Groups set holds;
- `rpc:com.atproto.moderation.createReport?aud=*`, since reports are proxied through the PDS to the labeler.

The last two were found by tracing every call the data tests make (`AppScopes.ATHLETE_SEPARATE_SCOPES`): `transition:generic` had covered them silently.

The athlete set's `repo:` names every athlete space collection, since a Public record of any of them lives in the repo, plus the records only ever kept there (profile, vouch, organization, routes, segments and their name proposals, sites and their reports, trail reports and detail suggestions, follows and follow approvals): `AppScopes.ATHLETE_REPO_COLLECTIONS`.

*Alternative:* one set for everything with `aud=*` RPC. Rejected because it would grant a club's powers to every athlete session and let any service receive the athlete's service auth.

### D2. The AppView is named in the include, at runtime
The athlete sign-in asks for `include:app.activitytracker.authAthlete?aud=<appViewDid>#activity_appview` (the `#activity_appview` service the AppView's DID document already declares). The AppView's DID differs per environment, so the scope can't stay a constant.

`AppScopes` gains builders of the AppView DID and the switch: `athlete(appViewDid, permissionSets)`, `club(permissionSets)` and `declared(appViewDid, permissionSets)`. Off, each returns today's constant (`DEFAULT_SCOPE`, `CLUB_SCOPE`, `DECLARED_SCOPE`), which stay as the "off" strings and the tests' fixtures. `NetworkConfigs` computes the DID and builds the client's scope and declared scope with them. The AppView builds its hosted metadata's `scope` from its own `serviceDid`.

Clients now always ask the PDS for service auth to the AppView with `aud=<appViewDid>#activity_appview`, whichever scope they hold: `transition:generic` allows any audience, and the AppView already accepts both forms.

*Alternative:* `aud=*` inside the set. Rejected for the same reason as D1: any service could receive the athlete's service auth.

### D3. One build switch picks the sets or `transition:generic`
A Gradle property, `activitytracker.permissionSets` (default: on in debug builds, off in release builds, so a release pointing at production stays off until the namespace is published), is generated into the client config and passed to the AppView (`APPVIEW_PERMISSION_SETS`). It picks between the two scope builders.
- **Off:** today's strings, `transition:generic` and the hand-built `space:` scopes.
- **On:** the sets and the D1 scopes.

The production deployment sets it to `false` until the namespace is published (Migration Plan). The client and its hosted metadata always agree, because both read the same property in one build.

### D4. The sets are checked against what the app writes
A JVM test in `:core-lexicon` (`PermissionSetCoverageTest`) reads the two set JSON files and checks the following:
- every `app.activitytracker` collection in `Nsid.indexedCollections` that clients write is in the athlete set or, if only a club writes it, the club set;
- every XRPC descriptor clients call on the AppView is in the athlete set's `rpc:`;
- nothing outside our namespace is in a set, and no set holds a `blob:`, since the PDS would silently drop it;
- the "on" scope strings contain no `transition:`, and every `include:` names a set that exists.

What clients write is listed in `AppScopes.ATHLETE_REPO_COLLECTIONS` and `ATHLETE_APPVIEW_METHODS`, which the test compares with the set's JSON both ways. Operation kinds don't name their collections, so the lists are held to what the app does by the data tests' fake PDS (`FakeAthletePds`): a repo `putRecord` of an `app.activitytracker` collection, or service auth for an `app.activitytracker` method, that the lists lack fails the test that made it. This is the guidelines-enforcement test the proposal points to, and `atproto-guidelines-enforcement` reuses it.

### D5. Refused calls are held and point to signing in again (design round)
The design round settled both surfaces by reusing what's there. DESIGN.md's Notices, Banners and Sign-in sections already cover them, so nothing new is drawn.
- **A page whose action is refused** shows its existing sign-in-again notice (`signInAgainItem` / `SignInAgainNoticeUi`; iOS's equivalent): an ink card naming the feature, with Sign in again outlined. This is how Clubs and private details already ask. A new `UiError.Kind` per feature isn't needed. A missing scope outside the spaces, from any call (the PDS's `ScopeMissingError` naming a `repo:`, `blob:`, `rpc:` or `identity:` scope), maps to one kind, `UiError.Kind.PermissionsSignInAgain` ("Sign in again to give Activity Tracker the permission this needs. Anything waiting to upload is kept."), in `UiError.of` itself, so every screen's error path shows it whatever action failed; `asksSignInAgain` counts it, so a list's `SignInAgainNotice` offers Sign in again. A missing `space:` scope keeps `UiError.Kind.SignInAgain` and its line about private sharing, which is still what it means. One kind, not `SignInAgain` for both, because that kind's line names private sharing, which a refused Public like isn't.
- **A queued save refused for a missing scope** is held, not discarded. The outbox's refused-change path (`RejectedChanges`) gets a reason, `NeedsSignIn`. Such a change:
  - keeps its hold key, so later writes to the same record wait behind it;
  - shows in the refused-uploads list with Sign in again in place of Retry and Discard;
  - is retried on its own after the next sign-in.

  The refused-uploads banner says how many. One banner per kind of refusal replaces the spec's "once per session" wording: it appears while held changes exist and goes when they upload. The oauth-session spec's "A missing scope asks once to sign in again" is reworded to match (below).
- **The login screen when the PDS can't load a set** (`invalid_scope` naming one of our sets) shows a failure under the field, in the error colour as every sign-in failure is: "<host> couldn't load Activity Tracker's permissions. Try again in a few minutes." It is not a notice, since the athlete isn't on the page because of it. No retry with a wider scope.

The spec change: the requirement "A missing scope asks once to sign in again" now says the app shows the feature's sign-in-again notice where the refusal happened, and holds a refused queued save as needing sign-in. Its scenarios are reworded to that.

### D6. The club session asks for the set, and falls back
`provisionGroup` and the club sign-in send the club "on" scope. If the club's host answers `invalid_scope` naming `app.activitytracker.authClub`, the client asks once more with the spelled-out scopes (today's `CLUB_SCOPE`). It remembers the fallback per host for the session, so it asks twice only once.

Whether group-host 0.15.0 resolves third-party sets is measured first (task 1.1). Its console code parses `include:` scopes but labels unknown sets "unknown", which suggests it doesn't resolve them. If it never does, the fallback is simply the path the club session takes, and nothing else changes.

**Measured on group-host 0.15.0 (task 1.1, in part).** A DPoP-signed PAR to the local host with `include:app.activitytracker.authClub` is accepted (201): the host refuses nothing at PAR. It resolves sets only through `com.atproto.lexicon.schema` records found by `_lexicon.` DNS, with no override for a local authority, so it can't resolve ours locally, nor in production until the namespace is published. Whether it then refuses at consent or grants the include as nothing is not yet measured. If it grants nothing, `invalid_scope` never comes and the fallback never runs. **Decision.** Club sessions keep asking for the spelled-out `CLUB_SCOPE` in both switch positions until the namespace is published and the host can resolve `authClub` by DNS. `AppScopes.club(true)` and the club set stay, declared in the client metadata, for that later move, and the fallback is built with it.

## Risks / Trade-offs

- **A PDS that doesn't support permission sets at all** (older than mid-2025) would refuse the request. → Such PDSes have no Spaces either, so the app already can't serve those athletes' private data. The login failure says their server couldn't load the permissions.
- **A set lookup cached as failed** (5 minutes on the PDS) blocks new sign-ins for that time after a bad publish. → `publish-lexicons.sh` runs before the AppView starts and drops the PDS's cached copies, as it does for space declarations.
- **The list of RPC methods can drift** from what clients call. → D4's test fails on any descriptor missing from the set.
- **Held saves wait indefinitely** if the athlete never signs in again. → They show in the refused-uploads list and keep the hold key, like any refused change. Discarding stays possible from the decision card.

## Migration Plan

1. Land with the switch on by default. Local stacks and CI use the sets.
2. The production deployment keeps `activitytracker.permissionSets=false` (in `deploy/fly/appview.toml`'s build args and the release client builds) until the namespace is published with a `_lexicon` record. Flipping it is a one-line change, recorded in the namespace's BACKLOG item.
3. Rollback: set the switch off. Sessions granted the sets keep their granular scopes until they sign in again, and those scopes cover everything the app does, so nothing breaks.
4. Local accounts need nothing. Their existing `transition:generic` sessions keep working (oauth-session spec), and the next sign-in asks for the sets.
