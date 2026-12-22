# Proposal

## Why

The guidelines say to reuse an existing lexicon where one fits, extend it where it nearly fits, and define a new one only when neither works, so that data written by one app is readable by others. We already reuse Lexicon Community's calendar events and RSVPs for club events, for-my.space's activity and the Atmosphere Groups spec. But several of our own lexicons overlap community ones that exist now or are proposed, and each overlap was decided before those community lexicons existed or without a written reason. `track-upstream-lexicons` brings Lexicon Community up to `b756f8f4` and reports its new lexicons and open pull requests weekly; this change decides, lexicon by lexicon, what to do with them.

## What Changes

A review, then the adoptions it settles. Each candidate ends as **adopt** (write or read the community lexicon), **extend** (keep ours, embed or reference theirs), or **keep ours** (with the reason written into our lexicon's description):

- **Places and pins.** `community.lexicon.location.place` and `location.pin` against our `feed.site`, `feed.diveSite` and their coordinates (integers in 1e-7 degrees, where `location.geo` uses decimal strings). Extend: `feed.site` keeps its integer centre and gains an optional community `location.geo` (decimal strings) written by the app and the importer, so other apps can read where a site is. Club events are already `calendar.event`s with a geo meeting point; the club page also shows an address or place another calendar app set on the event.
- **Calendar permission set.** `community.lexicon.calendar.authFull` against the club-events `space:` grants, once `oauth-permission-sets` lands: adopt it if it covers what club events write.
- **Links.** `community.lexicon.meta.links`: our profiles and clubs carry no links today, so it is recorded as "revisit when we add links".
- **AI preference: adopted.** `community.lexicon.preference.ai` lets an account declare, publicly, whether AI may use its public data for training, inference (retrieval into a model's context), synthetic content and embeddings. It is a declaration for AI services that choose to read it, not enforcement. We adopt it, scoped to the app's own data:
  - **A settings page, "AI use".** Three described choices (Allow, Don't allow, No preference) set all four uses at once; an Advanced strip sets the four separately. "No preference" is a state of its own, distinct from allow and deny.
  - **Our collections only.** The setting writes collection-scoped records (`collectionScope`) for the app's collections, one per public collection athletes write (activities, posts, comments, segments, trail and site reports, routes, gear, goals), never the account-wide `self` record: the account is shared with Bluesky and other apps, and a fitness app changing its global default would surprise people. An existing `self` record is shown read-only ("Set for your whole account by another app"), and a collection record the athlete didn't make here is read and shown, not overwritten without the athlete changing the setting.
  - **Written like any record.** Through the outbox, public like every repo record (the lexicon intends that), deleted when the athlete sets "No preference".
  - **Honoured by us.** The AppView indexes the records and exposes the effective preference per athlete and collection, so any future AI feature (semantic search, summaries) must skip athletes who denied that use. The enforcement rule (`atproto-guidelines-enforcement`) names this. Today the app has no AI features, so nothing else changes.
- **Likes.** `community.lexicon.interaction.like` against our `feed.like`: likely keep ours (likes can live in tier spaces and carry our subject kinds), with the reason written.
- **Every record type we define gets its decision written.** Today only `club.eventDetails` and `club.rsvpDetails` say why they exist (they extend the calendar lexicons), and `graph.block` and `club.profile` say so in part. Every other record in `app.activitytracker` gets the same treatment, with its reason in its lexicon's description. The likely outcomes, to confirm in design:
  - `feed.activity`: keep ours, and keep the opt-in `space.for-my.activity` copy for other apps (`feed/formy-mirror`). The shared lexicon has no tiers, detail categories or streams, and Lexicon Garden lists no other shared activity lexicon; the other fitness lexicons there (`fit.jogga`, `social.pace`, `world.treeline`, `app.attrails`, `app.fitsky`) are each one app's own.
  - `actor.profile`: keep ours. It holds the athlete's sports and other athletic details, while name, bio and avatar start from `app.bsky.actor.profile` (`bluesky-graph-and-profile-reuse`).
  - `graph.follow`: keep ours. Follows need approval for private athletes (`graph.followApproval`), and a Bluesky follow doesn't mean following someone's training.
  - `feed.post`, `feed.comment`, `feed.repost`, `feed.like`: keep ours. Comments and likes on non-public activities live in tier spaces, which `app.bsky.feed.*` records can't. Write this, and point to the cross-posting question below.
  - `actor.vouch`: keep ours. A vouch is scoped (kinds, region, delegation) and only between organizations, which `app.bsky.graph.verification` can't say; the description writes the difference.
  - Gear, goals, segments, paths, sites, routes, reports and votes, club records, and the settings records in the athlete's space: keep ours, with a one-line reason each. Note `world.treeline.gear.item` and `world.treeline.segment.record` as single-app lexicons we chose not to follow.
- **Cross-posting to Bluesky is decided, not left open.** The guidelines suggest bringing the conversation to your content by publishing it as a post. Decided: athletes will be able to share a Public activity as an `app.bsky.feed.post` with its link card (`shareable-link-previews`). It is recorded here and built as its own change.
- **Proposed lexicons.** Open pull requests (`rating.*`, `interaction.reaction`, `story`) are recorded as "revisit when merged", since the weekly watch will report them; `rating.*` is the candidate for trail ratings.

Each adoption carries its lexicon change through every layer, as `lexicon-change` requires, with reads of the community record from other apps' repos where it applies.

Out of scope: replacing our follow, comment, post, repost or profile records with Bluesky's (a separate product choice from the audit); proposing our own lexicons to Lexicon Community (after the namespace decision); vendoring and bumping (that's `track-upstream-lexicons`).

## Design round

Yes for the AI use page (the three choices, the Advanced uses, the read-only account-wide state) and the place another app set on a club event. Run the Impeccable round for those when design and specs are written.

## Capabilities

### New Capabilities
- `profile/ai-preference`: the setting, which records it writes and never writes, how another app's records are shown, and how the AppView exposes the effective preference to any AI feature.
- `dev/lexicon-reuse`: the decision recorded for each overlapping community lexicon (adopt, extend, keep ours, revisit) and where its reason lives.

### Modified Capabilities
- `sites/site-records`: sites carry community location data.
- `clubs/club-events`: events read a community place.
- `ui/privacy-page`: the privacy text says how the AI preference is kept and honoured.

## Impact

- **Lexicons:** new vendored community lexicons (through `track-upstream-lexicons`' bump), changes to `feed.site`, `feed.diveSite` and others per decision, descriptions giving reasons for each "keep ours".
- **Kotlin, AppView, clients:** per adoption, through `lexicon-change`.
- **Depends on:** `track-upstream-lexicons` (bump and watch); `oauth-permission-sets` for `calendar.authFull`.
- **AppView:** an index of AI preference records for athletes it serves, and the privacy catalogue entry.
- **App behaviour:** data readable by other apps where adopted; a new AI preference setting in Privacy.
