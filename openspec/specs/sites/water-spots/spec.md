# sites/water-spots Specification

## Purpose

Surf, kite, windsurf and SUP spots and open-water swim spots as places: their kinds, the water details on their records, how sessions visit them, people's condition reports and official advisories, and how the apps draw them.

## Requirements

### Requirement: Surf spots are a site kind
`surf` SHALL be a known site kind with these settings:
- a radius of 50 m to 3000 m, 300 m by default, and a 200 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive;
- activities of sport `surf`, `kiteboard`, `windsurf` or `sup`;
- the dwell visit rule;
- athletes may create them.

#### Scenario: Kite session
- **WHEN** an athlete's Kiteboard activity is matched
- **THEN** surf spots are among the kinds it may visit

#### Scenario: Athlete creates a surf spot
- **WHEN** an athlete's own valid `feed.site` of kind `surf` arrives
- **THEN** the AppView indexes it as a proposed surf spot

### Requirement: Swim spots are a site kind
`swim` SHALL be a known site kind with these settings:
- a radius of 25 m to 500 m, 150 m by default, and a 100 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive;
- activities of sport `swim`, except pool sessions;
- the entry visit rule;
- athletes may create them.

#### Scenario: Pool swim
- **WHEN** an athlete logs a Swim with sub-sport Pool whose start lies inside a swim spot's radius
- **THEN** it visits no swim spot

#### Scenario: Board session at a swim spot
- **WHEN** a SUP session starts inside a swim spot's radius
- **THEN** it doesn't visit the swim spot

### Requirement: A spot carries its water details
A `feed.site` SHALL accept an optional `water` object, read only on surf and swim spots: its sports (open: `surf`, `kite`, `windsurf`, `sup`, at most 4, read only on a surf spot), its break (open: `beach`, `reef`, `point`, `rivermouth`) and its water (open: `sea`, `lake`, `river`, `reservoir`). The AppView SHALL serve it with the record, as public as the rest, and ignore it on other kinds.

#### Scenario: Ala Moana Bowls
- **WHEN** the importer publishes Ala Moana Bowls with sports surf and kite, a reef break, in the sea
- **THEN** `feed.getSite` serves its record with those water details

#### Scenario: Water details on a crag
- **WHEN** a crag's record carries `water`
- **THEN** the crag page shows none of it

### Requirement: A board session visits the spot it spent the most time at
The AppView SHALL give a Surf, Kiteboard, Windsurf or SUP activity's usable segment track at most one surf spot visit, by the dwell rule crags use: the live spot whose radius held the most of the track's time, when that's at least 10 minutes, a tie going to the nearer centre; a track shorter than 10 minutes in all visits the nearest spot holding its first position; otherwise none.

#### Scenario: Kite session across a bay
- **WHEN** a 2-hour kite track spends 1 hour 40 minutes inside Kanaha's 1500 m radius and 20 minutes inside a neighbouring break's
- **THEN** it visits Kanaha alone

#### Scenario: Paddle out past a break
- **WHEN** a 90-minute SUP track passes through a break's radius for 6 minutes and spends no other time at a spot
- **THEN** it gets no spot visit

### Requirement: An open-water swim visits the swim spot holding its start
The AppView SHALL give a Swim that isn't a pool session at most one swim spot visit: the nearest live swim spot whose radius holds the first position of its usable segment track, as a dive visits its site.

#### Scenario: Lake swim
- **WHEN** an open-water swim starts 60 m from Sparks Lake Cove's centre, inside its 150 m radius
- **THEN** it visits Sparks Lake Cove

#### Scenario: Swim that starts elsewhere
- **WHEN** a swim starts 2 km away and finishes inside Sparks Lake Cove's radius
- **THEN** it doesn't visit Sparks Lake Cove

### Requirement: Spot visits are visible at their narrowest tier
A spot visit SHALL be visible at the narrowest of its activity's tier and that activity's Map category tier, as every site visit is, and the spot's figures and regulars SHALL count it only as `sites/site-regulars` counts visits.

#### Scenario: Map hidden
- **WHEN** a Public surf session's Map is Only me
- **THEN** a follower sees no visit to the spot from it, and the session's spot card is absent for them

### Requirement: The water spot sign
A surf or swim spot's page SHALL be headed by the sea-glass sign: a light tile, then the kicker and the name, then the figures Visits, This year and the athletes who visit (Surfers; Riders on a spot whose sports are only kite and windsurf; Swimmers on a swim spot), each left out when zero or unknown. Its status badge SHALL show unless the spot is active and free of an official status, and read Advisory or Closed under one.

#### Scenario: Ala Moana Bowls's sign
- **WHEN** a viewer opens Ala Moana Bowls (surf and kite, reef break, 1,184 visits, 212 this year, 341 athletes)
- **THEN** the sign reads "Surf · Kite · Spot" over Ala Moana Bowls, the tile shows the wave over Reef, and 1,184 Visits, 212 This year and 341 Surfers

#### Scenario: Swim spot
- **WHEN** a viewer opens Sparks Lake Cove, a lake swim spot with 486 visits from 133 swimmers and none this year
- **THEN** the sign reads "Swim spot", its tile shows the swimmer over Lake, and its figures are 486 Visits and 133 Swimmers

### Requirement: The water spot sign's tile and kicker
The tile SHALL hold the spot's glyph (a wave for a surf spot, a kite for one whose sports are only kite and windsurf, a swimmer for a swim spot) over its break's word, or its water's word for a swim spot, and the glyph alone when neither is known. A surf spot's kicker SHALL be at most two of its sports, in the record's order, then "Spot", or "Surf spot" with no sports; a swim spot's SHALL be "Swim spot".

#### Scenario: No details
- **WHEN** an athlete's surf spot carries no water details
- **THEN** its tile shows the wave alone and its kicker reads "Surf spot"

#### Scenario: Kite beach
- **WHEN** Kanaha's sports are kite and windsurf on a beach
- **THEN** its tile shows the kite over Beach and its kicker reads "Kite · Windsurf · Spot"

### Requirement: The water spot page
Under its sign, a spot's page SHALL show, in order:
1. the Conditions card, first in the sheet;
2. for an active spot, Top regular and Your visits;
3. Names and About, whose About adds the break or water;
4. the visits the viewer may see, titled Sessions (Swims on a swim spot).

It SHALL show no dive photos.

#### Scenario: Sheet at rest
- **WHEN** a viewer opens Ala Moana Bowls on a phone
- **THEN** the resting sheet shows the sign and the Conditions card

### Requirement: Water spots in place rows
A spot in a place row SHALL show the sea-glass swatch with its glyph, and a line of its kicker's words and its break or water ("Surf · Kite · Reef break", "Swim spot · Lake").

#### Scenario: Search result
- **WHEN** a name search lists Ala Moana Bowls
- **THEN** its row shows the sea-glass swatch with the wave and "Surf · Kite · Reef break"

### Requirement: An activity shows its spot
A board session or swim SHALL show a Spot card holding its spot's place row when the viewer may see the spot visit, above Summits and passes. A board session's row SHALL trail the time its track spent inside the spot. `feed.getActivity` SHALL give the spot in the activity's `site` field, never in `diveSite`.

#### Scenario: Session at Ala Moana Bowls
- **WHEN** a follower opens a surf session whose visit to Ala Moana Bowls they may see, 1 hour 48 minutes inside
- **THEN** the page shows the Spot card with Ala Moana Bowls's row trailing "1h 48m" over "in", which opens the spot

### Requirement: A spot report is a public record
A spot report SHALL be a `feed.siteReport` naming a surf or swim spot, with any of:
- condition tags, at most one from each of Size (Flat, Ankle–knee, Waist–chest, Head high, Overhead), Surface (Glassy, Clean, Choppy, Blown out) and Wind (Calm, Light, Steady, Strong, Gusty), and any of the hazards Current, Algae, Jellyfish and Closure posted;
- a water temperature in tenths of a degree Celsius, from -2.0 °C to 40.0 °C;
- a note of at most 300 graphemes, and at most 4 photos.

#### Scenario: Report written
- **WHEN** alice reports Waist–chest, Clean and 16.0 °C water on Ala Moana Bowls
- **THEN** her repo gains a `feed.siteReport` naming the spot with the tags `waistChest` and `clean` and a water temperature of 160

### Requirement: The AppView reads only a spot's own tags
The AppView SHALL keep, on a spot report, the size, surface and wind tags only on a surf spot, the hazards on either kind, and, for each single-choice group, only the first known tag. It SHALL ignore crag tags on a spot, water tags on a crag, a water temperature outside its range, and a report left with no tag, temperature or photo.

#### Scenario: Two sizes
- **WHEN** a report on a surf spot names Waist–chest and then Overhead
- **THEN** the AppView keeps Waist–chest

#### Scenario: Swim spot with a size
- **WHEN** a report on a swim spot names Head high and Algae
- **THEN** the AppView keeps Algae alone

### Requirement: Only today's visitors may report on a spot
The AppView SHALL accept a spot report only if its author has a visit to that spot from an activity that started in the 24 hours before the report was indexed, counting visits of every visibility, and has had at most 5 reports on the spot indexed that UTC day. The page SHALL offer Report only to a viewer who may report.

#### Scenario: Surfed this morning
- **WHEN** alice, whose Only me session visited Ala Moana Bowls at 7:10 AM, posts a report at 9:30 AM
- **THEN** the AppView accepts it

#### Scenario: Surfed yesterday morning
- **WHEN** bob's latest session there started 30 hours ago
- **THEN** the Conditions card offers him no Report

### Requirement: A spot's conditions summarize today's reports
`feed.getSite` SHALL serve a spot's conditions from each reporter's latest report: for each of Size, Surface and Wind, from reports indexed in the last 6 hours, its lead tag (named by the most people, the newest breaking a tie) with its count; how many people count; and the newest report's time and note and the 4 newest photos. With no report in 3 days, it SHALL serve the newest older report's time and tags.

#### Scenario: Morning reports
- **WHEN** in the last 6 hours three surfers' latest reports name Waist–chest and one names Head high, all Clean
- **THEN** Size leads with Waist–chest from 3 and Surface with Clean from 4

### Requirement: Water temperature and hazards keep for three days
A spot's conditions SHALL give the median water temperature of reporters' latest reports from the last 3 days, with how many it comes from, and every hazard named in those reports, each with how many named it.

#### Scenario: Algae on Monday
- **WHEN** one swimmer reported Algae 2 days ago and nobody has reported since
- **THEN** the conditions list Algae from 1 and give no Surface

### Requirement: Spot reports are listed and filtered as crag reports
Spot reports in a block with the viewer, by an author the viewer mutes, or labelled to hide SHALL be left out of conditions and lists, as crag reports are. `feed.getSiteReports` SHALL list a spot's reports newest first, with a cursor.

#### Scenario: Muted author
- **WHEN** a viewer has muted bob and bob reported Overhead an hour ago
- **THEN** that viewer's Size cell and report list leave bob's report out

### Requirement: The spot's Conditions strip
The spot page's Conditions card SHALL open with one cell per group (Size, Surface, Wind and Water on a surf spot; Water, Surface and Hazards on a swim spot), each its lead answer over how many named it, or a dash when nobody did. Every hazard named SHALL show as a chip under the cells, then "From 3 surfers · latest 40 min ago". Water SHALL be in the viewer's units.

#### Scenario: Imperial viewer
- **WHEN** an imperial viewer opens a spot whose median water is 16.0 °C from 2 surfers
- **THEN** the Water cell reads 61° over 2

#### Scenario: Nothing recent
- **WHEN** the newest report on a spot is 4 days old and named Choppy
- **THEN** the card reads "No recent reports" with that report's date and tags

### Requirement: The spot report sheet
Report SHALL open a sheet with a row of single-choice chips for each of the kind's groups, Hazards as several choices, the water temperature as a stepper in the viewer's units, then a note and photos, saying the report is public and shows the author was there. Post SHALL be in the sheet's header and SHALL be available once one answer or photo is given.

#### Scenario: Two taps
- **WHEN** alice picks Waist–chest and Clean and taps Post
- **THEN** the sheet closes and her report is queued through the outbox

### Requirement: Agency datasets may post water advisories
A dataset mapping's site closures MAY name kind `surf` or `swim`, as for crags, with a status field whose values give Closed, Advisory or Open, or a yearly season. A spot SHALL take the status of a closed or advisory feature holding its centre, with its reason, start and who set it, and lose it as a crag does when the dataset goes stale.

#### Scenario: Algae advisory
- **WHEN** a state health layer reads `Advisory` for an area holding Sparks Lake Cove, with the reason "Toxic algae"
- **THEN** Sparks Lake Cove's view carries an official advisory for toxic algae since that poll, from the state

#### Scenario: Stale layer
- **WHEN** that layer has failed for three intervals
- **THEN** Sparks Lake Cove's view carries no official status

### Requirement: An advisory leads the Conditions card
While a spot has an official status, its Conditions card SHALL open with the crag's status band: closed or advisory in the error container with its reason, "Since" its start and who set it; open in the quiet fill. People's answers SHALL follow under it and SHALL never be mixed into it, and a swimmer's Closure posted SHALL stay a hazard chip.

#### Scenario: Toxic algae
- **WHEN** a viewer opens Sparks Lake Cove under the state's advisory
- **THEN** the Conditions card opens with "Swimming advisory: Toxic algae", "Since Dec 9 · Oregon Health Authority", then the cells

### Requirement: Athletes may add spots from their sessions
The app SHALL offer the owner of a board session or open-water swim that has a usable track and no spot visit a card to add a spot, worded for water, as a dive offers a dive site. Creating SHALL follow `sites/site-creation` with the kind the sport admits: `surf` for a board session, `swim` for a swim.

#### Scenario: Session at an unmapped break
- **WHEN** alice opens her own surf session that visits no spot
- **THEN** the page offers Add spot

#### Scenario: Someone else's session
- **WHEN** bob opens alice's surf session that visits no spot
- **THEN** no Add spot is offered

### Requirement: The water look is native on iOS
The iOS app SHALL draw the water spot sign, the Conditions strip with its band, the report sheet, the spot rows, the activity's Spot card and the Add spot card natively, from the same state and texts as the shared UI.

#### Scenario: Spot on iPhone
- **WHEN** a viewer opens Ala Moana Bowls in the iOS app
- **THEN** it shows the sea-glass sign with its tile, kicker and figures, and the Conditions strip under it, as the Compose page does

### Requirement: A spot report's note may mention people and places
The note on a spot report SHALL take mentions and show them as a crag report's does (`sites/crags`): stored in the report and public with it, links in the list of reports, and coloured on the Conditions card.

#### Scenario: A note that names another spot
- **WHEN** alice reports Clean on Ala Moana Bowls with the note "Better than Canoes today", with Canoes picked from the list
- **THEN** her report holds the mention, and "Canoes" opens that spot's page from the list of reports

### Requirement: The list of a spot's reports names the water
A spot's reports SHALL be listed as a crag's are (`sites/crags`, The list of a site's reports), each with its water temperature after its tags, in the viewer's units.

#### Scenario: Water temperature
- **WHEN** alice's report on Ala Moana Bowls names Clean and 16.0 °C, and a viewer who uses miles lists its reports
- **THEN** her report reads "Clean, Water 61 °F"
