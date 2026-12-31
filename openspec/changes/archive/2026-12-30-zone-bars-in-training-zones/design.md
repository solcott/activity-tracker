# Design

## Context

Training zones folds each set to a strip: its name over its thresholds ("170 bpm · 250 W"). The colours show only once a set is open, as an 8dp bar over a list. Both platforms draw this from `ZoneSummary`, `TrainingZonesTexts` and `ZoneTexts`.

On Dec 30, 2026 the user chose B, the colour blocks, over slim bars (A) and rising steps (C), and asked for the whole range in each block ("Ex: 109-135"), not only where it starts. Sketches: `.impeccable/mocks/decision/zones-options.html` and `zones-ranges.html`.

## Goals / Non-Goals

**Goals:**
- "What is my zone 4?" is answered without a tap.
- The page about zones shows their colours.

**Non-Goals:**
- More than one kind in a closed set.
- Changing the open set, the forms or how zones are worked out.

## Decisions

### D1. The band
Equal blocks, 68dp tall, 2dp apart, square corners, edge to edge on a phone and as wide as the group from 600dp. The number is 22sp bold at the top, the range 14sp semibold at the foot, with tabular figures and 6dp inside. Five zones on one row on a phone take 13sp for paces. Equal widths, not the zone's share: a narrow zone still needs room for its range.

### D2. Rows
Shared code chooses the rows from the band's width, the widest range and the text scale: as few rows as hold every range on one line, the longer row first (4 over 3, 3 over 2). The UI measures the text and passes the width. From 600dp seven zones fit on one row at the usual text size.

### D3. Words
Heart rate and power reuse the bounds the open list shows ("0–116", "117–142", "180+") without the unit, which the line above already has. Pace shows "5:48+", "5:48–5:08" and "<4:27", repeating each boundary as the open list does: the open list's "Slower than" and "or faster" don't fit a block.

### D4. Text on the colours
Ink `#1C1C1C` on every tone in both themes, apart from purple in light, which takes white. The lowest are ink on dark's purple and white on light's purple, both 4.8:1, and ink on light's red, 4.9:1. No outline is needed, since the numbers carry the zone.

### D5. Closed only
An open set lists every kind with its bar and rows, so the band would say the same twice. It folds away with the strip's own motion.

### D6. Which kind
Pace for run and swim, power for ride and row, else heart rate. When that kind has no zones: heart rate, then power, then pace, whichever the set offers. The rule is a getter on `ZoneSummary`, asked by both UIs.

## Risks / Trade-offs

- [Several sports make a very colourful page] → the sets keep their names and space between bands, and nothing else on the page has colour.
- [Zones known only by colour] → each block has its number and range.
- [A long pace, such as "10:49–10:21"] → takes two rows by the same rule.

## Open Questions

None.
