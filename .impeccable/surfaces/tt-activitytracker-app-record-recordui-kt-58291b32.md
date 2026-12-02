---
version: 1
slug: "tt-activitytracker-app-record-recordui-kt-58291b32"
primary_target: "feature/record/ui/src/commonMain/kotlin/io/github/solcott/activitytracker/app/record/RecordUi.kt"
related_targets: ["iosApp/iosApp/Screens/RecordView.swift"]
---

# Record

Mode: Operate. Audience: an athlete recording outdoors on a phone, often in gloves, in sun, mid-effort; desktop and web don't record. Job: start quickly and with the right sport, read time and two or three figures at a glance, see where they are, take a photo without stopping, and finish without losing anything. Constraints: Compose (Android) and SwiftUI each in their idiom; every recording behaviour in `record/gps-recording` stays (background, recovery, pauses left out); OpenSpec change `record-import-redesign`. Heart rate (`record-heart-rate-sensors`) and live segments (`record-live-segments`) come later into slots this layout leaves.

## Direction contract

THESIS: Record is the map with the numbers on a sheet over it: the live route fills the screen and one bottom sheet carries time, figures and the controls at three heights; it refuses the category's form-before-you-ride (a sport chip wall, title and privacy fields above the timer).

OWN-WORLD: The Trailhead Board: plain grey basemap ground, the athlete's own line and position in Ridgeline Violet with a green start, a Paper Grey sheet with a 28px top corner and a hairline, semibold figures leading muted labels, violet only on Finish/Start/Resume and the chosen sport chip, status icons in ink, red only for a lost fix. Signature move: the GPS glyph (dashed target searching, one muted bar weak, three ink bars good, slashed red lost) in one status pill beside a heart rate slot.

STORY: The athlete opens Record, sees the sheet's sport chips and the dashed glyph, picks a sport, and starts when the glyph fills (or starts without GPS); reads a 60px timer and three figures, pulls the sheet down for map or up for tiles and laps; taps the camera and the photo pins to the map; taps Finish, and the sheet asks Save ride, Keep going or Discard; Save opens the shared activity form with the photos already in it.

FIRST VIEWPORT: Phone: full-bleed map with the route and position dot; top row floating: back, sport chip, status pill (GPS glyph + bars, heart slot); right edge: recenter and camera (48px); bottom sheet at its middle height: grabber, 60px timer over "Moving time", three figures (distance, speed or pace by sport, climb), then 64px Pause (outlined) and Finish (filled violet) pills. Sheet down: one line of time and distance with a 56px Pause. Sheet up: six figure tiles (Edit to choose per sport), laps, Lap/Pause/Finish.

FORM: Map with a figures sheet, card 2 of 3 in a round the user steered toward a map after the first roll (first roll's lead was a queue; Cockpit and Tile Board were the others); refinements chosen 2026-12-01: GPS as glyph + bars, camera on the way, sheet-up tiles and laps, Ready and Finish steps; lock left out. seed:b31e77ce78b01fca

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

Signature interaction: dragging the sheet between its three heights while the controls stay under the thumb. Motion grammar: the platform's own sheet (Material bottom sheet, SwiftUI presentation detents) and its spring; nothing decorative.

Mockups (working material, not committed): `.impeccable/mocks/decision/record-final.html`, `record-states.html`.

## Finish review (2026-12-01)

Verdict: ship with fixes, judged by eye against `record-final.html` and `record-states.html` on Android layoutlib screenshots and iOS 26.0 snapshots (no build state file; the FORM seed wasn't checked with `--check-seed`).

Kept: the GPS glyph and pill in ink (red only when lost), the violet route with its green start, the 64px pills kept at the sheet's bottom at every height, and the Save step on the shared activity form. Accepted adaptations: the timer labelled Time, three heights through `MapSheetLayout` on Android, Recenter only after a pan, each tile choosing its figure from its own menu.

Fixed after the review:
1. Ready leads with "Waiting for GPS" (or location off), then four recent outdoor sports as chips and More sports opening the full picker (`ActivityTypeField.recentChoices`); the dropdown field and the chip wall are gone.
2. Paused says so in the sheet and mutes the timer; Resume is filled and Finish outlined (`RecordControl.filled` follows the phase).
3. At large text the figures go two to a row, so a value keeps its unit (Compose `Figures`, iOS `RecordFigures`).
4. Discard is a quiet text button in the error colour on its own line under Save ride and Keep going (`RecordControl.quiet`).
5. iOS: the secondary controls and the unchosen sport chips are ink; violet stays on the main control and the chosen chip.
6. Android: the controls sit on the sheet's own colour, with no seam.
7. A lost fix is an error-container banner with the slashed glyph.
8. Pulled up, the figure row gives way to the tiles, so nothing shows twice.

Left as is: a phone on its side opens at the middle height (the reviewer's lower-priority note).
