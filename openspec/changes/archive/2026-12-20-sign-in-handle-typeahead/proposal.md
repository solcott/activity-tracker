# Proposal

## Why

Sign-in asks for a handle in a plain text field ("Handle (e.g. you.bsky.social)"). The guidelines recommend helping people find their handle as they type, because many don't remember its exact form (`alice.bsky.social`, a custom domain, a PDS's own suffix), and a mistyped handle fails only after a network round trip with a vague error. Returning athletes on the same device shouldn't have to type it at all.

## What Changes

- **Accounts used on this device come first.** Focusing the handle field lists the accounts that have signed in on this device (handle, name, avatar), most recent first; tapping one fills it and goes on to sign-in. Every sign-in is remembered; the Account page's "Sign out and forget this account" (under Sign out) and a Forget button on each listed account remove it.
- **Suggestions as you type.** After two characters the field suggests matching accounts from our AppView, through a new query that needs no sign-in. It returns only accounts the AppView already serves to a viewer who isn't signed in (`profile/signed-out-visibility`: an athlete who opted out, or whose Bluesky profile carries `!no-unauthenticated`, never appears), and only handle, display name and avatar.
- **Searching all of Bluesky is opt-in.** Our AppView knows only accounts that already use the app, so under its suggestions the field offers "Can't find your account? Search all Bluesky accounts". Choosing it explains, in one sentence, that what's typed will be sent to Bluesky's public search, and turns that search on (`app.bsky.actor.searchActorsTypeahead` on Bluesky's public AppView, no sign-in needed). Results then list ours first and Bluesky's after, without duplicates, marking accounts that don't use the app yet. The choice is remembered on this device, since nobody is signed in yet, and can be turned off from the same place and from Settings. It is off by default, and nothing is sent to Bluesky before it is chosen.
- **Typing still works.** Any handle or DID can still be typed; suggestions never block sign-in, and an account that isn't in the AppView (a first-time athlete) signs in as today.
- **Handles are checked as you type.** Sign in already resolves the handle before opening the browser. Now, when typing pauses on something that looks like a full handle, the field resolves it and says "No account found for that handle" before Sign in is tapped.

Decided: the client calls Bluesky's public search directly (its endpoint allows cross-origin requests, so the web app can too). Bluesky sees the athlete's IP address and what's typed, which the opt-in's sentence says; our AppView carries none of it.

Out of scope: account switching between several signed-in accounts; searching any AppView other than ours and Bluesky's.

## Design round

Yes: the suggestion list under the handle field on Android, desktop, web and iOS, the device-accounts list, the Bluesky search offer and its one-line explanation, how Bluesky results are marked, empty and error states. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `auth/handle-typeahead`: the device's account list, the signed-out suggestion query and what it may return, the opt-in Bluesky search and what is sent before and after choosing it, and resolving the handle before sign-in.

### Modified Capabilities
- `auth/oauth-session`: on a phone the suggestions take the promises' place while the field has focus, and a handle with no account shows under the field.
- `auth/account-page`: Sign out and forget this account, under Sign out.
- `ui/settings-layout`: the device setting for Bluesky search.
- `profile/signed-out-visibility`: the new query honours the same opt-outs as every other query without a viewer.

## Impact

- **Lexicons:** a new `app.activitytracker.actor.searchActorsTypeahead` query (no viewer), with its Kotlin mirror and AppView route; rate-limited per IP (`dev/rate-limits`).
- **Client:** `feature/login` (api, presenter, UI), iOS sign-in screen, a Room table for device accounts (a schema bump) and a device flag for the Bluesky search choice in `:core-data-auth`, the Settings switch, the Account page's second sign-out row; `app.bsky.actor.searchActorsTypeahead` vendored into the `bsky` upstream entry with a hand-written output type.
- **AppView:** the route with prefix matching and a vendor migration adding prefix indexes, the signed-out filter, the privacy catalogue entry in `privacy-model.md`.
- **Privacy:** the catalogue in `privacy-model.md` notes the device-level choice and that nothing goes to Bluesky without it.
- **App behaviour:** faster sign-in; no change to who can see whom.
