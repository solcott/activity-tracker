## 1. Lexicons

- [x] 1.1 Add optional `statsHidden: boolean` and `statsHiddenClubs` (club DIDs, max 500) to `actor/clubPrefs.json` and its Kotlin record. Update the record's description: the AppView uses it for club feeds and club stats (`lexicon-change` skill).
- [x] 1.2 Add `#total` and `#entry` to `club/defs.json`, and `club/getClubStats.json` and `club/getClubLeaderboard.json` with their `GetClubStats` and `GetClubLeaderboard` descriptors beside `GetClubFeed`. The period tokens match `getSegmentLeaderboard`'s.
- [x] 1.3 Add `ClubStatSport` beside `SegmentSport` in `core/lexicon`: every sport and sub-sport to one club sport (D2), each sport's speed cap, and the figures each offers. Add a table test covering every `Sport` constant.
- [x] 1.4 Run the `lexicon-auditor` agent over the changes.

## 2. AppView

- [x] 2.1 Add a migration (the next free number after the latest): `athlete_day_totals` and `athlete_month_totals` (did, sport, day or month, distance, moving_time, elevation_gain, count, keyed on all but the figures), `club_prefs.stats_hidden` (default false) and `club_pref_stats_hidden` (did, club_did).
- [x] 2.2 Index `statsHidden` and `statsHiddenClubs` from `self` only, replaced whole on each write and deleted with the record, beside the feed choices.
- [x] 2.3 Add a totals recompute. For an athlete's touched days and months, rebuild both tables from `activities` under the counting rule (D1). Call it from every activity upsert, delete and visibility move, and from takedown label changes, batching the days touched per transaction.
- [x] 2.4 Add a resumable backfill job that fills both tables for every athlete once, so a restart resumes where it left off.
- [x] 2.5 Add `clubStats` and `clubLeaderboard` in `Views`:
  - confirmed, listed, non-app members joined to the totals
  - periods by local date against the current UTC date, weeks from Monday
  - the sports with activity in the period, busiest first, and the default sport
  - ranks with blocks either way and `!hide` left out before ranking, stable ties, keyset paging
  - the viewer's own entry, or not listed
- [x] 2.6 Route `club.getClubStats` and `club.getClubLeaderboard` through the same admission check as `getClubFeed` (D6).
- [x] 2.7 Add tests:
  - each tier, Only me excluded, `clubsHidden` still counting
  - recordings counting once, the speed cap, takedown
  - narrowing to Only me, a sport change, delete, replayed ops leaving totals unchanged
  - local-date weeks
  - join and leave, both opt-outs, blocks and ranks, paging without repeats
  - the own entry, refusal, backfill

## 3. Client data

- [x] 3.1 `ClubStatsRepository.clubStats(club, sport, period)` (a repository of its own beside `ClubRepository`) returning `Flow<Outcome<ClubStats>>`, and `clubLeaderboardPage(club, sport, period, rankBy, cursor)` returning `Outcome<Page<ClubLeaderEntry, ClubOwnPlace?>>`, modelled on the segment board's page.
- [x] 3.2 `ClubPrefsRepository`: load the stats choices, `setStatsHidden` and `setClubStatsHidden`, each writing the record whole with the feed choices kept.
- [x] 3.3 Tests for both repositories and the record round trip.

## 4. Club page Stats view

- [x] 4.1 `ClubState`: `ClubTab.Stats`, offered with Feed. Board choices (sport, period, rank by) as `BoardChoice`s, the stats as a `ContentState` and the board as a `PagedState` (`rememberRetainedPaging`, keeping items through a choice change), the own place, and List me. A `ClubStatsTexts` object in `-api` holds:
  - the period span
  - the figures per sport
  - the empty and never lines
  - the footer, member and non-member
  - the own-place lines
- [x] 4.2 Compose `ClubUi`:
  - the control as Feed | Stats | About, the folded header on Stats
  - the chip row of `BoardChoiceChip`s, and the totals card of three `AppStat`s with its span and its activities and members line
  - the Leaderboard heading and card of `RankRow`s, with podium accents and the own row marked
  - the pinned own place, the footer
  - the empty and never states; wide windows keep the side pane
- [x] 4.3 iOS `ClubPage.swift`: the same, from `RankBoards.swift` (`BoardMenu` in a `FlowRow`, `RankRow`, `YourPlace`), `StatBlock` and `PagedList`. Its strings are generated from `strings.xml`.
- [x] 4.4 Member menu: "List me in this club's stats" on both platforms, saved at once and reverting with what failed.
- [x] 4.5 Samples (loaded, other sport, empty week, never, not listed, non-member, loading, failed, refreshing, page kinds), presenter and UI tests, `ContentLoadingConformanceTest`, screenshots and the iOS snapshot suite.

## 5. Settings → Clubs

- [x] 5.1 `ClubsSettingsState` and presenter:
  - the stats default as a second summary strip
  - each club as a strip holding Feed and Stats switches, summarised by both
  - Stats dimmed with "Off for every club" while the default is off
  - each saved at once, reverting with what failed
- [x] 5.2 Compose `ClubsSettingsUi` and iOS `ClubsSettingsView` for the new strips.
- [x] 5.3 Samples, presenter tests, screenshots and snapshots.

## 6. Finish

- [x] 6.1 Impeccable pass over the Stats view and Settings → Clubs against the club surface brief and D9. Record the Stats view's totals card and board in DESIGN.md (under "A page's views" and Stat Block).
- [x] 6.2 CLAUDE.md's data-flow paragraph says the AppView serves club totals and ranks, built from Public, Followers and Mutuals activities, to a club's stats readers, and nothing else of those activities. It also lists the stats choices among what it stores.
- [x] 6.3 `./gradlew format` and `./gradlew check`.
