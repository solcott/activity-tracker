# Lexicons

The schema source of truth: `app/activitytracker` is ours, and `com`, `app/bsky`, `org`, `community` and `space` are upstream lexicons
vendored verbatim and pinned in `upstream.json` (the `upstream-lexicon-bump` skill).

## Reuse decisions (dev/lexicon-reuse)

The guidelines ask apps to reuse an existing lexicon where one fits, extend it where it nearly fits, and define their own only when
neither works. Every record lexicon under `app/activitytracker` ends its description with a `Reuse:` note giving its outcome, the
lexicon it was weighed against and why; `LexiconReuseTest` (`:core-lexicon`) fails for one without it. This table lists the decisions.

| Records | Outcome | Weighed against | Reason |
|---|---|---|---|
| `feed.activity`, `activityDetails`, `activityStreams`, `activityZones`, `activityTrack`, `activitySource`, `activityDevices` | keep ours | `space.for-my.activity` (mirrored for other apps, feed/formy-mirror) | visibility tiers, detail categories and streams |
| `actor.profile`, `actor.privateDetails` | keep ours | `app.bsky.actor.profile` | athletic details; name, bio and photo start from Bluesky's |
| `graph.follow`, `followApproval`, `followDecline` | keep ours | `app.bsky.graph.follow` | approval; a Bluesky follow isn't following training |
| `graph.block`, `graph.mute` | keep ours | `app.bsky.graph.block` | held in the interactions space; Bluesky's blocks are honoured besides |
| `feed.post`, `comment`, `repost`, `commentHide` | keep ours | `app.bsky.feed.*` | non-public ones live in tier spaces |
| `feed.like` | keep ours | `community.lexicon.interaction.like`, `app.bsky.feed.like` | non-public ones live in tier spaces |
| `feed.site` | extend | `community.lexicon.location.geo`, `location.place` | the integer centre for matching, `location` (a community geo) for other apps |
| `feed.diveSite` | keep (legacy) | — | superseded by `feed.site` |
| `actor.vouch` | keep ours | `app.bsky.graph.verification` | scoped (kinds, region, delegation) and only between organizations |
| `actor.organization` | keep ours | `app.bsky.graph.verification` | says what kind an account is, not who it is |
| `club.eventDetails`, `club.rsvpDetails` | extend | `community.lexicon.calendar.event`, `calendar.rsvp` | events and RSVPs are the community calendar's |
| `club.profile` | extend | `org.atgrp.about` | name, description and avatar are the group's |
| `club.thread` | keep ours | `app.bsky.feed.post` | lives in the club's space |
| `club.goal`, `pin`, `stewardshipApplication`, `trailUpdate` | keep ours | none shared | live in the club's space |
| `gear.*` | keep ours | `world.treeline.gear.item` (one app's) | no shared gear lexicon |
| `feed.segment`, `segmentTrack`, `path` | keep ours | `world.treeline.segment.record` (one app's) | no shared segment lexicon |
| `feed.trailReport`, `siteReport` | keep ours | `community.lexicon.rating.*` (proposed) | revisit when it's merged |
| `goal.goal`, `feed.route`, names and votes, trail detail suggestions and votes, activity invites | keep ours | none shared | — |
| settings records in the athlete's space (`actor.*Prefs`, `activityDefaults`, `leaderboardBrackets`, `privacyZones`, `routeTrim`, `feed.raceResultsOptIn`, `feed.segmentStar`, `goal.pauseNote`) | keep ours | none shared | live only in the athlete's space |
| AI use (profile/ai-preference) | adopt | `community.lexicon.preference.ai` | written per collection, never the account-wide `self` |

Not followed: the other fitness lexicons on Lexicon Garden (`fit.jogga`, `social.pace`, `world.treeline`, `app.attrails`,
`app.fitsky`) are each one app's own, and following one app's lexicon is not reuse.

### To revisit

- `community.lexicon.rating.*` (open pull request): the candidate for trail ratings, once merged.
- `community.lexicon.interaction.reaction` and `community.lexicon.story` (open pull requests): once merged.
- `community.lexicon.meta.links`: when profiles or clubs carry links.
- `community.lexicon.calendar.authFull`: if the club-events grants move to a permission set.
- Sharing a Public activity to Bluesky as an `app.bsky.feed.post` with its link card: decided, built as its own change
  (`share-activity-to-bluesky`).

The weekly upstream watch (`./gradlew checkUpstream`) reports new community lexicons and changes to the ones vendored here.
