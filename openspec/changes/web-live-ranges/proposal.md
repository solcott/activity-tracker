# Proposal

## Why

The web's sky draws the same two mountain ranges on every page. The approved direction (`.impeccable/mocks/decision/sky.html`) meant the ranges to be the athlete's own: this week's training as the near range and last week's as the far one, so the header says something at a glance and the brand mark is earned rather than decorative.

## What Changes

- **Ranges from the athlete's weeks.** On the feed and the athlete's own profile, the near range's peaks follow this week's days (each day's time or distance, as goals' This week counts it) and the far range's follow last week's, eased as today. Days with nothing are valleys. Other pages, and athletes with no activities yet, keep the default ranges.
- **A peak says what it is.** Hovering or focusing a day's peak shows its day and figure in a small label in the sky ("Tue · 12.4 mi"); keyboard focus moves along the days. The ranges stay decorative to screen readers except through a one-line summary (open question 2).
- **The ranges grow in** once on first load, rising from the ground, and never animate after (no animation when reduced motion is on).
- Private figures never show beyond the athlete: the ranges only use the signed-in athlete's own activities, on pages only they see them on.

## Design round

This change needs a design, so it goes through an Impeccable decision round (`impeccable shape`) before its design, specs and tasks are written. Its sketches go under `.impeccable/mocks/decision/web-live-ranges-*.html`; they're working material and aren't committed.

- **Surfaces:** the sky on the feed and own profile: how days map to peaks across 1440dp and on phones, the hover label, the grow-in.
- **Builds on** `web-shell` (`RidgeRanges`) and goals' This week figures. Web only.
- **Recorded:** the direction goes into the shell's surface brief, and the change gets a row in `.impeccable/redesign-status.md`.
- **Tasks:** they open with the surface brief and close with the Impeccable finish review and a motion review (`impeccable-motion-reviewer`), verdicts recorded in the brief, and DESIGN.md's "Web shell" updated.

## Capabilities

### New Capabilities
- None.

### Modified Capabilities
- `ui/web-shell`: ranges drawn from the athlete's weeks, the peak label, the grow-in.

## Impact

- **UI:** `RidgeRanges` takes day values and maps them to peaks; a hover and focus layer over it; `WebPage` carrying the page's range data.
- **Presenter:** the feed and own profile expose this week's and last week's daily figures (from the goals or activity repositories, already on the device).
- **Depends on** `web-shell`.
- **Open questions:**
  1. Time or distance for a day's height, or the athlete's goal metric when they have one?
  2. Should the summary line ("This week: 5 activities, 6 h 20 min") be visible text in the heading or only for screen readers?
