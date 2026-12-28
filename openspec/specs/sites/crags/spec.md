# sites/crags Specification

## Purpose

Climbing crags as sites: the crag kind and what OSM says of its climbing, how a climbing activity visits a crag by dwell time or by the athlete's pick, who sees each visit, the crag sign, page and Crag strip, climbers' condition reports, and the closures agencies and stewards put on crags.

## Requirements

### Requirement: Crags are a site kind
`crag` SHALL be a known site kind with these settings:
- a radius of 20 m to 1000 m, 75 m by default, and a 50 m duplicate distance;
- the matcher's count of athletes to become active, and 180 days to archive;
- activities of sport `climb` or `mountaineering`, except indoor ones;
- the dwell visit rule;
- only the importer publishes crags: athletes may not create them.

#### Scenario: Bouldering visits a crag
- **WHEN** an athlete's outdoor Climb with sub-sport Bouldering is matched
- **THEN** crags are among the kinds it may visit

#### Scenario: Gym session
- **WHEN** an athlete logs an indoor Climb
- **THEN** it visits no crag

#### Scenario: Athlete creates a crag
- **WHEN** an athlete's own `feed.site` of kind `crag` arrives
- **THEN** the AppView doesn't index it

### Requirement: A crag carries what OSM says about its climbing
A `feed.site` SHALL accept an optional `climbing` object, read only on crags: styles (open: `sport`, `trad`, `topRope`, `boulder`, at most 4), a route count (problems for a boulder field), a grade system (open), the lowest and highest grade as text of at most 16 characters, the rock (at most 32 characters) and the area's name (at most 100 graphemes). The AppView SHALL serve it with the record, as public as the rest, and ignore it on other kinds.

#### Scenario: Left Flank
- **WHEN** the importer publishes Left Flank with sport style, 64 routes, YDS grades 5.10a to 5.13d, sandstone, in Red River Gorge
- **THEN** `feed.getSite` serves its record with those climbing details

#### Scenario: Climbing details on a dive site
- **WHEN** a dive site's record carries `climbing`
- **THEN** the dive site page shows none of it

### Requirement: A climbing activity visits the crag it spent the most time at
The AppView SHALL give a climbing activity's usable segment track at most one crag visit:
- **Most time:** the live crag whose radius held the most of the track's time, counting the time between consecutive positions both inside it, when that's at least 10 minutes. A tie goes to the nearer centre.
- **Short track:** a track shorter than 10 minutes in all visits the nearest crag whose radius holds its first position.
- **Otherwise:** no visit.

#### Scenario: Approach under another crag
- **WHEN** a climb's track walks 6 minutes past Drive-By Crag and then spends 4 hours at Left Flank
- **THEN** it visits Left Flank alone

#### Scenario: Brief stop
- **WHEN** a 3-hour track spends 8 minutes inside the only crag it passes
- **THEN** it gets no crag visit

#### Scenario: Short recording
- **WHEN** a 4-minute track starts inside Left Flank's radius
- **THEN** it visits Left Flank

### Requirement: The athlete may pick the crag
A climbing activity SHALL be able to carry the athlete's crag pick, a crag or none, in the Map detail category: on the `feed.activity` record only when Map is at the activity's tier, otherwise only on the Map tier's details record. A pick of None SHALL give no crag visit. The visit SHALL be visible at the narrowest of the activity's and Map's tiers, and recomputed when the pick changes.

#### Scenario: Two crags in range
- **WHEN** a track splits its time between Left Flank and Drive-By Crag and the athlete picks Drive-By Crag
- **THEN** the activity visits Drive-By Crag

#### Scenario: No GPS
- **WHEN** an athlete logs a Climb with no track and picks Left Flank, with matching on
- **THEN** the activity visits Left Flank

#### Scenario: Pick far from the track
- **WHEN** an athlete whose track is in Red River Gorge picks a crag in Utah
- **THEN** the pick gives no visit, and the track's visit stands

#### Scenario: Map narrower than the activity
- **WHEN** a Public climb's Map is Followers and the athlete picks Left Flank
- **THEN** the public record carries no pick, the Followers details record carries it, and only followers see the visit

#### Scenario: Not at a crag
- **WHEN** an athlete picks None on a climb the track placed at Left Flank
- **THEN** the activity gets no crag visit

### Requirement: A picked crag replaces the track's visit when it fits
A picked crag SHALL replace the track's crag visit when it is live, its kind admits the sport, the athlete's segment matching is on, and, when the activity has a usable track, its centre is within 2 km of that track. Without a usable track, the pick alone SHALL give the visit. A pick that fails these SHALL leave the track's visit.

#### Scenario: Pick beside the track
- **WHEN** a track's most time is at Left Flank and the athlete picks Drive-By Crag, 300 m away
- **THEN** the activity visits Drive-By Crag

### Requirement: Edit activity offers a Crag strip
Edit activity SHALL show a Crag strip in its About card, after Title, for an activity whose sport admits crags. Closed, it SHALL read the chosen crag and where the choice came from ("Left Flank · from your track", "Left Flank · your pick"), or "None". Saving SHALL name the change and write the pick under the activity's Map tier.

#### Scenario: Opening the strip
- **WHEN** the owner opens Crag on a climb whose track passed Left Flank and Drive-By Crag
- **THEN** the strip lists Left Flank, marked, then Drive-By Crag, then None and Search crags

#### Scenario: Not a climbing sport
- **WHEN** the owner edits a run
- **THEN** there is no Crag strip

### Requirement: The open Crag strip lists the track's crags
Open, the strip SHALL list the crags within 2 km of the activity's usable track, nearest first, each with how it relates to the track ("Most of your track · 40 m", "On your track · 310 m"), marking the track's choice when there's no pick, then None, then a search finding any crag by name. With no such crag it SHALL list the athlete's own crags under "Your crags", most visited first with their visits, in their place.

#### Scenario: No GPS
- **WHEN** the owner, who has climbed at Left Flank 12 times, opens Crag on a climb with no track
- **THEN** the strip lists Left Flank ("12 visits") under Your crags, then None and Search crags

#### Scenario: A track with crags
- **WHEN** the owner opens Crag on a climb whose track passed Drive-By Crag
- **THEN** the strip lists the track's crags and no Your crags

### Requirement: The crag sign
A crag's page SHALL be headed by the sandstone sign: a cream tile, then the kicker, the name and, when known, the area's name in a muted line under it, then the figures Routes (Problems for a boulder field), Visits and Climbers, each left out when zero or unknown. Its status badge SHALL show unless the site is active and not closed, and read Closed under an official or steward closure.

#### Scenario: Left Flank's sign
- **WHEN** a viewer opens Left Flank (sport, 64 routes, 5.10a to 5.13d, Red River Gorge, 2,318 visits from 604 climbers)
- **THEN** the sign reads "Sport · Crag" over Left Flank, "Red River Gorge" under it, the tile 5.10a–13d with the carabiner, and 64 Routes, 2,318 Visits and 604 Climbers

#### Scenario: Boulder field
- **WHEN** a viewer opens Horse Pens 40, a boulder field of 214 problems graded V0 to V11
- **THEN** the sign reads "Bouldering", its tile shows the boulder glyph over V0–V11, and its first figure is 214 Problems

### Requirement: The crag sign's tile and kicker
The tile SHALL hold a carabiner over the grade range as the record writes it, the boulder glyph instead for a boulder field, and the glyph alone when no grade is known. The kicker SHALL be at most two styles, in the record's order, then "Crag" ("Sport · Trad · Crag"), or "Bouldering" for a boulder field.

#### Scenario: No grades
- **WHEN** a crag's record has no grades
- **THEN** its tile shows the carabiner alone

### Requirement: The crag page
Under its sign, a crag's page SHALL show, in order:
1. the Conditions card, first in the sheet;
2. for an active crag, Top regular and Your visits;
3. the Routes card, when the crag has routes (`climbing/route-records`);
4. Names and About, whose About adds the crag's rock and styles;
5. the visits the viewer may see, titled Climbs.

It SHALL show no dive photos.

#### Scenario: Sheet at rest
- **WHEN** a viewer opens Left Flank on a phone
- **THEN** the resting sheet shows the sign and the Conditions card

#### Scenario: Crag with routes
- **WHEN** a viewer scrolls Left Flank's page past Top regular and Your visits
- **THEN** the Routes card comes next, before Names and About

### Requirement: Crags in place rows
A crag in a place row SHALL show the sandstone swatch with the carabiner, or the boulder glyph for a boulder field. Its line SHALL hold the kicker's words and the area, and the grade range SHALL trail as a value over the route or problem count.

#### Scenario: Search result
- **WHEN** a name search lists Left Flank
- **THEN** its row shows the sandstone swatch, "Sport · Crag · Red River Gorge", and 5.10a–13d over "64 routes"

### Requirement: An activity shows its crag
A climbing activity's page SHALL show a Crag card holding the crag's place row when the viewer may see its crag visit, above Summits and passes. `feed.getActivity` SHALL give the crag in the activity's `site` field, never in `diveSite`.

#### Scenario: Climb at Left Flank
- **WHEN** a follower opens a climb whose visit to Left Flank they may see
- **THEN** the page shows the Crag card with Left Flank's row, which opens the crag

#### Scenario: Map hidden
- **WHEN** a follower opens a climb whose Map is Only me
- **THEN** the page shows no Crag card

### Requirement: A crag report is a public record
A crag report SHALL be a `feed.siteReport` in its author's repo naming a site by strong reference, with any of:
- condition tags: Dry, Damp, Wet and Seeping;
- a note of at most 300 graphemes;
- at most 4 photos.

The AppView SHALL ignore one in any space, one naming a site that isn't an active crag, surf spot or swim spot (`sites/water-spots` covers the spots' reports), and one with neither a known tag nor a photo. It SHALL ignore unknown tags and keep the rest.

#### Scenario: Report written
- **WHEN** alice reports Damp and Seeping on Left Flank with a note
- **THEN** her repo gains a `feed.siteReport` naming the site, the tags `damp` and `seeping`, and the note

#### Scenario: Report on a dive site
- **WHEN** a `feed.siteReport` names a dive site
- **THEN** the AppView ignores it

### Requirement: Only recent climbers may report
The AppView SHALL accept a crag report only if:
- its author has a visit to that crag from an activity that started in the 30 days before the report was indexed, counting visits of every visibility;
- and the author has had at most 5 reports on the crag indexed that UTC day.

It SHALL keep an accepted report when the visit later goes away. The page SHALL offer Report only to a viewer who may report.

#### Scenario: Climbed there last week
- **WHEN** alice, whose Only me climb visited Left Flank 6 days ago, posts a report
- **THEN** the AppView accepts it

#### Scenario: Last there in the spring
- **WHEN** bob, whose latest visit was 60 days ago, opens Left Flank
- **THEN** the Conditions card offers him no Report

### Requirement: A crag's conditions summarize recent reports
`feed.getSite` SHALL serve a crag's current conditions from reports indexed in the last 14 days, counting each climber's latest report with tags: the lead tag (named by the most climbers, the newest breaking a tie) with its climbers, the other tags with theirs, how many climbers count, when the newest was indexed, the newest report with a note, and the 4 newest photos. With none current, it SHALL serve the newest older report's date and tags.

#### Scenario: Seeping after rain
- **WHEN** in the last 14 days two climbers' latest reports name Seeping and one names Dry, the newest yesterday
- **THEN** Left Flank's conditions lead with Seeping from 2 climbers, list Dry from 1, and date the newest yesterday

### Requirement: Crag reports are listed and filtered
Reports in a block with the viewer, by an author the viewer mutes, or labelled to hide SHALL be left out of conditions and lists, as for trail reports. `feed.getSiteReports` SHALL list a crag's reports newest first, with a cursor.

#### Scenario: Blocked author
- **WHEN** a viewer has blocked bob and bob reported Wet today
- **THEN** that viewer's conditions and report list leave bob's report out

### Requirement: The crag Conditions card
The crag page's Conditions card SHALL show:
- the lead tag large, who it's from ("From 2 climbers") and how recent the newest is;
- the other tags, and the latest note with its author, its mentions coloured and not links;
- Report on its title row, for a viewer who may report.

With no current report it SHALL read "No recent reports", with the last report's date and tags when there is one. Opening the title SHALL list every report, and a photo SHALL open full screen.

#### Scenario: Dry today
- **WHEN** three climbers reported Dry today and none reported otherwise
- **THEN** the card reads Dry, "From 3 climbers · latest 2 hours ago"

#### Scenario: Nothing recent
- **WHEN** the newest report on a crag is 40 days old
- **THEN** the card reads "No recent reports" with that report's date and tags

#### Scenario: No reports
- **WHEN** a viewer who may report opens a crag nobody has reported on
- **THEN** the card offers Report, and its title opens nothing

### Requirement: Agency datasets may close crags
A dataset mapping MAY declare site closures: the kind (`crag`), a reason of at most 60 graphemes (such as "Raptor nesting"), who sets them, an optional organization DID, and either a live status field (as `segments/official-trail-status` defines) or a yearly season (start and end day, in a time zone). The AppView SHALL poll it with geometry, at its interval and backoff, and a season's feature SHALL be closed from its start day to its end day each year.

#### Scenario: Raptor season
- **WHEN** a mapping lists nesting areas with a season from Feb 1 to Aug 1, and Cathedral Ledge's centre lies in one
- **THEN** on Mar 30 Cathedral Ledge is officially closed for Raptor nesting until Aug 1, and on Aug 2 it isn't

#### Scenario: Live closure layer
- **WHEN** a park's closure layer reads `Closed` for an area holding Left Flank, polled every hour
- **THEN** Left Flank is officially closed since that poll

#### Scenario: Feed gone quiet
- **WHEN** that layer has failed for three hours on a one-hour interval
- **THEN** Left Flank's view carries no official status

### Requirement: A closure area closes the imported crags it holds
An imported crag SHALL be officially closed while its centre lies within a closed feature: in its polygon, or within 100 m of a point. Athletes' sites SHALL take no such status. A crag's closure SHALL keep its start, its end when a season gives one, when the dataset was last read and who sets it, and SHALL be dropped while the dataset hasn't been read for three intervals.

#### Scenario: Point feature
- **WHEN** a closure layer's closed point lies 80 m from a crag's centre
- **THEN** the crag is officially closed

### Requirement: Stewards may close crags
An approved stewardship or land manager's grant SHALL cover the crags inside its area or jurisdiction, and those it names. A `club.trailUpdate` naming a crag within the grant SHALL set its status, reopening date, notice and tags, with the precedence of `segments/trail-updates`. A crag outside the grant SHALL be ignored. Those who may post for the steward SHALL post a crag's status from its Conditions card with the trail status sheet, offering the crag tags.

#### Scenario: Climbing coalition closes a crag
- **WHEN** a climbing coalition stewarding Red River Gorge's box posts Closed until Jun 1 for Left Flank
- **THEN** Left Flank's view carries the steward's closed status until Jun 1, from the coalition

#### Scenario: Outside its area
- **WHEN** the same coalition posts Closed for a crag in Utah
- **THEN** no status is applied there

### Requirement: A closure leads the Conditions card
While a crag has an official or steward status, the Conditions card SHALL open with it as a band:
- closed: the error container with the closed icon, the reason or "Closed", then "until" its end and who set it;
- open: the quiet fill with the check.

The stricter status SHALL come first when several apply. Climbers' word SHALL follow under it, and SHALL never be mixed into the band. The band SHALL be one element to a screen reader.

#### Scenario: Closed for nesting
- **WHEN** a viewer opens Cathedral Ledge during its season
- **THEN** the Conditions card opens with "Closed for nesting", "Until Aug 1 · set by NH Fish and Game", and the climbers' latest word under it

### Requirement: The crag look is native on iOS
The iOS app SHALL draw the crag sign, the Conditions card with its band, the crag rows, the activity's Crag card and Edit activity's Crag strip natively, from the same state and texts as the shared UI. The strip SHALL be a disclosure row with an inline picker.

#### Scenario: Crag on iPhone
- **WHEN** a viewer opens Left Flank in the iOS app
- **THEN** it shows the sandstone sign with its tile, kicker, area line and figures, and the Conditions card under it, as the Compose page does

### Requirement: The crag sign counts its route records
A crag's Routes figure SHALL be its record's route count while the crag has no active route records (`climbing/route-records`), and the count of its active routes once it has any. Every other place that counts a crag's routes (its row in map browse and an activity's Crag card) SHALL count them the same way, so a crag shows one number everywhere. The sign SHALL show the count alone; when the record's OpenStreetMap count is what it shows, or is larger, the About strip SHALL give it ("142 routes in OpenStreetMap"). The AppView SHALL serve the active count on the crag's brief view wherever it serves its climbing.

#### Scenario: Routes counted from records
- **WHEN** Left Flank's record says 64 routes and 70 of its route records are active
- **THEN** its sign shows 70 Routes

#### Scenario: One count everywhere
- **WHEN** Left Flank's record says 64 routes, 70 of its route records are active, and alice opens a climb she did there
- **THEN** its Crag card says "70 routes", as its sign and its map browse row do

### Requirement: A crag report's note may mention people and places
The note on a crag report SHALL take mentions (`feed/mentions`), stored in the report beside it and public with it. A note alone SHALL still not make a report.

#### Scenario: Thanking a climber
- **WHEN** alice reports Dry on Left Flank with the note "Thanks @bob.test for the brushing", with bob picked from the list
- **THEN** her report holds the note and bob's mention, and bob's Inbox lists it

#### Scenario: A note alone
- **WHEN** a crag report holds only a note that mentions bob
- **THEN** the AppView ignores it, and bob isn't told of it

### Requirement: The list of a site's reports
A crag or water spot SHALL have a page of its reports, laid out as a segment's is (`segments/trail-reports`, The reports list): newest first under "Last 14 days" with their count, then "Older" muted, a page at a time, one open at a time to its tags, note and photos with the newest open at first, and a menu offering Report and Block for others' reports and Delete for the viewer's own. A note's mentions SHALL be links there.

#### Scenario: From the card
- **WHEN** a viewer opens the Conditions title on Left Flank, which has five reports
- **THEN** the five are listed newest first, the newest open

#### Scenario: A note that names a climber
- **WHEN** a listed report's note reads "Thanks @bob.test for the brushing" with bob mentioned
- **THEN** choosing "@bob.test" there opens bob's profile

#### Scenario: Own report
- **WHEN** alice deletes her report from the list
- **THEN** it leaves the list at once

#### Scenario: A photo
- **WHEN** a viewer opens a photo on that list or on the Conditions card
- **THEN** it shows full screen with its author, age and tags, and See report opens the list at its report

### Requirement: A site's reports have links
The list of a site's reports SHALL have a link of its own, the site's followed by `/reports`, and one for each report on it. Opened at a report, it SHALL read on until that one is listed and show it open, or open as usual when it is gone.

#### Scenario: Opened at a report
- **WHEN** a link names a report on Left Flank that is on the list's third page
- **THEN** the list shows with that report open

#### Scenario: Opened at a report that is gone
- **WHEN** the report a link names has been deleted
- **THEN** the list shows as usual, with the newest open

### Requirement: The athlete's crags are listed to them alone
The AppView SHALL serve a signed-in athlete, and nobody else, up to 10 live crags they have a crag visit at, at any visibility, each with their number of visits there, most first. It SHALL NOT need an activity, and SHALL take the athlete from who is asking alone.

#### Scenario: Most visited first
- **WHEN** alice has 12 climbs at Left Flank, some Only me, and 3 at Drive-By Crag
- **THEN** she is listed Left Flank with 12 visits, then Drive-By Crag with 3

#### Scenario: Another athlete
- **WHEN** bob asks for his crags
- **THEN** none of alice's visits are counted or listed

#### Scenario: Signed out
- **WHEN** a request comes from nobody signed in
- **THEN** the AppView refuses

### Requirement: Add activity offers a Crag strip
Add activity SHALL show the Crag strip Edit activity has, for a sport that admits crags. Closed, it SHALL read the chosen crag and "your pick", or "None". Open, it SHALL list the athlete's crags, None and the search.

#### Scenario: Yesterday's climb
- **WHEN** alice opens Crag on a climb she is adding and picks Left Flank
- **THEN** the strip reads "Left Flank · your pick", and once saved, with matching on, the climb visits Left Flank

#### Scenario: Never been to a crag
- **WHEN** an athlete with no crag visits opens Crag
- **THEN** the strip offers None and Search crags only
