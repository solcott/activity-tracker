# Proposal

## Why

The 2026-12-08 UI critique found internal or awkward terms in athlete-facing screens, aimed at people new to ATProto as much as at experts:

- **System terms:**
  - A raw DID with Copy on Account.
  - A segment's internal status on its page ("Ride · Active").
  - "Mayors of Ridge Trail" with no explanation.
  - "Un-ignore" on Ignored devices.
- **Section titles:** Edit gear's "About it", "Its usage" and "Its life".
- **Page titles:** an import batch titled "Imported by Bob".

Separately, the Explanations pattern's **More** link repeats so often that it becomes noise: four times on Segments & groups and twice on Account.

## What Changes

**A copy pass over every screen's strings** (`:ui-resources` `strings.xml`, then `generateIosResources`):
- Each internal term is replaced or explained in place.
- Each candidate fix is listed in design.md with its screen, so the pass is reviewable.
- **The DID:** moves behind a "Technical details" fold, or a ruling in planning keeps it.
- **"Active":** a segment's status shows only when it says something to the athlete ("Proposed: needs more riders"), never "Active".
- **"Mayors":** gets its one-line explanation on the board.

**Explanations:** a rule added to DESIGN.md's Explanations section.
- A page with several settings in one card shows More once per card, or once per page as a footer that opens every explanation, rather than once per setting.
- Planning picks the form and checks it against the Unfolded Consequences rule, which stays.

**Check before changing:** every new string keeps to what the specs guarantee (the Sign-in rule's "states only what the specs guarantee").

## Capabilities

### New Capabilities
- None expected.

### Modified Capabilities
- `ui/card-pages`: the Explanations rule for More.
- `segments/segment-page`: when a segment's status shows.
- `segments/segment-mayors`: the board's explanation.

## Impact

- **Strings:** `ui/resources` strings and the generated iOS String Catalog.
- **Code:** a few UIs where a string becomes a fold or disappears (`AccountUi`, `SegmentUi`, the More pattern in `AppExplanation` and iOS `Explanation`).
- **Also:** fixtures, screenshot references, snapshots and DESIGN.md.

It can run in parallel with the other critique changes, but strings touched by `trailhead-place-pages` should land there to avoid conflicts.
