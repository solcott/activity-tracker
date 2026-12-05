# Proposal

## Why

Atmosphere Groups keep every club's `members` space members-only: `member` always reads and writes it, and the group host refuses any policy that turns on `publicRead` (`MembersSpaceFixed`, group-host 0.10.0). The "Who can see members: Anyone" choice was built on that flag, so it could never be saved, and it has been removed. A public club still has good reasons to show who's in it (a running group, a trail organization), and the club feed and stats were opened to non-members through the same switch. A public member list now has to be something the AppView serves on consent, since it already holds the roster: the club's owners choose to show members, and each member chooses to be shown.

## What Changes

- An owner of a Public or Unlisted club can turn on "Show members to anyone" (Create club and Manage club). It is saved as `membersShown` in the club's profile, in the club space, which anyone may read for a public club.
- Each member decides for themselves whether non-members see them in a club that shows members, saved in their private `actor.clubPrefs` (`listedClubs`) in their `self` space. No record or no entry means not listed. Joining such a club asks once; Settings → Clubs and the Member menu change it later.
- The AppView serves a non-member of a club that shows members its member count and the members who chose to be listed, never anyone else. Members still see every confirmed member.
- A signed-in non-member of a club that shows members can read its feed, holding only listed members' activities they could already see. Stats stay members-only.
- **BREAKING (AppView)**: the club's `members` policy no longer decides who reads members, feed or stats; `clubs.members_public` and its indexing are removed. No club could set it, so no club's audience changes.
- `clubView.memberListVisibility` is `anyone` exactly when the club shows members, as today's clients read it.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `clubs/club-records`: the club profile gains `membersShown`.
- `clubs/club-membership`: who sees a club's members becomes members, plus non-members seeing listed members of a club that shows members; a member's listing choice.
- `clubs/club-feed`: who may read a club feed, what a non-member's feed holds, the non-member club page, and the listing choice in Settings → Clubs and the Member menu.
- `clubs/club-stats`: club stats are served to confirmed members only.
- `clubs/club-page`: Create club and Manage club offer "Show members to anyone" for Public and Unlisted clubs.

## Impact

- Lexicons: `app.activitytracker.club.profile` (`membersShown`), `app.activitytracker.actor.clubPrefs` (`listedClubs`), descriptions of `club.getMembers`, `club.getClubFeed`, `club.getClubStats` and `clubView.memberListVisibility`; `core/lexicon` mirrors.
- AppView: `ClubViews` (`readsMembers` split into member and listed-member reads; getMembers, getClubFeed, getClubStats, clubView), club profile and club prefs indexing, a Flyway migration (`clubs.members_shown`, `club_prefs_listed`, drop `clubs.members_public`).
- Client: `ClubRepository` (profile write, `ClubDraft`), `ClubPrefs` repository, Create club, Manage club, join and accept flows, Settings → Clubs, Member menu, the club page's Members section for non-members; native iOS views, fixtures, screenshots and snapshots.
- Builds on the MembersSpaceFixed fix (uncommitted in this worktree), which removed the old choice; add-club-discussions should follow members-only for discussions.
