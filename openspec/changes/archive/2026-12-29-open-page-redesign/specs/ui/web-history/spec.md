# Spec Delta

## MODIFIED Requirements

### Requirement: Back and Forward walk the app's stack
The browser's Back SHALL do what the app's back does: close the top page, or return to the tab shown before a tab switch. A page that asks before closing (a form with unsaved changes) SHALL ask, and a page of several steps SHALL go back one step; while the page stays open, the address bar SHALL keep naming it. Forward SHALL reopen what Back closed. Going back in the app SHALL also move the browser's history back, so Back and Forward never disagree with the app.

#### Scenario: Browser Back
- **WHEN** an athlete on an activity's map presses the browser's Back
- **THEN** the activity page shows and the address bar names it

#### Scenario: Forward after Back
- **WHEN** the athlete then presses Forward
- **THEN** the map opens again

#### Scenario: Unsaved changes
- **WHEN** an athlete who has changed an activity's title in Edit presses the browser's Back
- **THEN** Edit stays open behind "Discard your changes?" and the address bar still names Edit

#### Scenario: Discarding
- **WHEN** the athlete then chooses Discard
- **THEN** the activity page shows, the address bar names it, and its title is unchanged

#### Scenario: In-app back
- **WHEN** the athlete presses Escape on the map
- **THEN** the activity page shows, and the browser's Forward would reopen the map
