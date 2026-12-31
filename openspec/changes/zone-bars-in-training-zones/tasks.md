# Tasks

## 1. Shared rules

- [x] 1.1 Add the kind a closed set shows to `ZoneSummary`; verify every sport, the defaults, and each fallback
- [x] 1.2 Add a zone's range without its unit to `ZoneTexts`; verify heart rate, power, pace per km, mile, 100 m and 100 yd, and both open ends
- [x] 1.3 Choose the band's rows from a width, a range's width and a count; verify 3 to 7 zones at 360, 392 and 600dp and at the largest text, with order kept
- [x] 1.4 Add samples: defaults with run and ride, seven zones, no thresholds, a sport missing its main threshold, paces over ten minutes

## 2. iPhone, then a look together

- [x] 2.1 Build the blocks and use them in `TrainingZonesView`; verify snapshots light, dark and at an accessibility size, and VoiceOver's reading of a closed set
- [x] 2.2 Run it on the iPhone simulator, opening and closing sets, and show the user before group 3

## 3. Android, desktop and web

- [x] 3.1 Add `ZoneBlocks` and use it in `TrainingZonesUi`; verify UI tests for the ranges, the rows, a tap on the band and its absence in an open set
- [x] 3.2 Verify contrast tests at 4.5:1 for each tone in both themes, and the page at 400, 610 and 900dp and in Settings' detail pane

## 4. Finish

- [x] 4.1 Update DESIGN.md with a "Zone blocks" section; verify `impeccable context` reports no stale map
- [x] 4.2 Re-record the changed Android references and iOS snapshots and look at every one
- [x] 4.3 Run the finish review, then the full `check` and `scripts/ios-test.sh`
