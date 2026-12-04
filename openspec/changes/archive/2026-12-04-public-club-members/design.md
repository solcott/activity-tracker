# Design

## Context

See proposal.md for why. Today the AppView decides who reads a club's members, feed and stats with one test, `readsMembers` in `api/ClubViews.kt`: `clubs.members_public` (indexed from the `members` space policy's `publicRead`, `index/ClubIndex.kt`) or a confirmed membership. `requireClubShownTo` applies it to `getMembers`, `getClubFeed` and `getClubStats`; `clubView` also uses it for `rules` (which live in the `members` space) and `memberListVisibility`. Since group-host 0.10.0 refuses `publicRead` on `members`, `members_public` is always false.

The AppView already holds every club's confirmed roster (`club_members`, read with its `app` role) and each athlete's club choices from their `self` space (`actor.clubPrefs` → `club_prefs`, `club_prefs_hidden`, `club_prefs_stats_hidden`; `index/ClubPrefsIndex.kt`). The client writes `clubPrefs` through `ClubPrefsRepository` and the club profile as the club through `ClubRepository`.

## Goals / Non-Goals

**Goals:**
- A non-member learns of a membership only when the club shows members and that member chose to be listed.
- One rule for "who is listed to this viewer" used by the member list and the feed alike, so neither can reveal what the other hides.

**Non-Goals:**
- Club rules for non-members. They stay in the `members` space and stay members-only; moving them is a separate change.
- Showing the roster to other apps. Listing is the AppView's to serve; nothing new is public in a repo.
- Signed-out viewers. `getMembers` and `getClubFeed` keep requiring auth.

## Decisions

**D1. The owner's switch is `club.profile.membersShown`.** The club space is already read by anyone for Public and Unlisted clubs and by members for Private ones, and the AppView already indexes the profile. Alternatives: a field in `org.atgrp.config` (the host's record; we don't extend another lexicon's records) or an AppView-only setting (no source of truth in the club's own data). Going Private writes the profile without it (`saveVisibility` already rewrites the profile), so a club made Public again doesn't silently reopen its list.

**D2. The member's consent is `actor.clubPrefs.listedClubs`, a list of club DIDs, in `self`.** It sits beside `hiddenClubs` and `statsHiddenClubs`, has the same 500 cap and untrusted-input handling, and keeps the choice private, which a public per-member record (considered, and declined by the user) would not. Absent means not listed, so no existing athlete is listed without acting.

**D3. Two AppView predicates replace `readsMembers`.** `isConfirmedMember(club, viewer)` admits to everything; `showsListed(row, viewer)` is `viewer != null && seesClub(row, viewer) && row.membersShown && access == FULL`. A new `listedMembers(club)` condition (confirmed member ∧ row in `club_prefs_listed` for that club) filters rows for a non-member:
- `getMembers`: members get `clubPeople`; `showsListed` viewers get `clubPeople ∧ listedMembers`; others are refused as today.
- `getClubFeed`: members as today; `showsListed` viewers get the same query with the authors narrowed to `listedMembers`, so every existing visibility rule still applies.
- `getClubStats`, `getClubLeaderboard`: confirmed members only.
- `clubView.rules`: confirmed members only. `memberListVisibility` is `anyone` when `membersShown`, so clients that read it need no new field.
- `memberCount` stays the full confirmed count for everyone who sees the club (unchanged).

**D4. Migration.** One Flyway migration adds `clubs.members_shown BOOLEAN NOT NULL DEFAULT FALSE` and `club_prefs_listed (did, club_did, PK (did, club_did))` with an index on `club_did`, and drops `clubs.members_public`; the indexer stops reading the members policy's `publicRead`. H2-portable SQL as `appview.md` requires. Profiles are re-indexed as they change; existing ones have no `membersShown`, which matches the default.

**D5. Asking once on joining.** The club page asks: when its viewer is a member, the club view's `memberListVisibility` is `anyone`, the athlete isn't listed there and this device hasn't asked about this club, it shows a one-question dialog (Show me / Not now). Every way in (joining, an approved request seen on open, an accepted invite, creating a club with members shown) lands on that page as a member, so one check covers them all; a member who joined before the owner turned the switch on is asked on their next visit, and stays unlisted until they answer. "Asked" is remembered per account and club in `key_value` (`ClubListingAsks`), not in `clubPrefs`, so declining leaves no trace in any record. The Member menu and Settings → Clubs offer the switch afterwards.

**D6. Client contracts.** `CreateClubState` and `ClubSettingsState` gain `membersShown` and an event, offered only while visibility isn't Private (a getter on the state, so Compose and SwiftUI ask the same rule). `ClubsSettingsState`'s per-club strip and `ClubState`'s Member menu gain the listing switch where the club shows members. The draft's profile carries `membersShown`, written at creation and dropped for a Private club. Settings → Clubs learns which clubs show members from a new optional `clubViewBasic.membersShown`.

## Risks / Trade-offs

- [A member's listing reveals membership to everyone signed in] → It's opt-in per club, default off, asked with plain words, and ends with membership or the owner's switch.
- [The member count reveals that unlisted members exist] → Accepted: the count is already public for every visible club; it names no one.
- [Feed narrowing and member list drift apart] → Both use `listedMembers`; a test asserts an unlisted member's Public activity is absent from a non-member's feed.
- [Older clients ignore `memberListVisibility = anyone` for non-members and show no Feed tab] → Harmless: they show less, never more.
- [A club made Private keeps stale `membersShown` if written by an older client] → `showsListed` also requires `seesClub`, so a Private club lists no one to non-members whatever its profile says.

## Migration Plan

Ship the AppView first (migration, indexing, predicates); with no `membersShown` anywhere nothing changes for anyone. Then ship clients. Rollback: clients without the switch keep working; the AppView rollback needs a down migration restoring `members_public` (always false), so dropping the column can wait one release if preferred.
