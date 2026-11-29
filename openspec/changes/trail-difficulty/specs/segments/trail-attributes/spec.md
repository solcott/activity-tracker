# Spec Delta

## MODIFIED Requirements

### Requirement: Trail attributes are an optional public record object
`feed.defs#trailAttributes` SHALL be an object whose fields are all optional, so a record carries only what its source data says:
- `surfaces`: up to 8 entries of a surface and its whole-number percent of the length whose surface is known. The surface is an open enum: `paved`, `compacted`, `gravel`, `dirt`, `grass`, `rock`, `sand`, `wood`, `snow`, `other`. Entries run from the largest share down, and their sum is at most 100, rounding and dropped small shares making up the rest.
- `smoothness`: `excellent`, `good`, `intermediate`, `bad`, `very_bad`, `horrible`, `very_horrible` or `impassable`.
- `sacScale`: `hiking`, `mountain_hiking`, `demanding_mountain_hiking`, `alpine_hiking`, `demanding_alpine_hiking` or `difficult_alpine_hiking`.
- `mtbScale`: an integer from 0 to 6.
- `mtbScaleImba`: an integer from 0 to 4.
- `mtbScaleUphill`: an integer from 0 to 5.
- `pisteDifficulty`: `novice`, `easy`, `intermediate`, `advanced`, `expert`, `freeride` or `extreme`.
- `pisteGrooming`: `classic`, `skating`, `classic_skating`, `mogul`, `backcountry` or `scooter`.
- `trailClass`: an integer from 1 to 5.
- `difficulty`: `easy`, `moderate`, `difficult` or `very_difficult`, a source-neutral rating for the trail's sport group, as a local or state dataset rates it.
- `visibility`: `excellent`, `good`, `intermediate`, `bad`, `horrible` or `no`.
- `widthCm`: a positive integer.
- `gradePercent`: a non-negative integer.
- `lit`: `yes`, `partly` or `no`.
- `dog`: `yes`, `leashed` or `no`.
- `horse`: `designated`, `yes` or `no`.
- `wheelchair`: `yes`, `limited` or `no`.
- `seasons`: a non-empty list of `spring`, `summer`, `autumn`, `winter`, `dry_season` or `wet_season`.
- `seasonal`: `true` when it is open only part of the year with no seasons or dates known.
- `openFrom` and `openUntil`: each a month and day as `MM-DD`, given together.
- `operator`: at most 100 graphemes.
- `website`: an `http` or `https` URL of at most 512 characters.

`feed.segment` and `feed.path` SHALL each accept an optional `trail` holding this object. A record without it SHALL say nothing about its trail.

#### Scenario: Record without attributes
- **WHEN** a `feed.segment` has no `trail`
- **THEN** it is indexed as before, and its view carries no trail attributes

#### Scenario: Partial attributes
- **WHEN** an importer segment's `trail` holds only `surfaces` of 100% `gravel`
- **THEN** its view carries that surface and no other trail attribute

#### Scenario: Difficulty alone
- **WHEN** an importer segment's `trail` holds only `difficulty: moderate`
- **THEN** its view carries that difficulty and no other trail attribute

### Requirement: Attributes combine over the ways a line covers
A candidate's or path's attributes SHALL be combined from the ways or features it follows, each weighted by the length of the line that lies along it. Each attribute SHALL combine as follows:
- **Surfaces:** each surface's share of the length whose surface is known, rounded down to whole percents, so a stretch whose ways give no surface counts as no other surface. A surface whose share rounds down to 0% SHALL be dropped; any other is kept, so a short gravel stretch on a dirt trail still shows on the trail as on its segments.
- **Difficulties** (`smoothness`, `sacScale`, the three MTB scales, `pisteDifficulty`, `difficulty`, `trailClass` and `visibility`): the hardest value that, counted together with every harder value, lies along at least 50 m of the line, or along all of it when the line is shorter (30 m of S4 and 30 m of S3 give S3). The hardest smoothness and visibility are the worst. The hardest trail class is the lowest, the least developed.
- **Width:** the length-weighted median of the known widths.
- **Grade:** the steepest known grade along at least 50 m of the line.
- **Lit:** `yes` when at least 90% of the line is lit, `no` when every way with a known `lit` is unlit and they cover at least 90% of the line, and `partly` otherwise when any of it is lit.
- **Dogs:** the strictest known value (`no`, then `leashed`, then `yes`).
- **Horses:** the most open known value (`designated`, then `yes`, then `no`), since it tells riders whether they may meet horses.
- **Wheelchair:** `no` when any of it is `no`, else `limited` when any of it is `limited`, else `yes` when at least 90% of the line is known accessible, else none.
- **Seasons and open dates:** kept only when every way that gives them agrees. When they disagree but every way that says says it is seasonal, the line is `seasonal`; a way tagged `seasonal=no` against one that is seasonal leaves none.
- **Operator, website and piste grooming:** the value covering the most of the line.

An attribute SHALL be included only when the ways that give it cover at least 25% of the line, except the strict ones: `dog: no`, `wheelchair: no` and `wheelchair: limited` SHALL be included when any way gives them.

#### Scenario: Mixed surface
- **WHEN** a 2 km candidate follows 1.4 km of `asphalt` and 0.6 km of `gravel`
- **THEN** its `surfaces` are 70% `paved` and 30% `gravel`

#### Scenario: Untagged stretches
- **WHEN** 740 m of a 1 km trail is tagged `surface=ground` and the other 260 m has no surface
- **THEN** its `surfaces` are 100% `dirt`

#### Scenario: A short stretch of another surface
- **WHEN** a 4 km trail is dirt except for 110 m of `gravel`
- **THEN** its `surfaces` are 97% `dirt` and 2% `gravel`

#### Scenario: One hard pitch
- **WHEN** a 3 km ride candidate is `mtb:scale=1` except for 120 m tagged `mtb:scale=3`
- **THEN** its MTB scale is 3

#### Scenario: Short hard step ignored
- **WHEN** a 3 km ride candidate is `mtb:scale=1` except for 20 m tagged `mtb:scale=4`
- **THEN** its MTB scale is 1

#### Scenario: Sparse tag left out
- **WHEN** only 300 m of a 2 km candidate carries `trail_visibility`
- **THEN** its attributes hold no visibility

#### Scenario: One no-dogs stretch
- **WHEN** 200 m of a 4 km candidate is tagged `dog=no` and the rest `dog=leashed`
- **THEN** its attributes hold `dog: no`

#### Scenario: One difficult stretch
- **WHEN** a 2 km candidate follows 1.8 km of features rated `moderate` and 200 m rated `difficult`
- **THEN** its difficulty is `difficult`

### Requirement: The Segment and Trail pages show trail details
The Segment page and the Trail page SHALL show a Trail details section built from the served `trail`, with one row for each attribute it holds and none for attributes it lacks. The rows SHALL be grouped into cards, in this order: **Difficulty** (the difficulty scales, trail class and visibility), **Surface & width** (surface, width and typical grade) and **Access & season** (lit, dogs, horses, wheelchair, season, maintained by and website). A card with no rows SHALL be left out. A missing attribute SHALL NOT be shown as a default value. The section SHALL be absent when there is no `trail`. The rows SHALL be:
- **Surface:** the surfaces with their percents, such as "70% paved · 30% gravel", or the surface alone when it is 100%. The smoothness follows in words when known.
- **Difficulty:** each known scale with its name and value in words: "Hiking: Demanding mountain hiking (T3)", "MTB: Intermediate: roots, rocks and small steps", "MTB uphill: Some steep or loose pitches", "IMBA: Blue", "Piste: Intermediate", "Grooming: Classic and skating", "Trail class: 3 (Developed)" and "Difficulty: Moderate" (Easy, Moderate, Difficult or Very difficult). On the Segment page, only the scales that fit the segment's sport group SHALL be shown: hiking for `run` and `hike`; the MTB scales and IMBA for `ride`; piste difficulty for `alpine`; grooming for `ski` and `alpine`. Trail class and difficulty are shown for every group. The Trail page SHALL show every scale it has.
- **Visibility:** in words.
- **Width:** as the kind of trail that width makes, with no number: "Singletrack" under 1.5 m, "Doubletrack" from 1.5 m to under 3 m, "Road width" from 3 m. The Segment page of a `ski` or `alpine` segment SHALL show no Width row.
- **MTB scales in words:** the MTB scale reads S0 "Beginner: smooth, no obstacles", S1 "Easy: small roots and rocks", S2 "Intermediate: roots, rocks and small steps", S3 "Advanced: big rocks, drops and tight turns", S4 "Expert: very steep and technical", S5 "Extreme: big drops and blocky rock" and S6 "Barely rideable"; the MTB uphill scale reads 0 "Easy climbing", 1 "Some steep or loose pitches", 2 "Steep or loose climbing", 3 "Very steep, technical climbing", 4 "Hike-a-bike in places" and 5 "Mostly hike-a-bike". The S codes are not shown, since most riders don't know them.
- **Typical grade:** as a percent.
- **Lit:** "Lit at night" or "Partly lit". "Not lit" is shown only when the served value is `no`.
- **Dogs:** "Dogs allowed", "Dogs on leash" or "No dogs".
- **Horses:** "Horse trail", "Shared with horses" or "No horses".
- **Wheelchair:** "Wheelchair accessible", "Partly accessible" or "Not accessible".
- **Season:** the open dates in the athlete's locale, such as "Open Jun 15 – Oct 15", else the seasons, such as "Winter only", else "Seasonal".
- **Maintained by:** the operator, as written.
- **Website:** a link that opens the URL in the system browser.

On iOS these rows SHALL be drawn natively, in the shared pages' words, in the same cards.

#### Scenario: Ride segment with mixed data
- **WHEN** a `ride` segment's `trail` holds 70% `paved` and 30% `gravel`, `mtbScale: 2`, `sacScale: hiking` and `dog: leashed`
- **THEN** its Trail details read "70% paved · 30% gravel", "MTB: Intermediate: roots, rocks and small steps" and "Dogs on leash", and no hiking difficulty

#### Scenario: Width as a kind of trail
- **WHEN** a `ride` segment's `trail` holds `widthCm: 100`
- **THEN** its Width row reads "Singletrack", with no measurement

#### Scenario: No width on a piste
- **WHEN** an `alpine` segment's `trail` holds `widthCm: 400`
- **THEN** its page shows no Width row

#### Scenario: Nothing known
- **WHEN** a segment's view carries no `trail`
- **THEN** its page shows no Trail details section

#### Scenario: Website opened
- **WHEN** an athlete taps the Website row of a trail whose website is `https://kingdomtrails.org`
- **THEN** the system browser opens that URL

#### Scenario: Grouped into cards
- **WHEN** a `ride` segment's `trail` holds `mtbScale: 2`, 100% `dirt`, `widthCm: 100` and `dog: leashed`
- **THEN** its Trail details show a Difficulty card with the MTB row, a Surface & width card with "Dirt" and "Singletrack", and an Access & season card with "Dogs on leash"

#### Scenario: Only access known
- **WHEN** a segment's `trail` holds only `dog: no`
- **THEN** its Trail details show the Access & season card alone

#### Scenario: Difficulty on a hike segment
- **WHEN** a `hike` segment's `trail` holds `difficulty: very_difficult` and `sacScale: mountain_hiking`
- **THEN** its Difficulty card reads "Hiking: Mountain hiking (T2)" and "Difficulty: Very difficult"
