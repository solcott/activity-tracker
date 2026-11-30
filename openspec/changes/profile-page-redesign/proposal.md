# Proposal

## Why

The profile page was a flat stack. The display name showed only in the bar, the handle sat beside the avatar, the details ran together on one line, and the counts were small link text. Some fields never showed at all: sports, when the athlete joined, training thresholds, whether they follow you, and whether they approve followers. On your own profile, nothing said which details other people can see.

## What Changes

- **Identity header.** The display name over the handle beside an 80dp avatar, with "Follows you" and "Approves followers" badges, then the bio and the sports the athlete lists as chips.
- **Counts.** Activities, Followers and Following as figures over labels in three columns; Followers and Following open their lists.
- **About card.** One row per detail the viewer received: location, age, gender, height, weight, training (default FTP and heart rate thresholds) and when they joined.
- **Audience marks for the owner only.** On your own profile, a non-public detail shows who may see it (Followers, Mutuals, Only me), read from your own tier spaces. Other viewers never see marks, and still receive only the details their tier admits.
- **Wide layout.** From 840dp (840pt on iOS at a regular width) the header sits in a 400dp pane beside the Activities and Posts list.
- **Sports and member since.** `actor.defs#profileView` gains `sports` and `createdAt`, served from the public profile record. Edit profile picks sports from the same sheet the gear form uses.

## Capabilities

### New Capabilities
- `profile/profile-page`: the profile page's header, About card, audience marks and wide layout.

### Modified Capabilities
- `profile/private-details`: unchanged storage; the owner's view now marks each detail's audience.

## Impact

Lexicon (`profileView.sports`, `createdAt`), `core/lexicon` `ProfileView`, an AppView migration (`V84`: `actors.sports`, `actors.profile_created_at`), the indexer and `getProfile`, `OwnProfile`/`ProfileEdit` sports, the profile and edit profile contracts, presenters and both UIs, strings, samples, Android screenshots and iOS snapshots. Profiles indexed before V84 show no sports or join date until their record is rewritten or the account is reindexed from the admin site.
