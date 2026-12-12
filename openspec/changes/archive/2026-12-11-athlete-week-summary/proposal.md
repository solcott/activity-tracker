# Proposal

## Why

The app shells' redesign (`.impeccable/surfaces/app-shells-dusk-dock.md`) puts the athlete's week at the top of the feed on every platform, in the iOS tab bar's accessory and, on the web, in the sky's ranges (`web-live-ranges`) and the feed's side column (`feed-side-column`). Each of those needs the same figures: this week's and last week's time, distance and activity count, per day. Today nothing works out an athlete's week as a whole: goals' This week is the AppView's progress on each weekly goal, counted by that goal's own rules, and shows only for an athlete with one. One shared summary keeps the figures identical everywhere and lets the week show for every athlete.

## What Changes

- **One week summary for the signed-in athlete**: this week's and last week's days, each with its time, distance and activity count, plus each week's totals. It is read from the athlete's own activities as the AppView serves them, with the saves still waiting in the outbox counted in, so it updates as soon as an activity is saved; the last summary is kept on the device, so it shows offline.
- **The week starts on Monday**, in the device's time zone: the rule goals' weekly periods already use (`goalPeriodStart`), so the shell's week and the Goals page's This week always cover the same days.
- **Combined activities count once**, and an activity's time is its moving time where it has one.
- **Private to the athlete**: the summary is built only from their own records and is never sent to the AppView or shown to anyone else; it adds nothing to any query.
- **The shell's presenter exposes it** (the session's host), so the feed, the iOS accessory, the desktop and tablet layouts and the web all read one flow.

## Capabilities

### New Capabilities
- `goals/athlete-week`: the signed-in athlete's this-week and last-week figures, per day and in total.

### Modified Capabilities
- None. The Goals page keeps its This week: a goal's progress counts only what its rules admit (a sport, a kind), so it is not the same figure as the week's whole training.

## Impact

- **Data:** an `AthleteWeek` source in `:core-data-activity`, over `ActivityViews.ownViewsStartedBetween` and the outbox, with the last summary kept in Room's key-value table; no lexicon, AppView or migration change.
- **Presenter:** the session host exposes the week (for the iOS shell), and Compose presenters inject the same source. `GoalsPresenter` is unchanged.
- **Model:** `WeekSummary` and `WeekDay` in `:core-model`, Swift-exported for the iOS shell.
- **No design round:** it has no UI of its own.
- **Order:** first of the app-shell changes; `app-shell-foundation`, the three platform shells, `feed-side-column` and `web-live-ranges` read it. It touches no goals code, so it doesn't wait for `club-goals`.
- **Settled in design:** the summary carries time, distance and count, so which one a day's bar is drawn from is the shells' choice (`app-shell-foundation`'s round); and it always carries last week, which costs nothing extra to read.
