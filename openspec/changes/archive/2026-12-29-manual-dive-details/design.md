# Design

## Context

See proposal.md for why. What shapes the approach:

- `EntryEditor` already holds a manual entry's figures: limits, units, exact stored values, and a `FiguresChange` that works offline and merges two edits. Its fields are drawn by `EntryFieldsUi` and iOS `EntryFormRows`.
- `SetsEditor` and `ActivityFormSets` already do "a strip of rows, each opening a sheet" on every platform.
- `feed.activity#dive` holds every figure needed. Its descriptions assume a dive computer wrote them.
- A tank's size is stored as water volume in milliliters. US divers name tanks by cubic feet of gas at a rated pressure ("AL80"), which isn't that.
- The dive's page, card and site pages read `record.dive` and don't ask where it came from.
- Export is offered only with a track, streams or an original file, and `UddfWriter` always writes a `samples` element.

## Goals / Non-Goals

**Goals:**
- One Dive strip, shared by Add and Edit, that `complete-recorded-dives` can later offer on recordings.
- Typed dives look like imported ones wherever a dive is shown.
- Every limit catches a slip (feet typed as meters, psi as bar) without refusing a real dive.

**Non-Goals:**
- Dive planning or safety advice. The form never says whether a gas, depth or time was safe.
- Remembering the diver's usual tank or gas.
- Showing on the dive's page which figures were typed. `correct-recordings` settles that for recordings.

## Decisions

### 1. A strip, with each tank in a sheet

Chosen Dec 29, 2026 from three layouts (`.impeccable/mocks/decision/manual-dive-options.html`).

The Dive strip follows Dive site, in Add and in Edit. Closed, it reads "30.2 m · 26° · 2 tanks", or "None". Open:

1. Max depth, average depth, water temperature, visibility.
2. **More dive figures**: bottom time, water (salt or fresh), dive number.
3. **Tanks**: a line each ("AL80 · Air" over "200 → 60 bar"), then Add tank.
4. The air use line, once it can be worked out.

A tank opens the sheet the set editor uses: gas, size, start and end pressure, Remove tank, with Cancel and Done.

Alternatives: everything in the strip (a block of four fields per tank), and depth in the top card (the diver's main figures would sit apart from the rest of the dive).

### 2. A dive's temperature is its water temperature

One field, one value. For a dive the form's temperature field moves into the Dive strip as Water temp and is stored as `dive.minTemperature`, which the card, page and exports already prefer to `avgTemperature`. Because it is the same field, a temperature typed before the sport was picked is still there.

An older typed dive holds `avgTemperature`. Water temp shows it, and changing it stores `minTemperature` and clears the old one. Until then nothing is rewritten.

For a dive, distance and elevation gain are left out of the figures while empty, as in the chosen mockup. One that holds a value stays, so nothing typed disappears.

### 3. Gases come from the tanks

There is no separate field for gases. Saving writes `dive.gases` as the distinct gases of the tanks in their order, only when the tanks changed. A dive with no tank pressures can still say its gas: a tank needs nothing but a gas.

A gas is Air, EAN32, EAN36 or another mix, typed as whole percents of oxygen and helium. A new tank starts on Air with no size.

### 4. Tank sizes

The sheet offers common tanks by name, each standing for its water volume: AL80 (11.1 L), AL63 (9.0 L), AL40 (5.7 L), HP100 (12.9 L), and 10, 12 and 15 L. The volumes are checked against manufacturers' tables when they are entered.

**Other** takes liters in metric. In imperial it takes cubic feet and the rated pressure in psi, and works out the water volume. The rated pressure isn't stored, so such a tank reads back in liters.

A stored size that matches no named tank is its own choice in the list, so opening the sheet never changes it.

Alternative: store the tank's name. That needs a lexicon field for something only a form uses.

### 5. Air use

RMV, in liters per minute at the surface:

`sum of (size × (start − end)) ÷ (dive time in minutes × (average depth in meters ÷ 10 + 1))`

- It needs an average depth, a duration, and a size and both pressures on **every** tank. With one tank incomplete the sum would read low, so nothing is shown.
- The form says "Air use about 16.6 L/min, worked out from your tanks, average depth and time". Imperial shows cubic feet per minute.
- It is saved as `dive.rmv` and shown on the page as an imported dive's is.
- It is worked out again when a figure it comes from changes, the duration in Figures included, and removed when it no longer can be. When none changed, the stored one stays, since an invite's copy may hold a dive computer's own.
- Water density, altitude and gas compressibility are ignored. They are worth a few percent, which "about" covers.

SAC by pressure isn't worked out: it means nothing across two tank sizes, and the page prefers RMV.

### 6. Limits

| Figure | Accepted |
|---|---|
| Max and average depth | over 0 to 400 m, average not above max |
| Water temperature | −5 to 45 °C |
| Visibility | 0 to 150 m |
| Bottom time | whole minutes, 1 to the dive's duration |
| Dive number | 1 to 100,000 |
| Tank size | 0.5 to 50 L |
| Start pressure | over 0 to 400 bar |
| End pressure | 0 to the start pressure |
| Gas | oxygen 1 to 100%, the two together at most 100% |
| Tanks | 8, the lexicon's limit |

A visibility of 0 is a real answer and is stored. A stored value outside a limit stays until it is changed, as other figures do.

### 7. Where the strip is offered

- In Add: when the sport is a dive.
- In Edit: on a manual entry that is a dive, or that holds dive figures. The second keeps them reachable, and clearable, after the sport was changed, as Sets does.
- Freediving (apnea, apnea hunt, pool apnea) leaves out tanks and bottom time unless the dive holds some.

### 8. Saving

`EntryEditor` stays as it is but for the temperature. A `DiveEditor` beside it holds the dive's fields and tanks. A new entry puts them on `ActivityDraft.dive`. An edit adds a `DiveChange` to `FiguresChange`, one part per figure and one for the whole list of tanks, so offline edits merge as they do for the rest.

The dive site is saved by another path (`ActivityManager.edit`), which copies the stored dive and changes the site. Both must keep what the other wrote, in either order.

### 9. Privacy

Decided with the user: the typed summary is core, as visible as the activity, like an imported dive's. Nothing typed is in the Dive data category, so the form doesn't offer it. No lexicon or AppView rule changes.

A typed dive has no position, so it makes no visit and doesn't count in a dive site's conditions.

### 10. Exports

A dive with a typed summary and no samples offers UDDF and FIT. TCX is left out: it can't say anything about a dive but its duration. The UDDF has no waypoints and the FIT no records.

The data export rebuilds a FIT for whatever offers one, so typed dives appear there too.

### 11. The lexicon's words

No field changes. The descriptions of `dive`, `dive.tanks`, `dive.diveNumber` and `dive.rmv` say a computer or transmitter wrote them, which is no longer true, so they are reworded.

## Risks / Trade-offs

- **Logbook software may refuse a UDDF dive with no samples** → checked against the UDDF schema and by importing one into Subsurface before the format is offered. If it is refused, a task says to stop and ask rather than invent a depth line.
- **Named tanks vary a little by maker** → the volume is shown beside the name, and Other takes an exact one.
- **Fields leave the top card when a dive is picked** → only empty ones, and the temperature is still there, in the strip.
- **A typed RMV can't be told from a dive computer's** → accepted for typed dives, where every figure is typed. `complete-recorded-dives` has to settle it for recordings.

## Migration Plan

No migration or rewrite. Only descriptions change in the lexicon, so the AppView and clients can ship in any order.
