# Proposal

## Why

Signing in asks for `atproto transition:generic`, which lets the app write any record in any collection of the athlete's repo, Bluesky posts included. The guidelines ask apps to request only what they need, and the consent screen to say it in words the athlete understands. atproto now has both: granular `repo:`, `blob:` and `rpc:` scopes, and permission sets, lexicons (`type: permission-set`) that bundle them under a name and a description the PDS shows on the consent screen. We already ask for the Atmosphere Groups spec's permission sets (`org.atgrp.authParticipate`, `authManageAdmin`) and hand-built `space:` scopes, so the client and the local PDS handle them; our own collections are the part still covered by `transition:generic`. `OAuthClientConfig`'s KDoc already notes the scope should narrow once PDSes support it.

## What Changes

- **Our own permission sets.** New lexicons under `app.activitytracker` declare what the app does in words: `authAthlete` for the athlete's own use (writing the app's collections in their repo, calling our AppView's methods, and the athlete and club-discussion space grants) and `authClub` for a club's own session (what `CLUB_SCOPE` asks for under our namespace). Each has a title and description the consent screen shows. A set may hold only permissions under its own namespace, and no blob permissions (the PDS's `IncludeScope`), so blob uploads, `space.for-my.activity` writes, the Atmosphere Groups sets and clubs' events spaces (a `community.lexicon.calendar.collection` space type) stay separate scopes beside the sets.
- **Sign-in asks for them instead of `transition:generic`.** `DEFAULT_SCOPE` becomes `atproto include:<our set> include:org.atgrp.authParticipate …`, with no `transition:` scope; the club scope likewise. `rpc:` scopes name our AppView as the audience, so service-auth tokens can be minted without `transition:generic`.
- **Existing sessions keep working.** A session granted `transition:generic` already covers everything the sets do, so it keeps working with no prompt. Whenever the PDS refuses a call for a missing scope, the app keeps the queued work, says once which feature needs signing in again and offers Sign in again.
- **Production waits on the namespace, locally it works now.** A PDS resolves a permission set by its NSID's `_lexicon` DNS record. Locally the PDS already resolves our lexicons from `lexicons.test` (`publish-lexicons.sh`), so the local stack and tests use the new scopes. A build setting keeps `transition:generic` for any deployment whose namespace isn't published, and the production switch happens with the namespace change in BACKLOG.
- **A test holds it.** The scope test from `atproto-guidelines-enforcement` asserts no `transition:` scope where permission sets are on, and that every collection the app writes is covered by a requested scope.

Out of scope: choosing and publishing our namespace (BACKLOG); asking for fewer things than the app does today (each feature keeps what it needs).

## Design round

Small: the "sign in again" prompt for sessions with the old scope, and how the consent screen's wording reads (it's the PDS's screen, but our set's description is what it shows). Run the Impeccable round on the prompt when design and specs are written.

## Capabilities

### New Capabilities
- `auth/permission-sets`: the app's permission-set lexicons, what each covers, which deployments ask for them, and how a session granted the old scope carries on.

### Modified Capabilities
- `auth/oauth-session`: the requested scope, sessions granted the old scope, and asking to sign in again when a call is refused for a missing scope.
- `auth/service-auth`: service-auth tokens are minted under an `rpc:` scope for our AppView instead of `transition:generic`.
- `spaces/client-protocol`: the athlete-space grant moves inside the athlete set, and club sessions ask for the club set (spelled out for a club host that can't resolve it).

## Impact

- **Lexicons:** new permission-set lexicons under `lexicons/app/activitytracker/`; `publish-lexicons.sh` publishes them locally.
- **Client:** `AtprotoConfig` / the scope building (wherever `track-upstream-lexicons` leaves it: `AppScopes` in `:core-lexicon`), the re-sign-in prompt in `feature/login`, strings in `:ui-resources` and the iOS catalog.
- **Local stack:** the PDS must accept `include:` of our sets from `lexicons.test`; verify on PDS 0.6.0.
- **Community records we write:** the athlete set covers the community collections the app writes (calendar RSVPs, and `community.lexicon.preference.ai` once `community-lexicon-reuse` adopts it).
- **Overlaps:** `track-upstream-lexicons` moves the scope strings to the app side first; this change then rewrites them there.
- **App behaviour:** a narrower consent screen for new sign-ins; existing sessions carry on until they sign in again.
