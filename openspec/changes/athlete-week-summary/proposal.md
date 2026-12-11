# Proposal

## Why

The app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) puts the athlete's week at the top of the feed on every platform, in the iOS tab bar's accessory and, on the web, in the sky's ranges (`web-live-ranges`) and the feed's side column (`feed-side-column`). Each of those needs the same figures: this week's and last week's time, distance and activity count, per day. Today only goals work out a week, inside `GoalsPresenter`, and only for an athlete with goals. One source, read from the device, keeps the figures identical everywhere and lets the week show for every athlete.

## What Changes

- **One week summary for the signed-in athlete**: this week's and last week's days, each with its time, distance and activity count, plus each week's totals, read from the athlete's own activities on the device (Room), so it shows offline and updates as soon as an activity is saved.
- **The week starts where the athlete's week starts**: the locale's first day of the week, in the device's time zone, the same rule goals' This week uses (goals move onto the shared summary).
- **Combined activities count once**, and an activity's time is its moving time where it has one.
- **Private to the athlete**: the summary is built only from their own records and is never sent to the AppView or shown to anyone else; it adds nothing to any query.
- **The shell's presenter exposes it** (the session's host), so the feed, the iOS accessory, the desktop and tablet layouts and the web all read one flow.

## Capabilities

### New Capabilities
- `goals/athlete-week`: the signed-in athlete's this-week and last-week figures, per day and in total.

### Modified Capabilities
- `goals/goals-page`: This week reads the shared summary.

## Impact

- **Data:** a `WeekSummary` flow in `:core-data-activity` (or `:core-data-goals`, decided in design), from the activity DAO; no lexicon, AppView or migration change.
- **Presenter:** the session host's state gains the week; `GoalsPresenter` reads it instead of its own sums.
- **Model:** `WeekSummary` and `WeekDay` in `:core-model`, Swift-exported for the iOS shell.
- **No design round:** it has no UI of its own.
- **Order:** first of the app-shell changes; `app-shell-foundation`, the three platform shells, `feed-side-column` and `web-live-ranges` read it.
- **Open questions:**
  1. Does a day's bar height use time for everyone, or the athlete's goal metric when they have one (shared with `web-live-ranges`' question 1)?
  2. Should the summary include last week at all on phones, where only this week is drawn?
