# Spec Delta

## MODIFIED Requirements

### Requirement: Riders may suggest every detail but official and measured ones
A suggestion SHALL name one of: surface (one surface for the whole segment), smoothness, hiking, MTB, MTB uphill, IMBA and piste difficulty, difficulty (easy, moderate, difficult or very difficult), piste grooming, visibility, width (singletrack, doubletrack or road width), lit, dogs, horses, wheelchair, and season (open dates, seasons, or seasonal). The AppView SHALL ignore a suggestion for trail class, typical grade, operator or website.

#### Scenario: Website
- **WHEN** an eligible athlete writes a suggestion for `website`
- **THEN** the AppView ignores it

#### Scenario: Width
- **WHEN** alice suggests doubletrack for a segment's width
- **THEN** once adopted, the segment's Width row reads "Doubletrack"

#### Scenario: Difficulty
- **WHEN** alice suggests "Difficult" for a segment Draper City rated `moderate`
- **THEN** once adopted, the segment's Difficulty row reads "Difficulty: Difficult" with a community source
