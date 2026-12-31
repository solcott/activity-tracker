# Tasks

## 1. Shared rules

- [ ] 1.1 Give `GoalsState` and the goal page's state what a panel says (name, figure, trailing words, share, pace, met, set aside, spoken line); verify for distance, time, climbing and sessions, over the target, nothing yet, not started, skipped, paused until a date, and a club goal
- [ ] 1.2 Remove the week strip's days and the page's pace charts from `GoalsState` and its presenter; verify the page asks for no running totals and that the club page's strip still works
- [ ] 1.3 Name the panel's fills in Compose and iOS; verify contrast tests at 4.5:1 for words on the panel, fill and met violet, and 3:1 for the line against the panel, light and dark
- [ ] 1.4 Add samples: midweek, all met, skipped, paused until a date, nothing yet, a long name, a five-digit total, another athlete's goals

## 2. iPhone, then a look together

- [ ] 2.1 Build the panel in `Design/` and use it in `GoalsView`; verify snapshots light, dark and at an accessibility size
- [ ] 2.2 Lead `GoalDetailView` with the taller panel; verify a weekly, a monthly, a met and a paused goal, and that events and marks have none
- [ ] 2.3 Run both on the iPhone simulator, light and dark, with VoiceOver's order read, and show the user before group 3

## 3. Android, desktop and web

- [ ] 3.1 Add `GoalPanel` to `:app-common-ui` and use it for weekly, longer and club goals; verify UI tests for the fill, notches, met, Undo and what a tap opens
- [ ] 3.2 Lead `GoalDetailUi` with the taller panel; verify its UI tests
- [ ] 3.3 Check 400, 610 and 900dp, right-to-left, the largest text size, and keyboard focus on a met panel and on Undo

## 4. Finish

- [ ] 4.1 Update DESIGN.md: a "Goal panel" section, where Goal bar and Week strip are still used, and the met panel in the Violet Is For Doing Rule; verify `impeccable context` reports no stale map
- [ ] 4.2 Re-record the changed Android references and iOS snapshots and look at every one
- [ ] 4.3 Run the finish review, then the full `check` and `scripts/ios-test.sh`
