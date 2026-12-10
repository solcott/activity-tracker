# feed/feed-filter Specification

## Purpose

Lets athletes narrow what the feed shows by whose activities they see (Following or Mine), what kind of activity it is, and when it happened. The control is reusable wherever a list of activities can be filtered.

## Requirements

### Requirement: Feed scope
The feed SHALL offer two scopes, picked from the feed's title so that more (such as clubs) can join them. Following shows activities from athletes the viewer follows plus the viewer's own. Mine shows only the viewer's own. The feed SHALL open on Following with no other filter, which matches today's feed.

#### Scenario: Default feed
- **WHEN** the athlete opens the feed
- **THEN** the Following scope is selected, no type or date filter is active, and the feed shows the same activities as before this change

#### Scenario: Switch to Mine
- **WHEN** the athlete selects Mine
- **THEN** the feed shows only their own activities

#### Scenario: Following includes own activities
- **WHEN** the Following scope is selected
- **THEN** the athlete's own activities appear alongside those of athletes they follow

### Requirement: Activity type multi-select
The athlete SHALL be able to select any number of activity types from the sport catalog: whole categories, sports, or individual sport and sub-sport pairs. The feed SHALL show activities matching any selected type. An empty selection SHALL mean all types.

#### Scenario: Select a sport
- **WHEN** the athlete selects Run
- **THEN** the feed shows runs of every sub-sport (road, trail, treadmill and so on)

#### Scenario: Select one sub-sport
- **WHEN** the athlete selects only Trail Run
- **THEN** the feed shows only trail runs

#### Scenario: Select a category
- **WHEN** the athlete selects a whole category such as Cycling
- **THEN** every type listed in that category is selected, each sport in it whole, and the feed shows activities of any of them

#### Scenario: Category covers its sports' sub-sports filed elsewhere
- **WHEN** the athlete selects Water Sports
- **THEN** Row is selected whole, so rows of every sub-sport match, and Indoor Row under Gym & Fitness shows as checked

#### Scenario: Full selection collapses
- **WHEN** the athlete individually selects every sub-sport of a sport, including any filed in another category
- **THEN** the selection is treated as the sport itself, so its generic form also matches

### Requirement: Type selections apply on confirm
Type selections SHALL be made in a picker as a draft and SHALL change the feed only when the athlete applies them. Dismissing the picker SHALL discard the draft.

#### Scenario: Dismiss discards changes
- **WHEN** the athlete toggles types in the picker and then dismisses it
- **THEN** the feed and the active filter are unchanged

#### Scenario: Apply updates the feed
- **WHEN** the athlete toggles types and applies
- **THEN** the feed reloads with the new type filter

### Requirement: Date range filter
The athlete SHALL be able to limit the feed to activities that started in a date range, chosen from presets (last 7 days, last 30 days, this year) or as a custom start and end date. Range boundaries SHALL use the athlete's local calendar days, and the end date SHALL be inclusive.

#### Scenario: Preset range
- **WHEN** the athlete picks "Last 7 days"
- **THEN** the feed shows only activities that started within the last 7 local days, including today

#### Scenario: Custom range
- **WHEN** the athlete picks a custom range from March 1 to March 31
- **THEN** the feed shows activities that started on any local day from March 1 through March 31

### Requirement: Active filter summary and clearing
When any type or date filter is active, the feed SHALL show a summary of it and SHALL offer a single action that clears type and date filters while keeping the scope.

#### Scenario: Clear filters
- **WHEN** the athlete has the Mine scope with a type and a date filter and clears filters
- **THEN** the type and date filters are removed, Mine stays selected, and the feed reloads

### Requirement: Feed reacts to filter changes
When the filter changes, the feed SHALL show results for the new filter, fetched from the server, and SHALL NOT show activities from a previous filter as if they matched. Errors loading a filtered feed SHALL be reported as feed-loading errors are today.

#### Scenario: Change filter
- **WHEN** the athlete changes from no filter to Rides only
- **THEN** the feed shows only rides once loading completes, and never shows non-ride activities under the Rides filter

### Requirement: Filtered feeds are cached separately
Each distinct filter's first page SHALL be cached apart from the unfiltered feed and from other filters, so returning to a filter shows its last results immediately, offline included. Equivalent filters (the same selections in a different order) SHALL share one cache entry.

#### Scenario: Return to a previous filter offline
- **WHEN** the athlete views Rides only, switches back to no filter, goes offline, and selects Rides only again
- **THEN** the last-loaded rides are shown immediately

#### Scenario: Unfiltered cache untouched
- **WHEN** the athlete loads a filtered feed
- **THEN** the cached unfiltered feed is unchanged

### Requirement: Filter lasts for the session
The active filter SHALL survive navigating away from and back to the feed, and configuration changes, within a signed-in session. It SHALL reset to the default when the app restarts or the athlete signs out.

#### Scenario: Navigate away and back
- **WHEN** the athlete sets a filter, opens an activity, and goes back
- **THEN** the same filter is still active

#### Scenario: App restart
- **WHEN** the app is restarted
- **THEN** the feed opens on the default filter (Following, no type or date filter)

### Requirement: Sports collapse in the type picker
In the type picker, each sport that has sub-sports listed under it SHALL be collapsible, in every category,, with an expand control separate from selecting the sport. Each such sport SHALL start collapsed every time the picker opens. A collapsed sport SHALL hide its sub-sports, and expanding it SHALL show them beneath it. Collapsing SHALL NOT change the draft selection.

#### Scenario: Collapsed when opened
- **WHEN** the athlete opens the type picker
- **THEN** every collapsible sport is collapsed and no sub-sport listed under its sport is shown

#### Scenario: Expand a sport
- **WHEN** the athlete expands Ride
- **THEN** Ride's sub-sports appear beneath it with their selection state, and the other sports stay collapsed

#### Scenario: Expanding does not select
- **WHEN** the athlete expands or collapses a sport
- **THEN** the draft selection is unchanged

#### Scenario: Reopened collapsed
- **WHEN** the athlete expands a sport, applies or dismisses the picker, and opens it again
- **THEN** every sport is collapsed again

### Requirement: Partial selection uses a mixed checkbox
A category or sport with some, but not all, of its types selected in the draft SHALL show its checkbox in the mixed (indeterminate) state, collapsed or expanded, as Material's and Apple's guidelines draw a partly selected parent. No separate text marker SHALL be shown.

#### Scenario: One sub-sport selected then collapsed
- **WHEN** the athlete expands Ride, selects Gravel Ride, and collapses Ride
- **THEN** the Ride row's checkbox and the Cycling category's checkbox both show the mixed state

#### Scenario: Whole sport selected
- **WHEN** Ride itself is selected and collapsed
- **THEN** the Ride row's checkbox is checked

#### Scenario: Sub-sport filed elsewhere selected
- **WHEN** the athlete selects only Indoor Row under Gym & Fitness
- **THEN** the Gym & Fitness category's checkbox shows the mixed state

### Requirement: Sub-sports filed elsewhere are top-level rows in the type picker
A sub-sport listed in a category other than its sport's SHALL show as a top-level row in the type picker and SHALL NOT be hidden by collapsing.

#### Scenario: Indoor Row under Gym & Fitness
- **WHEN** the athlete opens the type picker
- **THEN** Indoor Row is visible and selectable under Gym & Fitness without expanding anything

### Requirement: Type picker search
The type picker SHALL offer a search field. A type SHALL match a query when its label, its sport's label, or its sport or sub-sport token contains the query, ignoring case. The query SHALL be empty each time the picker opens.

#### Scenario: Search by sub-sport label
- **WHEN** the athlete types "gravel" into the search
- **THEN** Gravel Ride is listed and Road Ride is not

#### Scenario: Search by sport label
- **WHEN** the athlete types "row"
- **THEN** Row is listed under Water Sports, and Indoor Row and Virtual Row under Gym & Fitness

#### Scenario: Query resets
- **WHEN** the athlete searches, dismisses or applies the picker, and opens it again
- **THEN** the search field is empty and the full list is shown

### Requirement: Search shows every match in the type picker
While a query is entered, the type picker SHALL show every matching type with its selection state, regardless of which sports are collapsed. It SHALL hide categories with no matching types, hide the recent and common types, and say so when nothing matches.

#### Scenario: Matching sub-sport of a collapsed sport
- **WHEN** the athlete types "trail"
- **THEN** Trail Run is shown without expanding Run

#### Scenario: No matches
- **WHEN** the athlete types a query that no type matches
- **THEN** no categories are listed and the picker says no sports match

#### Scenario: Selection survives clearing the query
- **WHEN** the athlete searches "gravel", selects Gravel Ride, and clears the query
- **THEN** the full list returns with Gravel Ride still selected in the draft

### Requirement: Category selection is unavailable during search
While a query is entered, category headers in the type picker SHALL show no checkbox and SHALL NOT change the draft when tapped. Sport and type rows SHALL stay selectable, and a sport row SHALL still select the whole sport.

#### Scenario: Tapping a category while searching
- **WHEN** the athlete types "row" and taps the Water Sports header
- **THEN** the draft is unchanged, and Kayak and the other hidden Water Sports types stay unselected

#### Scenario: Category checkboxes return
- **WHEN** the athlete clears the query
- **THEN** every category header shows its checkbox again, reflecting the draft

### Requirement: Posts in feed scopes
The Following scope with no filter SHALL show posts (`feed/posts`) alongside activities, including the viewer's own. The Mine scope SHALL show activities only. A type or date filter SHALL leave posts out.

#### Scenario: Unfiltered Following
- **WHEN** bob, who follows alice, opens Following with no filter
- **THEN** alice's posts that bob may see appear among the activities

#### Scenario: Type filter
- **WHEN** bob filters Following to rides
- **THEN** no posts appear

#### Scenario: Date filter
- **WHEN** bob filters Following to last week
- **THEN** no posts appear, even ones created last week

### Requirement: The feed is native on iOS
On iOS the feed SHALL be drawn with the system's list and navigation bar under a large title naming the chosen scope, with the native filter bar at the top of the list and Add in the bar, offering Record where the device can record, a manual activity and an imported file. Its loading and error states SHALL follow `ui/content-loading`, with the filter bar shown over a first load's progress or failure, and it SHALL pull to refresh.

#### Scenario: Filtering
- **WHEN** the athlete narrows the native feed to This year
- **THEN** the filter bar's date chip reads "This year", Clear filters shows, and the list shows only this year's activities

#### Scenario: Pull to refresh
- **WHEN** the athlete pulls the native feed down
- **THEN** the system's spinner shows until the refresh ends, and a failed refresh shows why with Retry over the list

### Requirement: The native feed picks its scope from a chip and its title
The native feed SHALL offer the scopes only from a chip leading the filter bar, since a large title shows no menu. Its title SHALL name the chosen scope and SHALL offer no menu, inline or large, so the scope is never offered in two places at once.

#### Scenario: Switching scope
- **WHEN** the athlete opens the native feed's scope chip on iOS and chooses Mine
- **THEN** the title and the chip read "Mine" and the list shows only their own activities

#### Scenario: Scrolled down
- **WHEN** the athlete scrolls the native feed until its title collapses inline
- **THEN** the title reads the scope with no menu, and the scope chip is back at the top of the list

### Requirement: The native feed lists the whole timeline
The native feed SHALL list the upload rows, each opening the upload queue, the segments and grouping prompts, and the timeline's activities, import cards, posts and reposts as native cards in the timeline's order, or the empty message, with Clear filters when the filters left nothing.

#### Scenario: Nothing matches
- **WHEN** the filters leave nothing on the native feed
- **THEN** it says "No activities match these filters." with Clear filters, which shows everything again

#### Scenario: Opening an item
- **WHEN** the athlete taps an activity, a post or an import card on the native feed
- **THEN** its page opens, as from the shared feed

### Requirement: The native type sheet searches and collapses
On iOS the feed filter's native type sheet SHALL follow the type picker's rules: sports with sub-sports under them collapse and start collapsed, sub-sports filed elsewhere are top-level rows, and its search field (empty each time it opens) narrows the list with the shared match rule, showing every match, hiding the recent and common types and categories with no match, saying so when nothing matches, and leaving category headers unmarked and unselectable while a query is entered.

#### Scenario: Searching on iOS
- **WHEN** the athlete opens the native type sheet and types "trail"
- **THEN** Trail Run shows under Running without expanding Run, the quick types are hidden, and the Running header shows no mark

#### Scenario: Collapsed on iOS
- **WHEN** the athlete opens the native type sheet
- **THEN** Ride shows collapsed with its mark, and expanding it shows its sub-sports without changing the draft
