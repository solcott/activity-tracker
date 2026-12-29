# ui/card-pages Specification

## Purpose
How a page built from cards looks and behaves on Android, desktop, web and iOS alike. It covers strips that open in place, stats, the rhythm of headings and cards, colour roles, read and edit parity, and audience markers, so every redesigned page reads as one app.

## Requirements

### Requirement: Summary strips
A card of grouped details SHALL show each group as a summary strip on one line. The line SHALL show:
- the group's title,
- a muted summary of at most two lines under it,
- an optional trailing value or audience mark,
- a chevron at the trailing edge.

Tapping the strip SHALL open the group's content in place under it. Tapping it again SHALL close it. Strips sharing a card SHALL be split by a hairline.

#### Scenario: Opening a zone strip
- **WHEN** the athlete taps the Heart rate strip on the Training zones page
- **THEN** its zones open in place under it, and its chevron turns to point up

#### Scenario: Long summary
- **WHEN** a strip's summary would take three lines
- **THEN** it shows two lines, ending in an ellipsis

### Requirement: One open strip per card
At most one summary strip SHALL be open in a card. Opening another SHALL close the open one. A strip whose fields hold an error SHALL open itself.

#### Scenario: Switching strips
- **WHEN** the Body strip is open in Edit profile and the athlete taps Location
- **THEN** Location opens and Body closes

#### Scenario: Invalid field
- **WHEN** the athlete saves Edit profile with a height that isn't a number
- **THEN** the strip holding height opens, showing the error

### Requirement: Figure strips
A metric card that is not open SHALL show as a figure strip. The strip SHALL show, on one line:
- the card's title,
- its lead figure, value before label and larger than the label,
- its second figure, muted,
- a sparkline or zone bar.

Tapping the strip SHALL open the card in place.

#### Scenario: Heart rate strip
- **WHEN** a ride is opened whose lead card is power
- **THEN** the heart rate strip shows "Heart rate", the average value then its label, the maximum muted, and the zone bar

### Requirement: Strips share their chevron and motion
Every strip on every page SHALL use the same chevron and the same motion. The chevron SHALL point down while closed and turn half a turn to point up while open. It SHALL be drawn in the muted text colour. The opening SHALL use the same spring on every page, with no bounce.

On iOS, a summary strip MAY keep the system disclosure chevron.

#### Scenario: Two pages alike
- **WHEN** the athlete opens a strip on the activity page and then one on Training zones on Android
- **THEN** both chevrons turn the same way, in the same colour, with the same motion

### Requirement: A strip is one accessible control
A strip SHALL be read by a screen reader as one control. The control SHALL carry the strip's title and say whether it is open.

#### Scenario: VoiceOver on a strip
- **WHEN** VoiceOver focuses the closed Visibility strip on Training zones
- **THEN** it reads the title, the summary and "collapsed" as one element

### Requirement: Stats put the value over the label
Every stat outside a label-and-value table SHALL show its value above its label, set larger and heavier than the label and the unit, with the label muted. This SHALL hold for:
- the activity hero,
- an open card's headline,
- profile counts,
- segment and leader figures,
- a feed card's stats,
- overview tiles.

In a label-and-value table, the label SHALL lead and the value SHALL trail on the same line.

#### Scenario: Activity hero
- **WHEN** an activity's hero shows its distance
- **THEN** "42.1 km" is above "Distance", and larger and heavier than it

#### Scenario: Table rows
- **WHEN** an open heart rate card lists its other figures
- **THEN** each row shows its label on the left and its value on the right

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

### Requirement: Every group is headed
A card of rows or strips that names a group SHALL have a section heading above it in the plain text colour, unless the card's own strip title names it. On iOS the heading SHALL be the design system's `SectionHeader`, in mixed case and the system's header colour. A page SHALL NOT use intro text in place of a group's heading, and SHALL NOT style a label inside a card as a group heading.

#### Scenario: Threshold history
- **WHEN** the athlete opens Threshold history with heart rate and power changes
- **THEN** each group is a card whose strip title names it, under the page's help, and no label inside a card is styled as a heading

#### Scenario: iOS header case
- **WHEN** the activity page shows its Segments group on iOS
- **THEN** its heading reads "Segments" in mixed case, as the shared UI shows it

### Requirement: Zones use the zone palette everywhere
A zone SHALL be drawn in the training-zone palette wherever it appears: an activity's zone times, a strip's zone bar, the settings zone pages' bars, and their zone labels. A zone SHALL NOT be drawn in shades of the brand colour.

#### Scenario: Same zone, two pages
- **WHEN** the athlete compares heart rate zone 4 on an activity page and on the Training zones page
- **THEN** both draw it in the palette's zone 4 colour

### Requirement: Brand colours stay on their roles
On these pages:
- the brand violet SHALL mark only actions, links, selection, focus, the main chart line and the viewer's own route;
- the amber accent SHALL mark only likes and highlights;
- text that only informs SHALL be in the plain or muted text colour. This includes a sport label, a rank, a change figure, a source note, a fold's caption, a warning and a leader's title;
- a warning SHALL use the error colour, or muted text with an icon.

#### Scenario: Sport label
- **WHEN** an activity page shows "Ride · Road"
- **THEN** the label is in the muted text colour, not violet

#### Scenario: Hidden detail warning
- **WHEN** Edit profile says a detail is now hidden from someone
- **THEN** the line is not in amber or orange

### Requirement: Read and edit share an anatomy
A read view SHALL show its details with the same title and value layout as the edit form's strips, without the fold, in the same order. Its values SHALL wrap to the same two lines.

On their own profile, an owner with no details or no sports SHALL see an "Add…" row that opens the edit form. Other viewers SHALL see nothing in that place.

An activity's edit form SHALL order About it as its page shows those details from the top: sport, title and description, photos, gear.

#### Scenario: Own empty profile
- **WHEN** the athlete opens their own profile having set no sports
- **THEN** an "Add sports" row shows where the sports would be, and tapping it opens Edit profile

#### Scenario: Someone else's empty profile
- **WHEN** a viewer opens a profile with no sports
- **THEN** no sports row shows

#### Scenario: Activity page and its edit form
- **WHEN** alice opens Edit from her ride's page
- **THEN** About it lists Sport, Title and description, Photos and Gear in the order the page shows them, each summarised as the page reads it

### Requirement: Audience markers by role
A non-public content item (an activity, a card) SHALL show a small visibility badge, which every viewer sees. A detail on the owner's own profile or edit form SHALL show an audience mark: an icon and the audience's name, Public included. Only the owner SHALL see it.

#### Scenario: Owner and visitor
- **WHEN** the owner and a follower each open the owner's profile, which has a Followers-only location
- **THEN** the owner sees the location marked "Followers", and the follower sees the location with no mark

### Requirement: Rows that open a page or hold a switch
A row that opens another page SHALL be drawn as a list row with a chevron. A row that holds a switch SHALL be drawn as a list row with the switch trailing. Both SHALL take the same highlight, inset and height as every other list row.

#### Scenario: History row
- **WHEN** Training zones shows its link to Threshold history
- **THEN** it is a list row with a chevron, the same height and highlight as a Settings row

### Requirement: One activity form
Saving a recording, adding an activity by hand and importing one file SHALL use one activity form. In order: a card of the map and figures (figures only with no route); a card of the sport and the strips it brings; the photos, with a way to add one up to the activity's limit; then strips for the title and description, the gear and who sees it. Each strip SHALL summarise its value on one line. The same details SHALL be in the same place in each.

#### Scenario: Adding a ride by hand
- **WHEN** an athlete adds a ride by hand
- **THEN** the form shows the ride's figures, a card with the sport alone, Photos with Add, and the title and description, gear and who sees it strips

#### Scenario: Adding a climb by hand
- **WHEN** an athlete adds a climb by hand
- **THEN** Crag, Routes and Venue are in the sport's card, above Photos

#### Scenario: Importing a file
- **WHEN** an athlete imports one ride file
- **THEN** the form shows the same anatomy with the ride's map, under a note of the file and device it came from

#### Scenario: Importing a dive
- **WHEN** an athlete imports one dive from a dive computer
- **THEN** Dive site is a strip of its own under the sport, and not in Title and description

### Requirement: Choices in a strip
A choice of three or more options, or with any label too long for a phone at the largest text size, SHALL open in its strip as a list: one row per option with its title and a line saying what it means, the current one marked, the whole row the target. A choice of two short options MAY sit in one row (Choosing a value in a row).

#### Scenario: Grouping at large text
- **WHEN** an athlete with the largest text size opens the grouping strip
- **THEN** Off, People I follow and Anyone each show in full with their lines, wrapping as needed

### Requirement: Explanations fold under More
A setting's or consent's explanation SHALL be one sentence of its own under its title, with More opening the full text in place. A card holding several settings whose explanations have more SHALL show one More at its foot, which opens each setting's full text in place under its own line; More SHALL NOT repeat under each setting. The consequences of a destructive action (what leaving deletes and keeps) SHALL NOT be folded.

#### Scenario: Matching's explanation
- **WHEN** an athlete reads Find segments on my activities
- **THEN** one line says what it shares, and More opens the rest under it

#### Scenario: Two settings in one card
- **WHEN** an athlete whose Segments card shows Find segments on my activities and Show me on age, weight and gender leaderboards reads it
- **THEN** each switch has its one line, the card shows one More at its foot, and tapping it opens both switches' full text, each under its own line, and turns into Less

#### Scenario: One setting per card
- **WHEN** an athlete reads the Account page's Password and security and Your data cards
- **THEN** each card shows its own More under its one line

#### Scenario: Leaving
- **WHEN** an athlete opens Leave Activity Tracker
- **THEN** what will be deleted and what stays are listed in full, with nothing behind More

### Requirement: Every list of activities and posts draws the feed card
Every page that lists activities or posts (the feed, a profile's activities and posts, an import batch, a post's quotes) SHALL draw each as the card `feed/feed-cards` describes, from one shared card per platform, never a page's own. A page whose cards offer no Like (an import batch) SHALL leave Like out of the same card rather than draw another.

#### Scenario: Profile and feed alike
- **WHEN** alice's ride shows on bob's feed and on alice's profile
- **THEN** both cards open with the same mosaic and show the same author line, title, figures and action row

#### Scenario: Import batch
- **WHEN** an import batch lists its activities
- **THEN** each is the feed card without Like

### Requirement: Edit activity uses the activity form's strips
Editing a saved activity SHALL use the activity form's strips for the sport, the title and description, the gear and who sees it, with the same summaries, grouped under About it and Who sees it headings. It SHALL leave out the map and figures card, which the activity's page already shows, and show Photos as a strip under About it.

#### Scenario: Editing the ride
- **WHEN** an athlete imports one ride file and then opens Edit on that ride
- **THEN** the Sport, Title and description, Gear and Who sees it strips read as they did on the import form, with Photos as a strip under About it and no map and figures card

### Requirement: One floating button, for Record
A page SHALL show at most one floating action button, and only Feed SHALL have one: Record, on Android, while recording is offered. On iOS Record SHALL stay in Feed's add menu, and desktop and web, which don't record, SHALL show none.

#### Scenario: Android feed
- **WHEN** an athlete opens Feed on an Android phone
- **THEN** Record is the page's one floating button, and no other page shows one

#### Scenario: iOS feed
- **WHEN** an athlete opens Feed on an iPhone
- **THEN** no floating button shows, and Record is in the add menu

### Requirement: Adding to a page's own list sits in its bar
A page that lists things the athlete adds now and then (Feed's activities and posts, Gear, Clubs) SHALL offer adding them as one add icon in its top bar, named for what it adds, so it is in reach without scrolling however long the list. An empty list SHALL also offer it as an outlined button under its empty line.

#### Scenario: Many clubs
- **WHEN** an athlete in twelve clubs opens Clubs
- **THEN** Create club is the add icon in the bar beside Search, reachable without scrolling

#### Scenario: Screen reader
- **WHEN** VoiceOver or TalkBack focuses Gear's add icon
- **THEN** it reads "Add gear"

### Requirement: Making something leads its page
A page whose main act for the viewer is making something (a club's Events for its organisers, Discussions for its members) SHALL lead its list with that action as the page's one filled button.

#### Scenario: Organiser on Events
- **WHEN** an organiser opens a club's Events
- **THEN** New event is a filled button above the list, and no other filled button shows there

### Requirement: Growing a card's list is its last row
A list inside a card that the athlete grows (a collection's items, a gear item's components, Gear's collections, Training zones' sports) SHALL end with an add row: the add icon and its label in the action colour, as a row of the card, never a button floating after the card.

#### Scenario: Add a sport
- **WHEN** an athlete opens Training zones
- **THEN** Add a sport is the last row of the sports card, drawn as New collection is on Gear

### Requirement: A row's own action is an outlined pill
An action on the person or thing a row shows (Unblock, Remove, Add, Invite, Revoke, Stop ignoring, Forget) SHALL be an outlined pill at the row's trailing edge. A text button SHALL be used for a row's action only in dense status rows, such as an upload's Cancel and Send again.

#### Scenario: Sensors
- **WHEN** an athlete opens Sensors with a paired heart rate strap
- **THEN** its Forget is an outlined pill, as Stop ignoring is on Ignored devices

#### Scenario: Uploads
- **WHEN** an upload is waiting in the queue
- **THEN** its Cancel is a text button in the row's status line

### Requirement: A section's action sits in its heading
An action on a whole section (Invite people, Post to several) SHALL be a text button in the section heading's trailing slot, on both platforms.

#### Scenario: Post to several on iOS
- **WHEN** a steward opens Our trails on an iPhone
- **THEN** Post to several is the Closed or Open heading's trailing text button, drawn as Invite people is in Manage club

### Requirement: Badges say a role or a state
A small badge SHALL be one of two kinds. A role badge (Owner, Admin, Moderator, Mutual, Follows you, the viewer's own answer) SHALL keep the quiet neutral fill. A status badge (Pending, Cancelled, Time changed, Full, Retired, a trail's Open) SHALL take the tonal notice fill with its own icon; only a closure or a failure SHALL take the error tint. Neither SHALL be violet, amber or a trail-sign colour.

#### Scenario: A club row
- **WHEN** an athlete's Clubs lists one club they own and one they asked to join
- **THEN** Owner shows in the quiet role badge, and Pending in the tinted status badge with its icon

#### Scenario: Retired gear
- **WHEN** an athlete opens a retired pair of shoes
- **THEN** Retired shows as a status badge, not a role badge

### Requirement: A place page is a sheet over its map
A segment's, a trail's or road's, and a dive site's page SHALL show its map filling the page, with the page's parts in a sheet over it that rests low, halfway or over the whole map. From an expanded width the parts SHALL sit in a pane beside the map instead.

#### Scenario: Opening a segment on a phone
- **WHEN** a viewer opens Ridge Trail on a phone
- **THEN** the map fills the page and the sheet rests halfway over it

### Requirement: The sign heads the sheet
The sheet's head SHALL be the place's sign: a solid panel, edge to edge, holding a muted kicker line, the place's mark when it has one, its name, its status as a status badge when it has one to tell (a segment or dive site that is active has none), and up to four Stat Blocks of its figures. Beneath the sign the sheet SHALL turn to the page's own surface. The sign SHALL stay at the sheet's head at every height.

#### Scenario: Ridge Trail's sign
- **WHEN** a viewer opens Ridge Trail, an active Intermediate ride segment
- **THEN** the sheet is headed by a sign reading "Ride · Intermediate" over "Ridge Trail", with no status badge, and its Distance, Climb and Grade figures

#### Scenario: A proposed segment's sign
- **WHEN** a viewer opens a proposed segment
- **THEN** its sign shows a Proposed status badge

#### Scenario: Sheet raised
- **WHEN** the viewer drags the sheet up over the whole map
- **THEN** the sign stays at the sheet's head and the parts under it scroll beneath it

### Requirement: Unpaved places take the trail sign
A segment, trail or road that browse's surface filter classes as unpaved or mixed (`segments/segment-browse`) SHALL take the trail sign: park brown with cream lettering, a routed inset border, and its trail rating shape on a cream tile. So SHALL a segment or trail whose surface is unknown.

#### Scenario: Dirt segment
- **WHEN** a viewer opens a segment whose known surface is 80% dirt and 20% gravel
- **THEN** its sign is the trail sign, its rating shape on a cream tile

#### Scenario: Mixed trail
- **WHEN** a viewer opens a trail whose known surface is 70% paved and 30% gravel, which browse classes as mixed
- **THEN** its sign is the trail sign

#### Scenario: Trail with no surface data
- **WHEN** a viewer opens a trail whose source gave no surface
- **THEN** its sign is the trail sign

### Requirement: Paved places take the paved sign
A segment, trail or road that browse's surface filter classes as paved, and a road whose surface is unknown, SHALL take the paved sign: asphalt with white edge lines and a dashed yellow centre line, with no rating tile.

#### Scenario: Paved trail
- **WHEN** a viewer opens Jordan River Parkway, a trail whose known surface is 95% paved
- **THEN** its sign is the paved sign

#### Scenario: Road with no surface data
- **WHEN** a viewer opens a road whose source gave no surface
- **THEN** its sign is the paved sign

### Requirement: Dive sites take the dive sign
A site's sign SHALL take its look from its kind (`sites/site-kinds`). A site of kind `dive` SHALL take the dive sign: navy, led by a large red-and-white diver-down flag.

#### Scenario: Blue Hole
- **WHEN** a viewer opens Blue Hole
- **THEN** its sign is navy, led by the diver-down flag

### Requirement: Signs look the same in dark mode
A sign's colours SHALL be the same in light and dark schemes, the paved and dive signs keeping a hairline edge so they stand apart from a dark page.

#### Scenario: Paved sign at night
- **WHEN** a viewer in the dark scheme opens a road
- **THEN** its sign is the same asphalt, edged by a hairline against the page

### Requirement: The paved sign's centre line runs between the name and the figures
On the paved sign the dashed yellow centre line SHALL run across the sign's full width as its own row between the name and the figures, so a name of any length or text size pushes the line down instead of running into it.

#### Scenario: Long name
- **WHEN** a viewer opens "Jordan River Parkway: Legacy Nature Preserve to Center St" on a phone, where its name wraps to three lines
- **THEN** the centre line runs under the third line of the name, above the figures, crossing no text

### Requirement: Sign colours keep their meanings
The trail sign's brown and cream, the paved sign's asphalt, white and yellow, and the dive sign's navy, red and white SHALL appear only on place signs and their marks. The trail rating colours SHALL appear on a sign only in the rating shape, where they mean difficulty. No sign colour SHALL mark an action, a selection or a like.

#### Scenario: Rated trail sign
- **WHEN** a viewer opens an Intermediate segment
- **THEN** blue appears on its sign only in the rating shape on the cream tile

### Requirement: A page's title moves to the bar only once its headline is gone
A page whose content shows its own name (a sign or a headline) SHALL leave its bar without a title while that name is on screen, and SHALL show the name in the bar once it has scrolled out of view, so the page never shows its name twice at once. A page whose name stays on screen (a place sign at a sheet's head) SHALL leave its bar untitled. In the web shell an activity's heading in the sky SHALL hold its name, and its content SHALL leave it out. Screen readers SHALL still read the page's name as its title.

#### Scenario: Scrolling a profile
- **WHEN** a viewer scrolls a page with a headline until the headline leaves the screen
- **THEN** the bar takes the page's name, and gives it up again when the headline scrolls back

#### Scenario: Place page
- **WHEN** a viewer opens a dive site
- **THEN** the bar holds only back and the page's actions, and the name shows once, on the sign

### Requirement: Forms commit from one bar
Every full-screen form SHALL commit from a bar at thumb height: at the bottom of a phone or narrow window, or at the top of the side pane when the page has one. The form's top bar SHALL hold only the way out, and the commit action SHALL NOT also be in the top bar or after the form's last field. The bar SHALL show progress while it commits.

#### Scenario: Wide window with a side pane
- **WHEN** alice imports one file in a window wide enough for a side pane
- **THEN** the bar sits at the top of the side pane

### Requirement: The bar names an edit's changes or what a new thing makes
An edit form's bar SHALL count and name what changed, with Save unavailable while nothing has changed. A form that makes something new SHALL say what it makes over its parts, or why it can't be committed yet, beside one filled action named for what it does (Save, Publish, Join, Submit).

#### Scenario: An edit form
- **WHEN** alice changes her bio in Edit profile
- **THEN** the bar at the bottom reads "1 change" over "Bio", Save is available, and the top bar shows only Back

#### Scenario: A create form held
- **WHEN** alice opens Add activity and hasn't entered a duration
- **THEN** the bar says a duration is needed to save and Save is unavailable

### Requirement: Sheets commit from their header
A sheet that sends or saves something (Report, Propose a name, a quote, a trail report, a thread's post, a trail's status, an appeal) SHALL put Cancel at the leading end of its header and its one confirm action at the trailing end, unavailable until it can act. On iOS these SHALL be the toolbar's cancellation and confirmation actions.

#### Scenario: Reporting
- **WHEN** alice opens Report on a post and has chosen no reason
- **THEN** the sheet's header shows Cancel and an unavailable Send

### Requirement: The activity form says what it saves
The activity form's bar (the Save step, Add activity and a one-file import) SHALL read what it saves over the sport, the audience and, when there are any, how many photos. A batch import's bar SHALL read the batch's counts: how many will be saved, new, combined and ignored.

#### Scenario: Saving a recording
- **WHEN** alice finishes a ride with two photos and her audience set to Followers
- **THEN** the Save step's bar reads "Saves to your log" over "Ride · Followers · 2 photos"

#### Scenario: A batch
- **WHEN** alice imports 14 files, of which 2 combine and 1 is ignored
- **THEN** the bar reads "13 to save · 11 new · 2 combined · 1 ignored" beside "Save 13"

### Requirement: Edit forms ask before dropping changes
Leaving an edit form with unsaved changes SHALL ask whether to discard them. Leaving with none SHALL NOT ask.

#### Scenario: Leaving the zones with a change
- **WHEN** alice changes her threshold power and taps Back
- **THEN** she is asked whether to discard the change, and stays on the form if she keeps editing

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
