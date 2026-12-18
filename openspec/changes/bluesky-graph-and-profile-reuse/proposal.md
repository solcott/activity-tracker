# Proposal

## Why

The guidelines encourage apps to build on what an account already has on the network rather than make people start over. An athlete who signs in with a Bluesky account already has a name, an avatar, a bio and a list of people they follow, all public records in their own repo. Today they start with an empty profile and an empty network: our profile (`app.activitytracker.actor.profile`) and follows (`app.activitytracker.graph.follow`) are separate, and the AppView reads Bluesky's profile only for its `!no-unauthenticated` self-label (`BskyProfileIndex`). BACKLOG already has "Suggest athletes from the user's Bluesky follows"; this change takes it, together with the profile half.

## What Changes

- **Profile starts from Bluesky's.** When an athlete has no `app.activitytracker.actor.profile` yet, the profile editor opens prefilled from their own `app.bsky.actor.profile`: display name, description and avatar (the same blob, already in their repo, so nothing is re-uploaded). Nothing is written until they save, and they can change or clear every field. After that the two profiles are independent; we never write `app.bsky.*`.
- **Suggestions from Bluesky follows.** The client lists the athlete's own `app.bsky.graph.follow` records from their PDS (`com.atproto.repo.listRecords`), and asks the AppView which of those accounts use the app, through a new query that takes a capped batch of DIDs and returns profile views of those it serves the viewer, minus anyone they already follow here, have blocked, muted or are blocked by. The athlete follows any of them with one tap, which writes our own follow record through the outbox.
- **Where they appear.** On the empty feed of a new athlete, and as a "People you follow on Bluesky" section in People (search and suggestions), until dismissed.
- **Nothing new is stored.** The AppView keeps no copy of Bluesky follows: it answers the batch and forgets it. The client caches the list only in memory for the session.

Out of scope: merging the two follow graphs, syncing profile edits either way, cross-posting activities to Bluesky (a separate product choice from the audit), reading Bluesky follows for anyone but the signed-in athlete.

## Design round

Yes: the prefilled profile editor's "from your Bluesky profile" note, the empty-feed suggestions and the People section, on all four clients. Run the Impeccable round when design and specs are written.

## Capabilities

### New Capabilities
- `graph/bluesky-suggestions`: where the Bluesky follows come from, the batch query and its filters (blocks, mutes, already followed, served accounts), where suggestions appear and how they're dismissed.

### Modified Capabilities
- `profile/profile-page`: editing a profile that doesn't exist yet starts from the athlete's Bluesky profile.
- `graph/people-lists`: the People screen's Bluesky section.

## Impact

- **Lexicons:** a new `app.activitytracker.graph.getSuggestedFollows` (or similar) query with its Kotlin mirror and AppView route; `app.bsky.actor.profile` and `app.bsky.graph.follow` read on the client, vendored by `track-upstream-lexicons`.
- **Client:** `:core-data-profile` (prefill, list follows), `feature/profile` editor, `feature/feed` empty state, `feature/search` People section, iOS screens, strings.
- **AppView:** the batch route with block, mute and effective-follow filters; the privacy catalogue entry (`privacy-model.md`); a rate limit.
- **BACKLOG:** remove "Suggest athletes from the user's Bluesky follows".
- **App behaviour:** new athletes start with a profile and people to follow.
