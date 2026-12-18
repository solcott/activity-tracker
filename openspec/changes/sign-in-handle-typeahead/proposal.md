# Proposal

## Why

Sign-in asks for a handle in a plain text field ("Handle (e.g. you.bsky.social)"). The guidelines recommend helping people find their handle as they type, because many don't remember its exact form (`alice.bsky.social`, a custom domain, a PDS's own suffix), and a mistyped handle fails only after a network round trip with a vague error. Returning athletes on the same device shouldn't have to type it at all.

## What Changes

- **Accounts used on this device come first.** Focusing the handle field lists the accounts that have signed in on this device (handle, name, avatar), most recent first; tapping one fills it and goes on to sign-in. Signing out with "forget this account" removes it from the list.
- **Suggestions as you type.** After two characters the field suggests matching accounts from our AppView, through a new query that needs no sign-in. It returns only accounts the AppView already serves to a viewer who isn't signed in (`profile/signed-out-visibility`: an athlete who opted out, or whose Bluesky profile carries `!no-unauthenticated`, never appears), and only handle, display name and avatar.
- **Searching all of Bluesky is opt-in.** Our AppView knows only accounts that already use the app, so under its suggestions the field offers "Can't find your account? Search all Bluesky accounts". Choosing it explains, in one sentence, that what's typed will be sent to Bluesky's public search, and turns that search on (`app.bsky.actor.searchActorsTypeahead` on Bluesky's public AppView, no sign-in needed). Results then list ours first and Bluesky's after, without duplicates, marking accounts that don't use the app yet. The choice is remembered on this device, since nobody is signed in yet, and can be turned off from the same place and from Settings. It is off by default, and nothing is sent to Bluesky before it is chosen.
- **Typing still works.** Any handle or DID can still be typed; suggestions never block sign-in, and an account that isn't in the AppView (a first-time athlete) signs in as today.
- **Handles are checked before redirecting.** The field resolves the typed handle (`IdentityResolver`) before starting OAuth and says plainly when it doesn't resolve, instead of failing at the authorization server.

Left to design: whether the client calls Bluesky's public search directly (on the web this needs the endpoint to allow cross-origin requests, not yet confirmed) or through our AppView, which keeps the athlete's IP address from Bluesky but carries the traffic; Bluesky sees what's typed either way.

Out of scope: account switching between several signed-in accounts; searching any AppView other than ours and Bluesky's.

## Design round

Yes: the suggestion list under the handle field on Android, desktop, web and iOS, the device-accounts list, the Bluesky search offer and its one-line explanation, how Bluesky results are marked, empty and error states. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `auth/handle-typeahead`: the device's account list, the signed-out suggestion query and what it may return, the opt-in Bluesky search and what is sent before and after choosing it, and resolving the handle before sign-in.

### Modified Capabilities
- `auth/oauth-session`: forgetting an account on sign-out removes it from the device list.
- `ui/settings-layout`: the device setting for Bluesky search.
- `profile/signed-out-visibility`: the new query honours the same opt-outs as every other query without a viewer.

## Impact

- **Lexicons:** a new `app.activitytracker.actor.searchActorsTypeahead` query (no viewer), with its Kotlin mirror and AppView route; rate-limited per IP (`dev/rate-limits`).
- **Client:** `feature/login` (api, presenter, UI), iOS sign-in screen, a small Room table or settings entry for device accounts and the Bluesky search choice in `:core-data-auth`, the Settings entry; `app.bsky.actor.searchActorsTypeahead` vendored through `track-upstream-lexicons` with a hand-written descriptor.
- **AppView:** the route over the existing actor search index, the signed-out filter, the privacy catalogue entry in `privacy-model.md`.
- **Privacy:** the catalogue in `privacy-model.md` notes the device-level choice and that nothing goes to Bluesky without it.
- **App behaviour:** faster sign-in; no change to who can see whom.
