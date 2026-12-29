# Spec Delta

## MODIFIED Requirements

### Requirement: Card and heading rhythm
On a page of cards, where a card is a group of content on the page itself:
- a group's text SHALL start on the page's 16dp (16pt on iOS) gutter;
- a heading that names a group SHALL sit 10dp above it, with 40dp above the heading;
- a group with no heading SHALL sit 24dp from the one before it;
- rows of one group SHALL be split by hairlines, and groups SHALL NOT be.

The rule SHALL apply on every page alike. On iOS, Settings and forms SHALL keep the system's grouped lists and their spacing.

#### Scenario: Edit profile and the activity page alike
- **WHEN** Edit profile and an activity page are measured on the same Android phone
- **THEN** both start their text 16dp from the edge and put 40dp above and 10dp below a heading

#### Scenario: Settings on an iPhone
- **WHEN** alice opens Settings on iOS
- **THEN** its sections are the system's grouped list

### Requirement: Choices in a strip
A choice of three or more options, or with any label too long for a phone at the largest text size, SHALL open in its strip as a list: one row per option with its title and a line saying what it means, the current one marked, the whole row the target. A choice of two short options MAY sit in one row (Choosing a value in a row).

#### Scenario: Grouping at large text
- **WHEN** an athlete with the largest text size opens the grouping strip
- **THEN** Off, People I follow and Anyone each show in full with their lines, wrapping as needed

## ADDED Requirements

### Requirement: Switching a page's views
On Android, desktop and web, a page's views SHALL be tabs: their names in one row over a hairline, the chosen one bold with a violet mark on the line. The row SHALL start at the page's gutter, each tab as wide as its name at every window width. When the row doesn't fit it SHALL scroll sideways, keep the chosen tab in view and fade at an edge with more beyond it. A viewer with one view SHALL get no tabs.

#### Scenario: Two views in a wide window
- **WHEN** alice opens Clubs in a 1280dp-wide window
- **THEN** Your clubs and Discover sit together at the leading edge, neither stretched across the page

#### Scenario: Five views on a phone
- **WHEN** a member opens About, the last of a club's five views, on a 360dp-wide phone
- **THEN** the row has scrolled to show About whole, and its leading edge fades where earlier tabs continue

### Requirement: Choosing a value in a row
On Android, desktop and web, a choice among two or three short values SHALL be radio buttons in one row. Each button and its label SHALL be one target at least 48dp tall, the chosen label bold. When any label doesn't fit, all of them SHALL stack one to a line. A label SHALL NOT be cut off. A choice not yet made SHALL show no button filled.

#### Scenario: Units
- **WHEN** alice taps the word "Metric" in Settings on Android
- **THEN** Metric is chosen and its label turns bold

#### Scenario: Largest text
- **WHEN** a member opens an event at the largest text size on a phone
- **THEN** Going, Maybe and Not going each show in full on a line of their own

#### Scenario: Nothing said yet
- **WHEN** an athlete who hasn't said whether AI may train on their data opens that choice
- **THEN** neither Allow nor Don't allow is filled

### Requirement: Narrowing a list uses chips
On Android, desktop and web, a choice that only narrows the list under it SHALL be filter chips, never tabs or radio buttons.

#### Scenario: Everyone or people you follow
- **WHEN** a viewer narrows a board to Following on the web
- **THEN** Following is a filled chip, and the board lists only people they follow

### Requirement: Views and values on iOS
On iOS, a page's views and a choice among a few short values SHALL be the system's segmented control, no wider than 420pt. Views that don't fit SHALL keep their natural widths in a control that scrolls sideways, with the chosen one in view. A choice of values whose names don't all fit, and either control at accessibility text sizes, SHALL be the system's menu, naming the choice.

#### Scenario: iPad
- **WHEN** alice opens Clubs on an iPad in landscape
- **THEN** the control is 420pt wide at the leading edge

#### Scenario: Five views on an iPhone
- **WHEN** a member opens a club's About on an iPhone
- **THEN** the control has scrolled to show About whole, and no name is cut off

#### Scenario: Accessibility text size
- **WHEN** an athlete at an accessibility text size opens Units
- **THEN** a menu names Imperial at that text size

### Requirement: Groups sit on the page
A group of content SHALL be drawn on the page's own background with no outline, fill or shadow around it, on Android, desktop and web, and on iOS's pages other than Settings and forms.

#### Scenario: A gear item
- **WHEN** alice opens a gear item's page on Android
- **THEN** its totals, year bars and sport rows sit on the page with headings between them and no boxes around them

### Requirement: What keeps a surface
Only these SHALL have a surface of their own:
- content floating over a map or a page (a sheet, menu, dialog or map selection);
- tiles in a row that scrolls sideways;
- an item quoted or embedded in another;
- a notice.

Such a surface SHALL be a fill, never an outline, and no tile SHALL sit inside another tile.

#### Scenario: Goal tiles
- **WHEN** the feed shows alice's goals in a row that scrolls sideways
- **THEN** each goal is a filled tile with no outline

#### Scenario: A quoted post
- **WHEN** a post quotes another
- **THEN** the quoted post sits in one filled tile, and the post around it has none

### Requirement: Groups are told apart without colour
With no containers, each group with a name SHALL have a heading that screen readers announce as one, so the page's structure never rests on spacing alone.

#### Scenario: Moving by headings
- **WHEN** a screen reader user moves by headings through an activity page
- **THEN** each named section is reached in the order it is drawn
