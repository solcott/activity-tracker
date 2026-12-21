# Proposal

## Why

The guidelines encourage apps to build on what an account already has on the network rather than make people start over. An athlete who signs in with a Bluesky account already has a name, an avatar, a bio and a list of people they follow, all public records in their own repo. Today they start with an empty profile and an empty network: our profile (`app.activitytracker.actor.profile`) and follows (`app.activitytracker.graph.follow`) are separate, and the AppView reads Bluesky's profile only for its `!no-unauthenticated` self-label (`BskyProfileIndex`). BACKLOG already has "Suggest athletes from the user's Bluesky follows"; this change takes it, together with the profile half.

## What Changes

- **Onboarding for a new athlete with a Bluesky account.** The app has no onboarding today: every account gets an empty `app.activitytracker.actor.profile` at its first sign-in (`ProfileSetup.ensureProfile`) and lands on an empty feed. A new full-screen flow opens once over the feed when the athlete's own `app.bsky.actor.profile` exists and their app profile has no name, bio or photo. Its first screen is their profile prefilled from Bluesky's: display name, description and avatar (the same blob, already in their repo, so nothing is uploaded again), with a note that it came from Bluesky. They can change or clear every field. Nothing is written until they continue, and Skip writes nothing. After that the two profiles are independent; we never write `app.bsky.*`. An athlete with no Bluesky profile gets no onboarding.
- **Suggestions from Bluesky follows.** The client lists the athlete's own `app.bsky.graph.follow` records from their PDS (`com.atproto.repo.listRecords`), and asks the AppView which of those accounts use the app, through a new query that takes a capped batch of DIDs and returns profile views of those it serves the viewer, minus anyone they already follow here, have blocked, muted or are blocked by. The athlete follows any of them with one tap, which writes our own follow record through the outbox.
- **Where they appear.** As onboarding's second screen, when any of the athlete's Bluesky follows use the app; then on their empty feed and as a "People you follow on Bluesky" section in Search before they type, until dismissed. One dismissal hides both, for that account on that device, kept locally. "Use the app" means having an app profile the viewer is served.
- **Nothing new is stored.** The AppView keeps no copy of Bluesky follows: it answers the batch and forgets it. The client caches the list only in memory for the session.

Out of scope: merging the two follow graphs, syncing profile edits either way, cross-posting activities to Bluesky (decided in `community-lexicon-reuse`), reading Bluesky follows for anyone but the signed-in athlete.

## Design round

Yes: onboarding's two screens (the profile from Bluesky, then the people to follow), the empty-feed suggestions and the Search section, on all four clients. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `graph/bluesky-suggestions`: where the Bluesky follows come from, the batch query and its filters (blocks, mutes, already followed, served accounts), where suggestions appear and how they're dismissed.
- `profile/onboarding`: when onboarding opens, its profile screen prefilled from Bluesky, its people screen, and Skip.

### Modified Capabilities
- `graph/people-lists`: the People screen's Bluesky section.

## Impact

- **Lexicons:** a new `app.activitytracker.graph.getSuggestedFollows` (or similar) query with its Kotlin mirror and AppView route; `app.bsky.actor.profile` and `app.bsky.graph.follow` read on the client, vendored by `track-upstream-lexicons`.
- **Client:** `:core-data-profile` (read the Bluesky profile, reuse its avatar blob, list follows), a new `feature/onboarding` (api, presenter, ui) and its iOS views, `feature/feed` empty state, `feature/search` section, the shell opening onboarding, strings.
- **AppView:** the batch route with block, mute and effective-follow filters; the privacy catalogue entry (`privacy-model.md`); a rate limit.
- **BACKLOG:** remove "Suggest athletes from the user's Bluesky follows".
- **App behaviour:** new athletes with a Bluesky account start with a profile and people to follow.
