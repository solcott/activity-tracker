# Design

## Context

See proposal.md for why. What shapes the approach:

- A dive's summary (`feed.activity#dive`) is core: whoever sees the activity sees it. Depth, tank pressure, gas switches, deco and alerts over time are streams, in the Dive data category.
- `manual-dive-details` built the Dive strip, the tank sheet and `DiveChange`. `ActivityDive.with` works out gases and RMV from typed tanks. On a typed dive that is right, since the tanks are all there is. On a recorded dive it would replace what the computer said.
- `tankPressures` lists its series in the order of `dive.tanks`, so recorded tanks can't be removed or reordered.
- Most dives have a recorded gas and no tank at all, since there is no transmitter. A gas switch names its gas by oxygen and helium, not by position.
- `correct-recordings` sets the pattern: a replaced value is kept beside the new one, what was typed is named in an open list, and the page has one line that says so. `FigureCorrections` offers nothing on a dive.
- A dive site's conditions come from `SiteVisits`, which copies a dive's visibility, lowest temperature and max depth when the visit is placed. `MatchInputs` doesn't hold those three, so an edit that changes only them wouldn't reach the site.

## Goals / Non-Goals

**Goals:**
- What the computer measured can't be changed, and every setting it replaced can be put back exactly.
- A corrected gas never reads as if the deco figures were worked out for it.

**Non-Goals:**
- Working out deco, CNS, OTU or ppO₂ for a corrected gas, or saying whether a dive was safe.
- Typing gas switches or their times.
- Offering Figures on a recorded dive.
- Any change to the strip on a typed dive.

## Decisions

### 1. The strip shows only what can change

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/complete-dives-options.html`).

A recorded dive gets the Dive strip after Dive site. Closed, it reads as a typed dive's does. Open, it holds the fields below that are offered, the tanks, Add tank, the air use, and one quiet line: "Your dive computer recorded the depth, time, water temperature and water type, so those stay as they are." The line names only what was recorded.

A corrected value has "Dive computer said 14" and Restore under it.

Alternatives: every figure with the recorded ones locked (twice as tall), and a strip each for visibility, tanks and number (three more strips on every dive).

### 2. What is offered

A pure rule in `core/model`, `DiveCorrections`, asked by the form and again as the change is sent.

| Figure | Not recorded | Recorded |
|---|---|---|
| Visibility, dive number | Fill in | Correct |
| Lowest water temperature | Fill in, unless there is a temperature chart | Locked |
| Water type | Fill in | Locked |
| Tank size, tank gas | Fill in | Correct |
| Tank start and end pressure | Fill in | Locked, each alone |
| Depths, times, rates, deco, oxygen | Not offered | Locked |

- **Visibility** in a file was typed into another logbook, since no computer measures it. So it can be corrected.
- **Water type** set how the computer turned pressure into depth. A new label would contradict the depth beside it, so a recorded one stays. Filled in, it is only a label.
- **Average depth** isn't offered even when missing: it is a measurement, and the profile is where it would come from.

Limits are the strip's own, except that a pressure is checked against a recorded one beside it.

### 3. Tanks, and gases with no tank

The list shows the recorded tanks first, in their order, then a row for each recorded gas that no recorded tank holds ("EAN32", "Add its size and pressures"), then the tanks the diver added.

Opening a gas row opens the tank sheet with that gas. Done stores a tank for it, if anything was entered or the gas was changed. This is how a diver without a transmitter both corrects the gas and adds the pressures.

A recorded tank or gas has no Remove. An added tank does. The limit stays 8 tanks in all.

### 4. A recorded gas can be corrected, and the page says so

Chosen Dec 29, 2026. Leaving the computer on Air while diving nitrox is the common mistake, and the gas is what a logbook is read for.

- `dive.gases` takes the corrected gas in the recorded one's place, with doubles left out. Added tanks' gases follow at the end.
- **Switches** in the streams aren't rewritten. Where they are read (the chart's marks and the exporters), a switch to a recorded gas shows the corrected one when every tank with that recorded gas was corrected to the same mix. Otherwise it shows what the computer said, since nothing says which tank was meant.
- **Deco, CNS, OTU, N₂ and ppO₂ figures stay.** While any gas is corrected, the page adds: "Gas edited, the dive computer was set to Air. Its deco and oxygen figures are for Air." It is a sentence on the page, for every viewer, not a note in the form alone.

Alternatives: a gas only when none was recorded (the common mistake stays), and hiding the deco figures of a corrected dive (removes what was recorded). Rewriting the switch stream would need a second blob write and a copy to restore from.

A dive on exactly one recorded gas, whose recorded tanks name none, has that gas in every recorded tank: nothing else could be in them, and without it the gas would be listed as a row of its own beside the tank that holds it.

### 5. Air use

SAC is pressure alone and never depends on a tank's size, so a recorded SAC always stays.

RMV:
1. The computer's own stays while no recorded tank's size is corrected. It measured the breathing, and typed pressures are rounder.
2. Otherwise it is worked out as for a typed dive: every tank complete, and an average depth recorded.
3. A recorded RMV whose tank size was corrected is replaced by the worked-out one, or removed when that can't be worked out, and is kept for Restore.
4. Not worked out on a closed-circuit dive, where tank use isn't breathing.

A gas row with no tank details counts as an incomplete tank, so air use never reads low.

### 6. The dive number replaces the computer's

The lexicon already says "in its dive computer's count or its athlete's logbook". One number, with the computer's kept for Restore and named in the page's line. Two numbers side by side would leave every card to choose.

### 7. Where the recorded values are kept

All in the dive summary, so a save writes only the record:

- On `#dive`: `recorded`, an object with the replaced `diveNumber`, `visibility`, `gases` and `rmv`.
- On `#diveTank`: `recorded`, an object with the replaced `volume`, `volumeUsed` and `gas`.
- On both: `typedFigures`, the open list `feed.activity` has, naming fields typed by hand. On a tank, `tank` means the diver added all of it.

Each is there only while something is typed. The same edit made on a value typed earlier changes that value and leaves `recorded` alone.

These aren't in the activity's own `typedFigures`, which names the activity's fields and is split by category. The dive summary is one core object.

A corrected size drops the tank's `volumeUsed`, as the tank sheet does today, and Restore brings it back.

### 8. The page's line

The line under the stats, for everyone who sees the dive: "Dive number and visibility edited. Tank 2 added by hand." A replaced dive number and gas say what the computer had. A worked-out RMV says so there too ("RMV worked out from the tanks, average depth and time."), since its row reads only "RMV". Feed cards say nothing. An invite's copy holds no dive figures at all, so no marks.

### 9. Saving

`DiveChange` already carries one edit per figure and the whole tank list. On a recorded dive the tanks are sent as edits by tank instead: position and gas for recorded ones, and the list of added ones. As the move is sent, the stored dive is read, `DiveCorrections` is asked again, and what a computer recorded stays. So sending twice gives the same result, and a value another device added since isn't lost.

If the recorded tanks or gases themselves changed meanwhile, the tank edits are dropped and the uploads page says so. The other edits are sent.

### 10. Dive site conditions

A typed visibility or water temperature counts in a site's conditions when the dive has a recorded position there, as a file's does. Hardly any file has visibility, so without this a site has none. A typed dive has no position and still doesn't count.

`MatchInputs` gains the dive's visibility, lowest temperature and max depth, so the visit is placed again when they change. The visit keeps its tier: the narrowest of the Map and Dive data categories, as today.

### 11. Combined, import and export

- **Combined:** the strip is offered on the members. The combined dive takes its whole summary from the first-ranked member that has one, with its marks, so correcting that member changes both. Correcting a lower-ranked one changes only that member.
- **Import:** duplicates compare by start, length and depth, none of which can be typed here.
- **Export:** rebuilt UDDF and FIT files hold the corrected values, with switches read as in decision 4, and Export says so. Imported back, they read as recorded.

## Risks / Trade-offs

- **[A corrected gas beside old deco figures misleads a diver]** → the page says which gas they are for, wherever it shows them, and the app never judges a dive.
- **[A wrong visibility skews a site]** → the limits hold, one athlete's dive is one of many, and only a dive placed there by GPS counts.
- **[A switch keeps the wrong gas when only one of two tanks is corrected]** → it shows what was recorded, which is true of the computer.
- **[Another app reads the gas and not the mark]** → the field descriptions say so, and `recorded` sits beside the value.

## Migration Plan

New optional fields, one release. No backfill. The AppView places a visit again only when its dive next changes, so nothing is rebuilt.
