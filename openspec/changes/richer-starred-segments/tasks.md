# Tasks

## 1. AppView

- [ ] 1.1 Serve the viewer's best on a ranked track by best lap in `SegmentViews.segment`; verify `SegmentsTest` with a short slow session, a session with no counted lap, and an ordinary segment unchanged
- [ ] 1.2 Check what `LiveSegmentStore` does with that effort on a track; verify a test holds its behaviour

## 2. Shared code

- [ ] 2.1 Let `RouteShape` take a segment's precision 6 line; verify its proportions and position in a test, and null for a line that can't be read
- [ ] 2.2 Add the length, the best time and its label to `StarredSegmentsTexts`; verify ridden, not ridden, a ranked track, an unranked track and a lift
- [ ] 2.3 Add samples: every rating and unrated, a long name, a time over an hour, no time, a lap track, an archived star, a gone one

## 3. iPhone, then a look together

- [ ] 3.1 Draw the line in rating colours and build the row in `StarredSegmentsView`; verify snapshots light, dark and at an accessibility size, and VoiceOver's reading
- [ ] 3.2 Run it on the iPhone simulator with real segments, opening and unstarring, and show the user before group 4

## 4. Android, desktop and web

- [ ] 4.1 Build the row in `StarredSegmentsUi`; verify UI tests for the words, opening, unstarring, a gone segment and the large text layout
- [ ] 4.2 Verify the list at 400, 610 and 900dp, and that scrolling thirty long lines draws each shape once

## 5. Finish

- [ ] 5.1 Name the starred row in DESIGN.md's "Place row" section; verify `impeccable context` reports no stale map
- [ ] 5.2 Re-record the changed Android references and iOS snapshots and look at every one
- [ ] 5.3 Run the finish review, then the full `check` and `scripts/ios-test.sh`
